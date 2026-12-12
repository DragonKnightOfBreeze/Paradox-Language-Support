package icu.windea.pls.ai.localisation

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiProgressEvent
import icu.windea.pls.ai.localisation.model.LocalisationAiProgressStage
import icu.windea.pls.ai.localisation.model.LocalisationAiRequest
import icu.windea.pls.ai.localisation.model.LocalisationAiSummary
import icu.windea.pls.ai.localisation.prompt.LocalisationAiOperation
import icu.windea.pls.ai.localisation.validation.LocalisationRichTextValidationResult
import icu.windea.pls.ai.provider.AiModelOptions
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderOptions
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * [LocalisationAiManager] 离线单元测试与基于本地 [HttpServer] 的流式编排集成测试。
 *
 * @see LocalisationAiManager
 * @see LocalisationAiUiSupport
 * @see LocalisationAiSummary
 */
@RunWith(JUnit4::class)
@TestDataPath($$"$CONTENT_ROOT/testData")
class LocalisationAiManagerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val fastTransport = AiHttpTransport(
        defaultMaxRetries = 1,
        initialRetryDelayMs = 10L,
        maxRetryDelayMs = 30L,
        includePlatformProxySettings = false,
    )

    @Before
    fun doSetUp() {
        markIntegrationTest()
    }

    @After
    fun doTearDown() {
        clearIntegrationTest()
    }

    // region Chunking

    @Test
    fun chunkContexts_dualThresholdsAndOversizedSingleEntry() {
        val file = myFixture.configureByText(
            "chunk_test_l_english.yml",
            """
            l_english:
             k1: "Short 1"
             k2: "Short 2"
             k_huge: "${"Long ".repeat(30)}"
             k3: "Short 3"
             k4: "Short 4"
             k5: "Short 5"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(file)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        // 1. 触发字符阈值并将超长单条独立成块
        val charLimited = LocalisationAiManager.chunkContexts(
            contexts,
            LocalisationAiOptions(
                chunkMaxEntries = 10,
                chunkMaxChars = 40,
                chunkMaxEstimatedTokens = 1000,
            ),
        )
        Assert.assertEquals(4, charLimited.size)
        Assert.assertEquals(listOf("k1", "k2"), charLimited[0].map { it.key })
        Assert.assertEquals(listOf("k_huge"), charLimited[1].map { it.key })
        Assert.assertEquals(listOf("k3", "k4"), charLimited[2].map { it.key })
        Assert.assertEquals(listOf("k5"), charLimited[3].map { it.key })

        // 2. 触发条目数上限
        val entryLimited = LocalisationAiManager.chunkContexts(
            contexts,
            LocalisationAiOptions(
                chunkMaxEntries = 2,
                chunkMaxChars = 10_000,
                chunkMaxEstimatedTokens = 10_000,
            ),
        )
        Assert.assertEquals(3, entryLimited.size)
        Assert.assertEquals(listOf("k1", "k2"), entryLimited[0].map { it.key })
        Assert.assertEquals(listOf("k_huge", "k3"), entryLimited[1].map { it.key })
        Assert.assertEquals(listOf("k4", "k5"), entryLimited[2].map { it.key })

        // 3. 触发估算 Token 上限（CJK 字符按约 1 token/字估算）
        val cjkFile = myFixture.configureByText(
            "chunk_cjk_l_simp_chinese.yml",
            """
            l_simp_chinese:
             c1: "星海远征军"
             c2: "星海开拓者"
             c3: "超长描述内容".repeat
            """.trimIndent().replace(".repeat", "测试文本段落一测试文本段落二测试文本段落三"),
        ) as ParadoxLocalisationFile
        val cjkContexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(cjkFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val tokenLimited = LocalisationAiManager.chunkContexts(
            cjkContexts,
            LocalisationAiOptions(
                chunkMaxEntries = 10,
                chunkMaxChars = 10_000,
                chunkMaxEstimatedTokens = 18,
            ),
        )
        Assert.assertEquals(2, tokenLimited.size)
        Assert.assertEquals(listOf("c1", "c2"), tokenLimited[0].map { it.key })
        Assert.assertEquals(listOf("c3"), tokenLimited[1].map { it.key })
    }

    // endregion

    // region Execution & Manipulation

    @Test
    fun execute_multiChunkTranslationWithSyntheticMemoryAndMalformedOutputTolerance() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/batch_l_english.yml")
        val file = myFixture.configureByText(
            "batch_l_english.yml",
            """
            l_english:
             k1: "First entry"
             k2: "Second entry"
             k3: "§RThird entry§!"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(file)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val capturedPayloads = CopyOnWriteArrayList<JsonObject>()
        val callCounter = AtomicInteger(0)

        val summary = withServer({ exchange ->
            val rawBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            capturedPayloads += (JsonService.read<JsonElement>(rawBody) as JsonObject)
            val callIndex = callCounter.incrementAndGet()
            val streamContent = when (callIndex) {
                1 -> """
                    ```yaml
                    Here is the translation:
                    k1: "第一条"
                    k2: 第二条
                    ```
                    extra_key: "Should be ignored safely"
                """.trimIndent()
                else -> """
                    k3: "§R第三条§!"
                """.trimIndent()
            }
            respondOpenAiSse(exchange, streamContent, promptTokens = 100, completionTokens = 20)
        }) { baseUrl ->
            val request = LocalisationAiRequest(
                operation = LocalisationAiOperation.TRANSLATE,
                project = project,
                file = file,
                contexts = contexts,
                providerOptions = AiProviderOptions(
                    id = "offline-openai",
                    protocol = AiProtocol.OPENAI,
                    baseUrl = baseUrl,
                    apiKey = "sk-offline",
                ),
                modelOptions = AiModelOptions(id = "gpt-4o-mini"),
                targetLocale = CwtLocaleConfig.resolveFallback(),
                extraInstructions = "Line 1: keep sci-fi tone.\nLine 2: stay concise.",
                aiOptions = LocalisationAiOptions(
                    chunkMaxEntries = 2,
                    contextOptions = LocalisationAiContextOptions(
                        includeOtherLocaleReferences = false,
                        maxMemoryAnchors = 2,
                    ),
                ),
            )

            runBlocking {
                LocalisationAiManager.execute(request, transport = fastTransport)
            }
        }

        Assert.assertEquals(2, summary.chunkCount)
        Assert.assertEquals(3, summary.totalCount)
        Assert.assertEquals(3, summary.processedCount)
        Assert.assertEquals("第一条", contexts[0].newText)
        Assert.assertEquals("第二条", contexts[1].newText)
        Assert.assertEquals("§R第三条§!", contexts[2].newText)
        Assert.assertTrue(summary.warnings.any { it.contains("extra_key") })
        Assert.assertTrue(summary.delimiterWarnings.isEmpty())
        Assert.assertEquals(200, summary.usage?.inputTokens)
        Assert.assertEquals(40, summary.usage?.outputTokens)

        Assert.assertEquals(2, capturedPayloads.size)
        val systemMsg1 = extractSystemMessage(capturedPayloads[0])
        val systemMsg2 = extractSystemMessage(capturedPayloads[1])
        val userMsg1 = extractUserMessage(capturedPayloads[0])
        val userMsg2 = extractUserMessage(capturedPayloads[1])

        // System Prompt 跨分块完全一致，且保留多行附加说明
        Assert.assertEquals(systemMsg1, systemMsg2)
        Assert.assertTrue(systemMsg1.contains("Line 1: keep sci-fi tone.\nLine 2: stay concise."))

        // 分块 1 无合成记忆且仅含纯文本，不应有 <syntax_notes>
        Assert.assertFalse(userMsg1.contains("Previous batch reference pairs"))
        Assert.assertFalse(userMsg1.contains("<syntax_notes>"))

        // 分块 2 包含分块 1 末尾的合成锚点记忆，并按需注入 colorful_text 语法提示
        Assert.assertTrue(userMsg2.contains("k1: \"First entry\" -> \"第一条\""))
        Assert.assertTrue(userMsg2.contains("k2: \"Second entry\" -> \"第二条\""))
        Assert.assertTrue(userMsg2.contains("<syntax_notes>"))
        Assert.assertTrue(userMsg2.contains("§{colorId}{richText}§!"))
    }

    @Test
    fun execute_polishingReportsRichTextDelimiterWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/polish_l_english.yml")
        val file = myFixture.configureByText(
            "polish_l_english.yml",
            $$"""
            l_english:
             warn_entry: "§RAlert:§! $VALUE$"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(file)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val summary = withServer({ exchange ->
            // 模拟模型丢失结束标记 `§!`
            respondOpenAiSse(exchange, $$"""warn_entry: "§RAlert: $VALUE$"""")
        }) { baseUrl ->
            val request = LocalisationAiRequest(
                operation = LocalisationAiOperation.POLISH,
                project = project,
                file = file,
                contexts = contexts,
                providerOptions = AiProviderOptions(
                    id = "offline-openai",
                    protocol = AiProtocol.OPENAI,
                    baseUrl = baseUrl,
                    apiKey = "sk-offline",
                ),
                modelOptions = AiModelOptions(id = "gpt-4o-mini"),
                aiOptions = LocalisationAiOptions(
                    contextOptions = LocalisationAiContextOptions.DISABLED,
                ),
            )
            runBlocking {
                LocalisationAiManager.execute(request, transport = fastTransport)
            }
        }

        Assert.assertEquals(1, summary.processedCount)
        Assert.assertEquals(1, summary.delimiterWarnings.size)
        Assert.assertEquals("warn_entry", summary.delimiterWarnings.single().key)
        Assert.assertTrue(summary.delimiterWarnings.single().issues.any { it.contains("color end") })
    }

    @Test
    fun manipulate_throwsOnKeyMismatchWhenConfigured() {
        val file = myFixture.configureByText(
            "mismatch_l_english.yml",
            """
            l_english:
             expected_key: "Hello"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(file)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val ex = Assert.assertThrows(IllegalStateException::class.java) {
            withServer({ exchange ->
                respondOpenAiSse(exchange, """wrong_key: "你好"""")
            }) { baseUrl ->
                val request = LocalisationAiRequest(
                    operation = LocalisationAiOperation.TRANSLATE,
                    project = project,
                    file = file,
                    contexts = contexts,
                    providerOptions = AiProviderOptions(
                        id = "offline-openai",
                        protocol = AiProtocol.OPENAI,
                        baseUrl = baseUrl,
                        apiKey = "sk-offline",
                    ),
                    modelOptions = AiModelOptions(id = "gpt-4o-mini"),
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    aiOptions = LocalisationAiOptions(
                        contextOptions = LocalisationAiContextOptions.DISABLED,
                        failOnKeyMismatch = true,
                    ),
                )
                runBlocking {
                    LocalisationAiManager.manipulate(request, transport = fastTransport).toList()
                }
            }
        }
        Assert.assertTrue(ex.message!!.contains("expected_key"))
        Assert.assertTrue(ex.message!!.contains("wrong_key"))
    }

    @Test
    fun execute_reportsDeduplicatedProgressStagesPerChunk() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/progress_l_english.yml")
        val file = myFixture.configureByText(
            "progress_l_english.yml",
            """
            l_english:
             p1: "Alpha"
             p2: "Beta"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(file)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val callCounter = AtomicInteger(0)
        val recordedEvents = CopyOnWriteArrayList<LocalisationAiProgressEvent>()

        val summary = withServer({ exchange ->
            exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val index = callCounter.incrementAndGet()
            val textLine = if (index == 1) "p1: \"甲\"" else "p2: \"乙\""
            val body = buildString {
                append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"step 1 \"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"step 2\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"content\":\"${textLine.substring(0, 4).replace("\"", "\\\"")}\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"content\":\"${textLine.substring(4).replace("\"", "\\\"")}\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\n")
                append("data: [DONE]\n\n")
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }) { baseUrl ->
            val request = LocalisationAiRequest(
                operation = LocalisationAiOperation.TRANSLATE,
                project = project,
                file = file,
                contexts = contexts,
                providerOptions = AiProviderOptions(
                    id = "offline-openai",
                    protocol = AiProtocol.OPENAI,
                    baseUrl = baseUrl,
                    apiKey = "sk-offline",
                ),
                modelOptions = AiModelOptions(id = "o3-mini"),
                targetLocale = CwtLocaleConfig.resolveFallback(),
                aiOptions = LocalisationAiOptions(
                    chunkMaxEntries = 1,
                    contextOptions = LocalisationAiContextOptions.DISABLED,
                ),
            )
            runBlocking {
                LocalisationAiManager.execute(
                    request = request,
                    transport = fastTransport,
                    onProgress = { event -> recordedEvents += event },
                )
            }
        }

        Assert.assertEquals(2, summary.chunkCount)
        Assert.assertEquals(
            listOf(
                LocalisationAiProgressEvent(1, 2, LocalisationAiProgressStage.STARTING),
                LocalisationAiProgressEvent(1, 2, LocalisationAiProgressStage.THINKING),
                LocalisationAiProgressEvent(1, 2, LocalisationAiProgressStage.STREAMING),
                LocalisationAiProgressEvent(2, 2, LocalisationAiProgressStage.STARTING),
                LocalisationAiProgressEvent(2, 2, LocalisationAiProgressStage.THINKING),
                LocalisationAiProgressEvent(2, 2, LocalisationAiProgressStage.STREAMING),
            ),
            recordedEvents.toList(),
        )
    }

    // endregion

    // region UI Support & Locale

    @Test
    fun uiSupportFormatsProgressTextAndDetailsConsistently() {
        Assert.assertEquals(
            ChronicleAiBundle.message("ai.progress.localisation.starting"),
            LocalisationAiUiSupport.formatProgressText(LocalisationAiProgressEvent(1, 1, LocalisationAiProgressStage.STARTING)),
        )
        Assert.assertFalse(
            LocalisationAiUiSupport.formatProgressText(LocalisationAiProgressEvent(1, 1, LocalisationAiProgressStage.THINKING)).contains("1/1"),
        )
        Assert.assertEquals(
            "Step — ${ChronicleAiBundle.message("ai.progress.localisation.streaming")}",
            LocalisationAiUiSupport.formatProgressText(LocalisationAiProgressEvent(1, 1, LocalisationAiProgressStage.STREAMING), "Step"),
        )
        Assert.assertEquals(
            "Step — ${ChronicleAiBundle.message("ai.progress.localisation.thinking.chunked", 2, 3)}",
            LocalisationAiUiSupport.formatProgressText(LocalisationAiProgressEvent(2, 3, LocalisationAiProgressStage.THINKING), "Step"),
        )

        Assert.assertEquals("loc.yml", ParadoxLocalisationManipulationService.formatProgressDetails("loc.yml", 1, 1))
        Assert.assertEquals("loc.yml (2/3)", ParadoxLocalisationManipulationService.formatProgressDetails("loc.yml", 2, 3))
        Assert.assertEquals("loc.yml: k1", ParadoxLocalisationManipulationService.formatEntryProgressDetails("loc.yml", "k1", 1, 1))
        Assert.assertEquals("loc.yml: k1 (2/4)", ParadoxLocalisationManipulationService.formatEntryProgressDetails("loc.yml", "k1", 2, 4))

        Assert.assertEquals(
            ChronicleAiBundle.message("action.aiManipulateLocalisation.status.0", 3),
            LocalisationAiUiSupport.Messages.actionSuccess(3),
        )
        Assert.assertEquals(
            ChronicleAiBundle.message("intention.aiManipulateLocalisation.status.2"),
            LocalisationAiUiSupport.Messages.intentionPartialSuccess(),
        )
    }

    @Test
    fun summaryHasWarningsCoversCountMismatchAndWarningLists() {
        Assert.assertFalse(LocalisationAiSummary(totalCount = 3, processedCount = 3, chunkCount = 1).hasWarnings())
        Assert.assertTrue(LocalisationAiSummary(totalCount = 3, processedCount = 2, chunkCount = 1).hasWarnings())
        Assert.assertTrue(LocalisationAiSummary(totalCount = 3, processedCount = 3, chunkCount = 1, warnings = listOf("partial")).hasWarnings())
        Assert.assertTrue(
            LocalisationAiSummary(
                totalCount = 3,
                processedCount = 3,
                chunkCount = 1,
                delimiterWarnings = listOf(LocalisationRichTextValidationResult("k1", listOf("mismatch"))),
            ).hasWarnings(),
        )
    }

    @Test
    fun realLocaleConfigProvidesExpectedPresentableText() {
        initConfigGroups(project, ParadoxGameType.Stellaris)
        val english = icu.windea.pls.lang.util.ParadoxLocaleManager.getLocaleConfig("l_english")!!
        val simpChinese = icu.windea.pls.lang.util.ParadoxLocaleManager.getLocaleConfig("l_simp_chinese")!!
        Assert.assertEquals("l_english (${english.text})", english.presentableText)
        Assert.assertEquals("l_simp_chinese (${simpChinese.text})", simpChinese.presentableText)
    }

    // endregion

    // region Helpers

    private fun extractSystemMessage(payload: JsonObject): String {
        val messages = payload["messages"]?.jsonArray ?: JsonArray(emptyList())
        return messages
            .map { it.jsonObject }
            .first { (it["role"] as? JsonPrimitive)?.contentOrNull == "system" }["content"]
            .let { (it as JsonPrimitive).content }
    }

    private fun extractUserMessage(payload: JsonObject): String {
        val messages = payload["messages"]?.jsonArray ?: JsonArray(emptyList())
        return messages
            .map { it.jsonObject }
            .first { (it["role"] as? JsonPrimitive)?.contentOrNull == "user" }["content"]
            .let { (it as JsonPrimitive).content }
    }

    private fun respondOpenAiSse(
        exchange: HttpExchange,
        content: String,
        promptTokens: Int = 10,
        completionTokens: Int = 5,
    ) {
        val escaped = buildString {
            for (ch in content) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    else -> append(ch)
                }
            }
        }
        val body = buildString {
            append("data: {\"choices\":[{\"delta\":{\"content\":\"$escaped\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":$promptTokens,\"completion_tokens\":$completionTokens,\"total_tokens\":${promptTokens + completionTokens}}}\n\n")
            append("data: [DONE]\n\n")
        }
        val bytes = body.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
        exchange.sendResponseHeaders(200, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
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

    // endregion
}
