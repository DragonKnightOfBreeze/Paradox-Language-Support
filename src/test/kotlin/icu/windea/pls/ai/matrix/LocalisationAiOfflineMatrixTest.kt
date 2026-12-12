package icu.windea.pls.ai.matrix

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiRequest
import icu.windea.pls.ai.localisation.prompt.LocalisationAiOperation
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiHttpException
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.provider.AiModelOptions
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderRegistry
import icu.windea.pls.ai.settings.AiCredentialManager
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * 「测试数据集 × 预设提供商」全离线确定性矩阵测试（覆盖翻译与润色成功链路以及非法 API Key 鉴权失败边界）。
 *
 * @see AiTestDatasets
 * @see AiProviderMatrixTargets
 * @see LocalisationAiManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class LocalisationAiOfflineMatrixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val fastTransport = AiHttpTransport(
        defaultMaxRetries = 2,
        initialRetryDelayMs = 10L,
        maxRetryDelayMs = 30L,
        includePlatformProxySettings = false,
    )

    @After
    fun doTearDown() {
        clearIntegrationTest()
    }

    @Test
    fun offlineMatrix_datasetsTimesProviders_successRoundTrip() {
        runOfflineSuccessMatrix(operationOverride = null, tagPrefix = "EN")
    }

    @Test
    fun offlineMatrix_datasetsTimesProviders_polishingRoundTrip() {
        runOfflineSuccessMatrix(operationOverride = LocalisationAiOperation.POLISH, tagPrefix = "POLISHED")
    }

    private fun runOfflineSuccessMatrix(
        operationOverride: LocalisationAiOperation?,
        tagPrefix: String,
    ) {
        val datasets = when (operationOverride) {
            LocalisationAiOperation.POLISH -> listOf(AiTestDatasets.STELLARIS_LOCALISATION, AiTestDatasets.HOI4_LOCALISATION, AiTestDatasets.VIC3_LOCALISATION)
            else -> AiTestDatasets.all
        }

        collectMatrixFailures("Offline AI success matrix (${operationOverride ?: "default"})") {
            for (dataset in datasets) {
                clearIntegrationTest()
                val loaded = AiTestMatrixSupport.loadDataset(myFixture, this@LocalisationAiOfflineMatrixTest, dataset)
                val entries = loaded.sampleContexts()
                Assert.assertTrue("Dataset ${dataset.id} should have sample entries", entries.isNotEmpty())
                val operation = operationOverride ?: dataset.operation
                val targetLocale = when (operation) {
                    LocalisationAiOperation.TRANSLATE -> dataset.resolveTargetLocale()
                    else -> null
                }

                for (target in AiProviderMatrixTargets.all) {
                    runCase("${dataset.id} x ${target.id}") {
                        entries.forEach { it.newText = it.text }
                        val capturedRequests = CopyOnWriteArrayList<String>()

                        AiTestMatrixSupport.withMockServer({ exchange ->
                            val reqBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                            when {
                                exchange.requestMethod == "GET" -> AiTestMatrixSupport.respondJson(
                                    exchange,
                                    200,
                                    AiTestMatrixSupport.modelsPayloadFor(target.protocol, target.id),
                                )
                                exchange.requestURI.path.endsWith("/api/show") -> AiTestMatrixSupport.respondJson(
                                    exchange,
                                    200,
                                    """{"capabilities":["completion"]}""",
                                )
                                else -> {
                                    if (reqBody.isNotEmpty()) capturedRequests += reqBody
                                    val entriesBlock = reqBody.substringAfterLast("<entries>", "").substringBefore("</entries>", "")
                                    val chunkEntries = entries.filter { entriesBlock.contains("${it.key}:") }
                                        .ifEmpty { entries }
                                    val chunkResponseText = chunkEntries.joinToString("\n") { ctx ->
                                        """${ctx.prefix}"[$tagPrefix:${target.id}] ${ctx.text}""""
                                    }
                                    AiTestMatrixSupport.respondStream(exchange, target.protocol, chunkResponseText)
                                }
                            }
                        }) { baseUrl ->
                            val provider = AiProviderRegistry.get(target.protocol)
                            val providerOptions = target.toProviderOptions(
                                apiKey = "sk-offline-${target.id}",
                                baseUrl = baseUrl,
                                connectTimeoutMs = 5_000L,
                                requestTimeoutMs = 10_000L,
                                maxRetries = 1,
                            )

                            val auditSubDir = when (operation) {
                                LocalisationAiOperation.POLISH -> "offline/polish-${dataset.id}-${target.id}"
                                else -> "offline/translate-${dataset.id}-${target.id}"
                            }
                            val (auditOptions, auditSink) = AiTestMatrixSupport.createAuditContext(auditSubDir)
                            val summary = runBlocking {
                                val models = provider.listModels(providerOptions, fastTransport)
                                val selectedModel = AiTestMatrixSupport.selectCandidateModelsForOffline(models, isAggregator = providerOptions.isAggregator)
                                when {
                                    target.protocol == AiProtocol.GOOGLE -> Assert.assertEquals("gemini-2.5-flash", selectedModel.id)
                                    target.id == "aihubmix" -> Assert.assertEquals("deepseek-chat", selectedModel.id)
                                    target.id == "openrouter" -> Assert.assertEquals("openai/gpt-5-nano", selectedModel.id)
                                }

                                val request = LocalisationAiRequest(
                                    operation = operation,
                                    project = project,
                                    file = loaded.targetFile,
                                    contexts = entries,
                                    providerOptions = providerOptions,
                                    modelOptions = AiModelOptions(id = selectedModel.id),
                                    presetId = target.id,
                                    targetLocale = targetLocale,
                                    aiOptions = LocalisationAiOptions(
                                        chunkMaxEntries = 2,
                                        chunkMaxChars = 6_000,
                                        chunkMaxEstimatedTokens = 1_800,
                                        contextOptions = LocalisationAiContextOptions(maxMemoryAnchors = 2),
                                        auditOptions = auditOptions,
                                    ),
                                )
                                LocalisationAiManager.execute(request, transport = fastTransport, auditSink = auditSink)
                            }

                            Assert.assertEquals("Processed count mismatch for $operation ${dataset.id} x ${target.id}", entries.size, summary.processedCount)
                            Assert.assertTrue(entries.all { it.newText.startsWith("[$tagPrefix:${target.id}] ") })
                            if (entries.size > 2) {
                                Assert.assertTrue(
                                    "Expected previous-batch memory anchor in 2nd chunk request for $operation ${dataset.id} x ${target.id}",
                                    capturedRequests.last().contains("Previous batch reference pairs"),
                                )
                            }

                            val expectedDirPrefix = when (operation) {
                                LocalisationAiOperation.POLISH -> "localisation-polishing@"
                                else -> "localisation-translation@"
                            }
                            val auditDir = auditOptions.outputDirectory
                            val sessionDir = Files.list(auditDir).use { stream ->
                                stream.filter { it.fileName.toString().startsWith(expectedDirPrefix) }.findFirst().orElse(null)
                            }
                            Assert.assertNotNull("Expected audit session dir with prefix $expectedDirPrefix under $auditDir", sessionDir)
                            val chunk1Dir = sessionDir!!.resolve("chunks").resolve("001")
                            Assert.assertTrue("Missing chunks/001/input.txt", Files.isRegularFile(chunk1Dir.resolve("input.txt")))
                            Assert.assertTrue("Missing chunks/001/output.txt", Files.isRegularFile(chunk1Dir.resolve("output.txt")))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun offlineMatrix_datasetsTimesProviders_invalidApiKeyFailsWithAuthErrorAndRedaction() {
        val fakeKey = AiTestMatrixSupport.INVALID_TEST_API_KEY
        collectMatrixFailures("Offline AI auth-error matrix") {
            for (dataset in AiTestDatasets.all) {
                clearIntegrationTest()
                val loaded = AiTestMatrixSupport.loadDataset(myFixture, this@LocalisationAiOfflineMatrixTest, dataset)
                val entries = loaded.sampleContexts(limit = 2)

                for (target in AiProviderMatrixTargets.all) {
                    runCase("${dataset.id} x ${target.id}") {
                        val (statusCode, errorJson) = when (target.protocol) {
                            AiProtocol.GOOGLE -> 400 to """{"error":{"code":400,"message":"API key not valid: $fakeKey. Please pass a valid API key.","status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}"""
                            AiProtocol.ANTHROPIC -> 401 to """{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key ($fakeKey)"}}"""
                            AiProtocol.OPENAI, AiProtocol.OLLAMA -> 401 to """{"error":{"message":"Incorrect API key provided: $fakeKey","code":"invalid_api_key"}}"""
                        }
                        val attempts = AtomicInteger(0)

                        AiTestMatrixSupport.withMockServer({ exchange ->
                            attempts.incrementAndGet()
                            AiTestMatrixSupport.respondJson(exchange, statusCode, errorJson)
                        }) { baseUrl ->
                            val providerOptions = target.toProviderOptions(
                                apiKey = fakeKey,
                                baseUrl = baseUrl,
                                connectTimeoutMs = 5_000L,
                                requestTimeoutMs = 10_000L,
                                maxRetries = 2,
                            )

                            val failure = runCatching {
                                runBlocking {
                                    LocalisationAiManager.execute(
                                        LocalisationAiRequest(
                                            operation = dataset.operation,
                                            project = project,
                                            file = loaded.targetFile,
                                            contexts = entries,
                                            providerOptions = providerOptions,
                                            modelOptions = AiModelOptions(id = target.fallbackProbeModelId),
                                            presetId = target.id,
                                            targetLocale = dataset.resolveTargetLocale(),
                                        ),
                                        transport = fastTransport,
                                    )
                                }
                            }.exceptionOrNull()

                            Assert.assertTrue(
                                "Expected AiHttpException for ${dataset.id} x ${target.id}, got $failure",
                                failure is AiHttpException,
                            )
                            val httpEx = failure as AiHttpException
                            Assert.assertEquals(statusCode, httpEx.statusCode)
                            Assert.assertTrue(
                                "Expected AiError.Authentication for ${target.id}, got ${httpEx.error}",
                                httpEx.error is AiError.Authentication,
                            )
                            Assert.assertFalse("Auth failure must not retry for ${target.id}", httpEx.isRetryable)
                            Assert.assertEquals("Expected single attempt without retry for ${target.id}", 1, attempts.get())

                            AiTestMatrixSupport.assertNoSecretLeaked(httpEx.message, fakeKey, "${target.id} httpEx.message")
                            AiTestMatrixSupport.assertNoSecretLeaked(httpEx.rawBody, fakeKey, "${target.id} httpEx.rawBody")
                            AiTestMatrixSupport.assertNoSecretLeaked(httpEx.error.message, fakeKey, "${target.id} error.message")
                            val redactedSummary = AiCredentialManager.redactSecrets(httpEx.message.orEmpty(), listOf(fakeKey))
                            AiTestMatrixSupport.assertNoSecretLeaked(redactedSummary, fakeKey, "${target.id} redactedSummary")

                            // 同时验证 403 Forbidden 也走相同不可重试鉴权分支
                            if (target == AiProviderMatrixTargets.DEEPSEEK) {
                                AiTestMatrixSupport.withMockServer({ exchange ->
                                    AiTestMatrixSupport.respondJson(
                                        exchange,
                                        403,
                                        """{"error":{"message":"Forbidden for key $fakeKey","code":"forbidden"}}""",
                                    )
                                }) { forbiddenBaseUrl ->
                                    val forbiddenFailure = runCatching {
                                        runBlocking {
                                            AiProviderRegistry.get(target.protocol).streamChat(
                                                providerOptions = providerOptions.copy(baseUrl = forbiddenBaseUrl),
                                                modelOptions = AiModelOptions(id = target.fallbackProbeModelId),
                                                request = icu.windea.pls.ai.model.AiChatRequest(
                                                    messages = listOf(icu.windea.pls.ai.model.AiMessage(AiRole.USER, "hi")),
                                                ),
                                                transport = fastTransport,
                                            ).toList()
                                        }
                                    }.exceptionOrNull()
                                    Assert.assertTrue(forbiddenFailure is AiHttpException)
                                    val forbiddenHttp = forbiddenFailure as AiHttpException
                                    Assert.assertEquals(403, forbiddenHttp.statusCode)
                                    Assert.assertTrue(forbiddenHttp.error is AiError.Authentication)
                                    Assert.assertFalse(forbiddenHttp.isRetryable)
                                    AiTestMatrixSupport.assertNoSecretLeaked(forbiddenHttp.message, fakeKey, "${target.id} 403 message")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
