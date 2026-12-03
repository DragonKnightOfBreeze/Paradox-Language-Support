package icu.windea.pls.ai.matrix

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiRequest
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiHttpException
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiProtocol
import icu.windea.pls.ai.providers.AiProviders
import icu.windea.pls.ai.settings.AiCredentialManager
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * 「测试数据集 × 预设提供商」全离线确定性矩阵测试（覆盖端到端成功链路与非法 API Key 鉴权失败边界）。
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
        for (dataset in AiTestDatasets.all) {
            clearIntegrationTest()
            val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, dataset)
            val entries = loaded.sampleContexts()
            Assert.assertTrue("Dataset ${dataset.id} should have sample entries", entries.isNotEmpty())

            for (target in AiProviderMatrixTargets.all) {
                entries.forEach { it.newText = it.text }
                val capturedRequests = CopyOnWriteArrayList<String>()

                AiTestMatrixSupport.withMockServer({ exchange ->
                    val reqBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                    if (reqBody.isNotEmpty()) capturedRequests += reqBody
                    when (exchange.requestMethod) {
                        "GET" -> AiTestMatrixSupport.respondJson(
                            exchange,
                            200,
                            AiTestMatrixSupport.modelsPayloadFor(target.protocol, target.id),
                        )
                        else -> {
                            val entriesBlock = reqBody.substringAfterLast("<entries>", "").substringBefore("</entries>", "")
                            val chunkEntries = entries.filter { entriesBlock.contains("${it.key}:") }
                                .ifEmpty { entries }
                            val chunkResponseText = chunkEntries.joinToString("\n") { ctx ->
                                """${ctx.prefix}"[EN:${target.id}] ${ctx.text}""""
                            }
                            AiTestMatrixSupport.respondStream(exchange, target.protocol, chunkResponseText)
                        }
                    }
                }) { baseUrl ->
                    val provider = AiProviders.get(target.protocol)
                    val providerOptions = target.toProviderOptions(
                        apiKey = "sk-offline-${target.id}",
                        baseUrl = baseUrl,
                        connectTimeoutMs = 5_000L,
                        requestTimeoutMs = 10_000L,
                        maxRetries = 1,
                    )

                    val (auditOptions, auditSink) = AiTestMatrixSupport.createAuditContext("offline/${dataset.id}-${target.id}")
                    val summary = runBlocking {
                        val models = provider.listModels(providerOptions, fastTransport)
                        val selectedModel = AiTestMatrixSupport.selectCandidateModelsForOffline(models)
                        if (target.protocol == AiProtocol.GOOGLE) {
                            Assert.assertEquals("gemini-2.5-flash", selectedModel.id)
                        }

                        val request = LocalisationAiRequest(
                            operation = dataset.operation,
                            project = project,
                            file = loaded.targetFile,
                            contexts = entries,
                            providerOptions = providerOptions,
                            modelOptions = AiModelOptions(id = selectedModel.id),
                            presetId = target.id,
                            targetLocale = dataset.resolveTargetLocale(),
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

                    Assert.assertEquals("Processed count mismatch for ${dataset.id} x ${target.id}", entries.size, summary.processedCount)
                    Assert.assertTrue(entries.all { it.newText.startsWith("[EN:${target.id}] ") })
                    if (entries.size > 2) {
                        Assert.assertTrue(
                            "Expected previous-batch memory anchor in 2nd chunk request for ${dataset.id} x ${target.id}",
                            capturedRequests.last().contains("Previous batch reference pairs"),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun offlineMatrix_datasetsTimesProviders_invalidApiKeyFailsWithAuthErrorAndRedaction() {
        val fakeKey = AiTestMatrixSupport.INVALID_TEST_API_KEY
        for (dataset in AiTestDatasets.all) {
            clearIntegrationTest()
            val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, dataset)
            val entries = loaded.sampleContexts(limit = 2)

            for (target in AiProviderMatrixTargets.all) {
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
                                    AiProviders.get(target.protocol).streamChat(
                                        providerOptions = providerOptions.copy(baseUrl = forbiddenBaseUrl),
                                        modelOptions = AiModelOptions(id = target.fallbackProbeModelId),
                                        request = icu.windea.pls.ai.model.AiChatRequest(
                                            messages = listOf(icu.windea.pls.ai.model.AiMessage(icu.windea.pls.ai.model.AiRole.USER, "hi")),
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
