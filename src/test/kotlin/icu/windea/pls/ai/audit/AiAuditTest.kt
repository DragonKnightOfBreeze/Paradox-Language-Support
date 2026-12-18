package icu.windea.pls.ai.audit

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiRequest
import icu.windea.pls.ai.localisation.prompt.LocalisationAiOperation
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.provider.AiModelOptions
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderOptions
import icu.windea.pls.ai.transport.AiHttpAttemptTelemetry
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import kotlin.io.path.exists
import kotlin.io.path.readText

/**
 * AI 会话与逐分块审计基础设施单元测试及端到端持久化验证。
 *
 * @see AiAuditManager
 * @see AiAuditSession
 * @see AiAuditOptions
 * @see FileAiAuditSink
 * @see ConsoleAiAuditSink
 * @see CompositeAiAuditSink
 */
@RunWith(JUnit4::class)
class AiAuditTest : BasePlatformTestCase(), ChronicleTestScope {
    private lateinit var tempAuditRoot: Path

    @Before
    fun doSetUp() {
        markIntegrationTest()
        tempAuditRoot = Files.createTempDirectory("chronicle-ai-audit-test-")
    }

    @After
    fun doTearDown() {
        clearIntegrationTest()
        tempAuditRoot.toFile().deleteRecursively()
    }

    // region Unit Tests

    @Test
    fun auditManager_disabledReturnsNullAndDefaultFormatterUsesTaskAtUuid() {
        val formatted = AiAuditOptions.defaultSessionDirectoryName("localisation/translate", "123e4567-e89b-12d3")
        Assert.assertEquals("localisation-translate@123e4567-e89b-12d3", formatted)

        val disabled = AiAuditManager.startSession(
            startInfo = AiAuditSessionStartInfo(
                taskName = "localisation-translate",
                providerId = "deepseek",
                protocol = AiProtocol.OPENAI.name,
                modelId = "deepseek-chat",
                endpoint = "https://api.deepseek.com",
            ),
            options = AiAuditOptions.DISABLED,
        )
        Assert.assertNull(disabled)
    }

    @Test
    fun fileAndConsoleAndCompositeSinks_writeArtifactsRedactSecretsAndIsolateFailures() {
        val secret = "sk-audit-super-secret-value-999"
        val fileSink = FileAiAuditSink { tempAuditRoot }
        val printedLines = mutableListOf<String>()
        val consoleSink = ConsoleAiAuditSink(
            printer = { printedLines += it },
            sessionDirectoryResolver = { dirName -> fileSink.resolveSessionDirectory(dirName) },
        )
        val brokenSink = object : AiAuditSink {
            override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) {
                throw IllegalStateException("Simulated sink failure ($secret)")
            }

            override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) = Unit

            override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) = Unit
        }
        val compositeSink = CompositeAiAuditSink(listOf(brokenSink, fileSink, consoleSink))

        val sessionId = "uuid-0001"
        val session = AiAuditManager.startSession(
            startInfo = AiAuditSessionStartInfo(
                taskName = "localisation-translate",
                providerId = "deepseek",
                presetId = "deepseek",
                protocol = AiProtocol.OPENAI.name,
                modelId = "deepseek-chat",
                endpoint = "https://api.deepseek.com?key=$secret",
            ),
            options = AiAuditOptions(enabled = true, outputDirectory = tempAuditRoot),
            sink = compositeSink,
            secretsToRedact = listOf(secret),
            sessionId = sessionId,
        )
        Assert.assertNotNull(session)

        val sessionDir = tempAuditRoot.resolve("localisation-translate@$sessionId")
        Assert.assertTrue(sessionDir.resolve("session.json").exists())
        Assert.assertTrue(sessionDir.resolve("session.log").exists())

        val usage = AiUsage(
            inputTokens = 120,
            outputTokens = 45,
            cachedInputTokens = 80,
            reasoningTokens = 10,
            totalTokens = 165,
        )
        session!!.recordChunk(
            AiAuditChunkRecord(
                chunkIndex = 1,
                entryCount = 2,
                processedCount = 2,
                httpStatusCode = 200,
                retryCount = 1,
                ttftMs = 42L,
                durationMs = 150L,
                finishReason = AiFinishReason.STOP,
                usage = usage,
                sanitizedHeaders = mapOf("Authorization" to "Bearer $secret", "Content-Type" to "application/json"),
                attemptLogs = listOf(
                    AiHttpAttemptTelemetry(attempt = 1, statusCode = 503, durationMs = 20L, error = "Service busy ($secret)"),
                    AiHttpAttemptTelemetry(attempt = 2, statusCode = 200, durationMs = 130L),
                ),
                contextEnabled = true,
                contextItemCount = 3,
                contextChars = 180,
                contextEstimatedTokens = 55,
                contextTruncated = false,
                contributorRecords = listOf(
                    AiAuditContributorRecord(
                        id = "localisation.metadata",
                        className = "LocalisationMetadataContextContributor",
                        itemCount = 1,
                        charCount = 60,
                        acceptedCount = 1,
                    ),
                ),
                systemPrompt = "System prompt with $secret",
                userPrompt = "User prompt text",
                inputText = "k1: \"Hello\" with $secret",
                thinkingText = "Thought chain trace",
                outputText = "k1: \"你好\"",
                warnings = listOf("extra_key skipped"),
                error = null,
            ),
        )
        session.finish(
            AiAuditSessionOutcome(
                status = AiAuditSessionStatus.PARTIAL_SUCCESS,
                usage = usage,
                warnings = listOf("extra_key skipped"),
                error = "Partial warning with $secret",
            ),
        )

        val chunkDir = sessionDir.resolve("chunks").resolve("001")
        for (name in listOf("metadata.json", "context.json", "system-prompt.md", "user-prompt.md", "input.txt", "thinking.txt", "output.txt")) {
            Assert.assertTrue("Missing chunk artifact $name", chunkDir.resolve(name).exists())
        }

        val sessionJsonText = sessionDir.resolve("session.json").readText()
        val decodedSession = JsonService.read<AiAuditSessionRecord>(sessionJsonText)
        Assert.assertEquals(AiAuditSessionStatus.PARTIAL_SUCCESS, decodedSession.status)
        Assert.assertEquals(1, decodedSession.chunks.size)
        Assert.assertEquals(80, decodedSession.usage?.cachedInputTokens)
        Assert.assertEquals(10, decodedSession.usage?.reasoningTokens)
        Assert.assertEquals(listOf("localisation.metadata"), decodedSession.contextContributors)

        val chunkMetadata = JsonService.read<AiAuditChunkMetadata>(chunkDir.resolve("metadata.json").readText())
        Assert.assertEquals(200, chunkMetadata.httpStatusCode)
        Assert.assertEquals(1, chunkMetadata.retryCount)
        Assert.assertEquals(42L, chunkMetadata.ttftMs)

        val chunkContext = JsonService.read<AiAuditChunkContext>(chunkDir.resolve("context.json").readText())
        Assert.assertTrue(chunkContext.enabled)
        Assert.assertEquals(listOf("LocalisationMetadataContextContributor"), chunkContext.contributors.map { it.className })

        // 所有审计产物与控制台输出不得泄漏明文密钥
        val sessionLogText = sessionDir.resolve("session.log").readText()
        val systemPromptText = chunkDir.resolve("system-prompt.md").readText()
        val inputText = chunkDir.resolve("input.txt").readText()
        Assert.assertFalse(sessionJsonText.contains(secret))
        Assert.assertFalse(sessionLogText.contains(secret))
        Assert.assertFalse(systemPromptText.contains(secret))
        Assert.assertFalse(inputText.contains(secret))
        Assert.assertTrue(inputText.contains("***"))
        Assert.assertTrue(sessionLogText.contains("***"))
        Assert.assertTrue(printedLines.any { it.contains("[AI AUDIT START]") && it.contains(sessionDir.toString()) })
        Assert.assertTrue(printedLines.any { it.contains("[AI AUDIT CHUNK]") && it.contains("cached=80") })
        Assert.assertTrue(printedLines.any { it.contains("[AI AUDIT FINISH]") && it.contains("reasoning=10") })
        Assert.assertTrue(printedLines.none { it.contains(secret) })

        // FileAiAuditSink 遇到不可写路径时静默降级不抛异常
        val blockedPath = Files.createFile(tempAuditRoot.resolve("file-blocking-dir"))
        val failingFileSink = FileAiAuditSink { blockedPath }
        failingFileSink.onSessionStarted("blocked@001", decodedSession)
    }

    // endregion

    // region End-to-End Pipeline Audit

    @Test
    fun localisationExecute_writesFullAuditArtifactsAndCapturesHttpTelemetry() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/audit_e2e_l_english.yml")
        val file = myFixture.configureByText(
            "audit_e2e_l_english.yml",
            """
            l_english:
             greeting_hi: "Hello Commander"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(file)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val secret = "sk-e2e-audit-secret-777"
        val consoleLines = mutableListOf<String>()
        val fileSink = FileAiAuditSink { tempAuditRoot }
        val sink = CompositeAiAuditSink(
            listOf(
                fileSink,
                ConsoleAiAuditSink(printer = { consoleLines += it }, sessionDirectoryResolver = fileSink::resolveSessionDirectory),
            ),
        )
        val fastTransport = AiHttpTransport(
            defaultMaxRetries = 0,
            initialRetryDelayMs = 10L,
            maxRetryDelayMs = 10L,
            includePlatformProxySettings = false,
        )

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val executor = Executors.newCachedThreadPool()
        server.executor = executor
        server.createContext("/") { exchange: HttpExchange ->
            val sseBody = buildString {
                append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"Analyzing sci-fi tone\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"content\":\"greeting_hi: \\\"你好，指挥官\\\"\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":60,\"completion_tokens\":14,\"total_tokens\":74}}\n\n")
                append("data: [DONE]\n\n")
            }.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
            exchange.sendResponseHeaders(200, sseBody.size.toLong())
            exchange.responseBody.use { it.write(sseBody) }
        }
        server.start()
        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}/v1"
            val summary = runBlocking {
                LocalisationAiManager.execute(
                    request = LocalisationAiRequest(
                        operation = LocalisationAiOperation.TRANSLATE,
                        project = project,
                        file = file,
                        contexts = contexts,
                        providerOptions = AiProviderOptions(
                            id = "openai",
                            protocol = AiProtocol.OPENAI,
                            baseUrl = baseUrl,
                            apiKey = secret,
                        ),
                        modelOptions = AiModelOptions(id = "gpt-4o-mini"),
                        presetId = "openai",
                        targetLocale = CwtLocaleConfig.resolveFallback(),
                        aiOptions = LocalisationAiOptions(
                            contextOptions = LocalisationAiContextOptions(includeOtherLocaleReferences = false),
                            auditOptions = AiAuditOptions(enabled = true, outputDirectory = tempAuditRoot),
                        ),
                    ),
                    transport = fastTransport,
                    auditSink = sink,
                )
            }

            Assert.assertEquals(1, summary.processedCount)
            Assert.assertEquals("你好，指挥官", contexts.single().newText)

            val sessionDirs = Files.list(tempAuditRoot).use { it.toList() }
            Assert.assertEquals(1, sessionDirs.size)
            val sessionDir = sessionDirs.single()
            Assert.assertTrue(sessionDir.fileName.toString().startsWith("localisation-translation@"))
            val sessionRecord = JsonService.read<AiAuditSessionRecord>(sessionDir.resolve("session.json").readText())
            Assert.assertEquals(AiAuditSessionStatus.SUCCEEDED, sessionRecord.status)
            Assert.assertEquals(200, sessionRecord.chunks.single().httpStatusCode)
            Assert.assertEquals(74, sessionRecord.usage?.totalTokens)

            val chunkDir = sessionDir.resolve("chunks").resolve("001")
            val inputText = chunkDir.resolve("input.txt").readText()
            val userPromptText = chunkDir.resolve("user-prompt.md").readText()
            val expectedEntries = userPromptText.substringAfter("<entries>\n").substringBefore("\n</entries>")
            Assert.assertEquals("greeting_hi: \"Hello Commander\"", inputText)
            Assert.assertEquals(expectedEntries, inputText)
            Assert.assertTrue(chunkDir.resolve("thinking.txt").readText().contains("Analyzing sci-fi tone"))
            Assert.assertTrue(chunkDir.resolve("output.txt").readText().contains("greeting_hi"))
            Assert.assertTrue(consoleLines.any { it.contains("[AI AUDIT FINISH]") && it.contains(sessionDir.toString()) })
            Assert.assertTrue(consoleLines.none { it.contains(secret) })
        } finally {
            server.stop(0)
            executor.shutdownNow()
        }
    }

    // endregion
}
