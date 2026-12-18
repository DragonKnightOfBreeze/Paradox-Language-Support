package icu.windea.pls.ai.localisation

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.audit.AiAuditChunkRecord
import icu.windea.pls.ai.audit.AiAuditOptions
import icu.windea.pls.ai.audit.AiAuditSessionRecord
import icu.windea.pls.ai.audit.AiAuditSessionStatus
import icu.windea.pls.ai.audit.AiAuditSink
import icu.windea.pls.ai.context.AiContextContributor
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.context.AiContextManager
import icu.windea.pls.ai.context.AiContextOptions
import icu.windea.pls.ai.context.AiContextRequest
import icu.windea.pls.ai.context.AiContextSection
import icu.windea.pls.ai.context.BasicAiContextRequest
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiRequest
import icu.windea.pls.ai.localisation.prompt.LocalisationAiOperation
import icu.windea.pls.ai.model.AiException
import icu.windea.pls.ai.model.MissingAiConfigurationException
import icu.windea.pls.ai.provider.AiModelOptions
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderOptions
import icu.windea.pls.ai.settings.AiModelSettings
import icu.windea.pls.ai.settings.AiProviderSettings
import icu.windea.pls.ai.settings.AiSettingsService
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.net.InetSocketAddress
import java.nio.file.Path
import java.util.concurrent.Executors

/**
 * @see LocalisationAiManager
 * @see LocalisationAiRequest
 * @see LocalisationAiUiSupport
 * @see AiContextManager
 */
@RunWith(Enclosed::class)
class LocalisationAiManagerOfflineEdgesTest {
    // region Pure UI Support Helpers

    @RunWith(JUnit4::class)
    class UiSupportUnitTests {
        @Test
        fun mergeExtraInstructions_handlesEmptySingleAndBoth() {
            Assert.assertNull(LocalisationAiUiSupport.mergeExtraInstructions(null, "   "))
            Assert.assertEquals("Global", LocalisationAiUiSupport.mergeExtraInstructions("  Global ", ""))
            Assert.assertEquals("Local", LocalisationAiUiSupport.mergeExtraInstructions(null, " Local "))
            Assert.assertEquals("Global\n\nLocal", LocalisationAiUiSupport.mergeExtraInstructions("Global", "Local"))
        }

        @Test
        fun getSanitizedErrorMessage_redactsResolvedApiKey() {
            val runtime = LocalisationAiResolvedRuntime(
                providerOptions = AiProviderOptions(id = "p", protocol = AiProtocol.OPENAI, baseUrl = "https://api.test/v1"),
                modelOptions = AiModelOptions(id = "m"),
                aiOptions = LocalisationAiOptions(auditOptions = AiAuditOptions(enabled = false, outputDirectory = Path.of("build/tmp"))),
                extraInstructions = null,
                providerPreset = null,
                resolvedApiKey = "sk-runtime-secret",
            )
            val sanitized = LocalisationAiUiSupport.getSanitizedErrorMessage(IllegalStateException("Auth failed with sk-runtime-secret"), runtime)
            Assert.assertEquals("Auth failed with ***", sanitized)
            Assert.assertNull(LocalisationAiUiSupport.getSanitizedErrorMessage(null, runtime))
        }
    }

    // endregion

    // region Platform Offline Edge & Exception Tests

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase(), ChronicleTestScope {
        private val transport = AiHttpTransport(
            defaultMaxRetries = 0,
            initialRetryDelayMs = 10L,
            maxRetryDelayMs = 20L,
            includePlatformProxySettings = false,
        )

        override fun setUp() {
            super.setUp()
            markIntegrationTest()
            initConfigGroups(project, ParadoxGameType.Stellaris)
        }

        override fun tearDown() {
            clearIntegrationTest()
            super.tearDown()
        }

        @Test
        fun request_translateRequiresTargetLocale() {
            val file = myFixture.configureByText("req_test_l_english.yml", "l_english:\n k1: \"v1\"\n")
            Assert.assertThrows(IllegalArgumentException::class.java) {
                LocalisationAiRequest(
                    operation = LocalisationAiOperation.TRANSLATE,
                    project = project,
                    file = file,
                    contexts = emptyList(),
                    providerOptions = AiProviderOptions(id = "p", protocol = AiProtocol.OPENAI, baseUrl = "http://127.0.0.1:1"),
                    modelOptions = AiModelOptions(id = "m"),
                    targetLocale = null,
                )
            }
        }

        @Test
        fun execute_emptyContextsReturnsEmptySummary() {
            val file = myFixture.configureByText("empty_ctx_l_english.yml", "l_english:\n k1: \"v1\"\n")
            val summary = runBlocking {
                LocalisationAiManager.execute(
                    request = LocalisationAiRequest(
                        operation = LocalisationAiOperation.POLISH,
                        project = project,
                        file = file,
                        contexts = emptyList(),
                        providerOptions = AiProviderOptions(id = "p", protocol = AiProtocol.OPENAI, baseUrl = "http://127.0.0.1:1"),
                        modelOptions = AiModelOptions(id = "m"),
                    ),
                    transport = transport,
                )
            }
            Assert.assertEquals(0, summary.totalCount)
            Assert.assertEquals(0, summary.processedCount)
            Assert.assertEquals(0, summary.chunkCount)
            Assert.assertFalse(summary.hasWarnings())
        }

        @Test
        fun execute_lenientKeyMismatchAndMissingEntriesRecordPartialSuccess() {
            val file = myFixture.configureByText("partial_l_english.yml", "l_english:\n k1: \"Hello\"\n k2: \"World\"\n")
            val props = PsiTreeUtil.findChildrenOfType(file, ParadoxLocalisationProperty::class.java).toList()
            val contexts = runSmartReadAction { props.map { ParadoxLocalisationManipulationContext.create(it) } }
            val finishedRecords = mutableListOf<AiAuditSessionRecord>()
            val sink = recordingSink(finishedRecords)

            withServer({ exchange ->
                exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                // Returns a mismatched key and omits k2
                val sse = "data: {\"choices\":[{\"delta\":{\"content\":\"wrong_key: \\\"X\\\"\\nk1: \\\"Hi\\\"\"}}]}\n\n" +
                    "data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\ndata: [DONE]\n\n"
                val bytes = sse.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }) { baseUrl ->
                val summary = runBlocking {
                    LocalisationAiManager.execute(
                        request = LocalisationAiRequest(
                            operation = LocalisationAiOperation.POLISH,
                            project = project,
                            file = file,
                            contexts = contexts,
                            providerOptions = AiProviderOptions(id = "p", protocol = AiProtocol.OPENAI, baseUrl = baseUrl, apiKey = "sk-test"),
                            modelOptions = AiModelOptions(id = "m"),
                            aiOptions = LocalisationAiOptions(
                                failOnKeyMismatch = false,
                                auditOptions = AiAuditOptions(enabled = true, outputDirectory = Path.of("build/tmp")),
                            ),
                        ),
                        transport = transport,
                        contributors = emptyList(),
                        auditSink = sink,
                    )
                }
                Assert.assertEquals(2, summary.totalCount)
                Assert.assertEquals(1, summary.processedCount)
                Assert.assertTrue(summary.hasWarnings())
                Assert.assertEquals(AiAuditSessionStatus.PARTIAL_SUCCESS, finishedRecords.single().status)
            }
        }

        @Test
        fun execute_streamErrorMarksAuditSessionFailed() {
            val file = myFixture.configureByText("err_l_english.yml", "l_english:\n k1: \"Hello\"\n")
            val props = PsiTreeUtil.findChildrenOfType(file, ParadoxLocalisationProperty::class.java).toList()
            val contexts = runSmartReadAction { props.map { ParadoxLocalisationManipulationContext.create(it) } }
            val finishedRecords = mutableListOf<AiAuditSessionRecord>()
            val sink = recordingSink(finishedRecords)
            val targetLocale = ParadoxLocaleManager.getLocaleConfig("l_simp_chinese")!!

            withServer({ exchange ->
                exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                val sse = "data: {\"error\":{\"message\":\"upstream failure\"}}\n\n"
                val bytes = sse.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }) { baseUrl ->
                Assert.assertThrows(AiException::class.java) {
                    runBlocking {
                        LocalisationAiManager.execute(
                            request = LocalisationAiRequest(
                                operation = LocalisationAiOperation.TRANSLATE,
                                project = project,
                                file = file,
                                contexts = contexts,
                                providerOptions = AiProviderOptions(id = "p", protocol = AiProtocol.OPENAI, baseUrl = baseUrl, apiKey = "sk-test"),
                                modelOptions = AiModelOptions(id = "m"),
                                targetLocale = targetLocale,
                                aiOptions = LocalisationAiOptions(
                                    auditOptions = AiAuditOptions(enabled = true, outputDirectory = Path.of("build/tmp")),
                                ),
                            ),
                            transport = transport,
                            contributors = emptyList(),
                            auditSink = sink,
                        )
                    }
                }
                Assert.assertEquals(AiAuditSessionStatus.FAILED, finishedRecords.single().status)
            }
        }

        @Test
        fun contextManager_clipsOversizedFirstItemAndHandlesZeroBudgetOrBlankItems() {
            val zeroBudget = AiContextManager.collectInReadAction(
                BasicAiContextRequest(project, AiContextOptions(maxContextChars = 0, maxEstimatedTokens = 100)),
                emptyList(),
            )
            Assert.assertTrue(zeroBudget.items.isEmpty())

            val blankContributor = object : AiContextContributor {
                override val id: String = "blank"
                override fun isEnabled(options: AiContextOptions) = true
                override fun contribute(request: AiContextRequest) = listOf(AiContextItem("b1", AiContextSection("s", 1), "   "))
            }
            val blankResult = AiContextManager.collectInReadAction(BasicAiContextRequest(project), listOf(blankContributor))
            Assert.assertEquals(listOf("blank"), blankResult.activeContributorIds)
            Assert.assertTrue(blankResult.items.isEmpty())
            Assert.assertEquals(1, blankResult.contributorStats.size)

            val hugeContributor = object : AiContextContributor {
                override val id: String = "huge"
                override fun isEnabled(options: AiContextOptions) = true
                override fun contribute(request: AiContextRequest) = listOf(
                    AiContextItem("h1", AiContextSection("s", 1), "A".repeat(200), dedupKey = "same", priority = 10),
                    AiContextItem("h2", AiContextSection("s", 1), "Ignored duplicate", dedupKey = "same", priority = 10),
                )
            }
            val clipped = AiContextManager.collectInReadAction(
                BasicAiContextRequest(project, AiContextOptions(maxContextChars = 30, maxEstimatedTokens = 100)),
                listOf(hugeContributor),
            )
            Assert.assertTrue(clipped.truncated)
            Assert.assertEquals(1, clipped.items.size)
            Assert.assertTrue(clipped.items.single().content.endsWith("..."))
            Assert.assertTrue(clipped.totalChars <= 30)
        }

        @Test
        fun uiSupport_resolveRuntime_checksMissingSelectionMissingKeyAndOllamaBypass() {
            val service = AiSettingsService.getInstance()
            val savedState = service.state
            try {
                service.loadState(savedState.copy(providers = emptyList(), defaultProviderId = null, defaultModelId = null))
                Assert.assertThrows(MissingAiConfigurationException::class.java) {
                    runBlocking { LocalisationAiUiSupport.resolveRuntime(null) }
                }

                val openaiProvider = AiProviderSettings(
                    id = "openai",
                    enabled = true,
                    protocol = AiProtocol.OPENAI,
                    baseUrl = "https://api.openai.com/v1",
                    apiKeyEnvNames = listOf("CHRONICLE_NONEXISTENT_KEY_ENV_VAR"),
                    models = listOf(AiModelSettings(id = "gpt-5", enabled = true)),
                )
                service.loadState(savedState.copy(providers = listOf(openaiProvider), defaultProviderId = "openai", defaultModelId = "gpt-5"))
                Assert.assertThrows(MissingAiConfigurationException::class.java) {
                    runBlocking { LocalisationAiUiSupport.resolveRuntime(null) }
                }

                val ollamaProvider = AiProviderSettings(
                    id = "ollama",
                    enabled = true,
                    protocol = AiProtocol.OLLAMA,
                    baseUrl = "http://localhost:11434",
                    models = listOf(AiModelSettings(id = "qwen3:8b", enabled = true)),
                )
                service.loadState(savedState.copy(providers = listOf(ollamaProvider), defaultProviderId = "ollama", defaultModelId = "qwen3:8b"))
                val resolved = runBlocking { LocalisationAiUiSupport.resolveRuntime(LocalisationAiPopupResult(extraInstructions = "Keep tone.")) }
                Assert.assertEquals("ollama", resolved.providerOptions.id)
                Assert.assertEquals("Keep tone.", resolved.extraInstructions)
            } finally {
                service.loadState(savedState)
            }
        }

        private fun recordingSink(finishedRecords: MutableList<AiAuditSessionRecord>) = object : AiAuditSink {
            override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) {}
            override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) {}
            override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) {
                finishedRecords += record
            }
        }
    }

    // endregion
}

private fun <T> withServer(handler: (HttpExchange) -> Unit, block: (String) -> T): T {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val executor = Executors.newCachedThreadPool()
    server.executor = executor
    server.createContext("/") { exchange -> handler(exchange) }
    server.start()
    return try {
        block("http://127.0.0.1:${server.address.port}")
    } finally {
        server.stop(0)
        executor.shutdownNow()
    }
}
