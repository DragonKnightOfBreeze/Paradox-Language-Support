package icu.windea.pls.ai.matrix

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiRequest
import icu.windea.pls.ai.localisation.prompt.LocalisationAiOperation
import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiHttpException
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.provider.AiModelOptions
import icu.windea.pls.ai.provider.AiProviderRegistry
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files

/**
 * 受 [ChronicleAssume.includeAi] 门控的「测试数据集 × 提供商/模型」真实端点验证矩阵。
 *
 * 每个提供商均拆分为独立测试方法，互不掩盖；测试过程中严禁打印任何环境变量或 API Key 明文。
 *
 * @see AiTestDatasets
 * @see AiProviderMatrixTargets
 * @see LocalisationAiManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class LocalisationAiMatrixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val liveTransport = AiHttpTransport(
        defaultMaxRetries = 1,
        initialRetryDelayMs = 300L,
        maxRetryDelayMs = 1_500L,
    )

    @Before
    fun doSetUp() {
        markIntegrationTest()
        ChronicleAssume.includeAi()
    }

    @After
    fun doTearDown() {
        clearIntegrationTest()
    }

    // region Valid Endpoint Matrix Tests

    @Test
    fun deepSeek_validTranslation() {
        runValidDatasetTest(AiProviderMatrixTargets.DEEPSEEK, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    @Test
    fun deepSeek_hoi4Translation() {
        runValidDatasetTest(AiProviderMatrixTargets.DEEPSEEK, AiTestDatasets.HOI4_LOCALISATION)
    }

    @Test
    fun deepSeek_vic3Translation() {
        runValidDatasetTest(AiProviderMatrixTargets.DEEPSEEK, AiTestDatasets.VIC3_LOCALISATION)
    }

    @Test
    fun deepSeek_validPolishing() {
        runValidDatasetTest(
            target = AiProviderMatrixTargets.DEEPSEEK,
            dataset = AiTestDatasets.STELLARIS_LOCALISATION,
            operationOverride = LocalisationAiOperation.POLISH,
        )
    }

    @Test
    fun googleGemini_validTranslation() {
        runValidDatasetTest(AiProviderMatrixTargets.GOOGLE, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    @Test
    fun googleGemini_validPolishing() {
        runValidDatasetTest(
            target = AiProviderMatrixTargets.GOOGLE,
            dataset = AiTestDatasets.STELLARIS_LOCALISATION,
            operationOverride = LocalisationAiOperation.POLISH,
        )
    }

    @Test
    fun aiHubMix_validTranslation() {
        runValidDatasetTest(AiProviderMatrixTargets.AIHUBMIX, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    @Test
    fun aiHubMix_validPolishing() {
        runValidDatasetTest(
            target = AiProviderMatrixTargets.AIHUBMIX,
            dataset = AiTestDatasets.STELLARIS_LOCALISATION,
            operationOverride = LocalisationAiOperation.POLISH,
        )
    }

    @Test
    fun ollama_validTranslation() {
        val target = AiProviderMatrixTargets.OLLAMA
        val apiKey = target.resolveApiKey()
        val hasEndpointOverride = target.hasCustomEndpoint()
        Assume.assumeTrue(
            "Skipping Ollama live test: neither OLLAMA_API_KEY nor OLLAMA_BASE_URL/OLLAMA_HOST is set",
            apiKey != null || hasEndpointOverride,
        )
        runValidDatasetTest(target, AiTestDatasets.STELLARIS_LOCALISATION, requireKey = false)
    }

    @Test
    fun openAi_validTranslation() {
        runValidDatasetTest(AiProviderMatrixTargets.OPENAI, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    @Test
    fun anthropic_validPolishing() {
        runValidDatasetTest(AiProviderMatrixTargets.ANTHROPIC, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    @Test
    fun openRouter_validTranslation() {
        runValidDatasetTest(AiProviderMatrixTargets.OPENROUTER, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    @Test
    fun kimi_validTranslation() {
        runValidDatasetTest(AiProviderMatrixTargets.KIMI, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    @Test
    fun glm_validTranslation() {
        runValidDatasetTest(AiProviderMatrixTargets.GLM, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    @Test
    fun qwen_validTranslation() {
        runValidDatasetTest(AiProviderMatrixTargets.QWEN, AiTestDatasets.STELLARIS_LOCALISATION)
    }

    // endregion

    // region Invalid API Key Failure Matrix Tests

    @Test
    fun deepSeek_invalidApiKeyFailsWithAuthError() {
        runInvalidApiKeyProbe(AiProviderMatrixTargets.DEEPSEEK)
    }

    @Test
    fun googleGemini_invalidApiKeyFailsWithAuthError() {
        runInvalidApiKeyProbe(AiProviderMatrixTargets.GOOGLE)
    }

    @Test
    fun aiHubMix_invalidApiKeyFailsWithAuthError() {
        runInvalidApiKeyProbe(AiProviderMatrixTargets.AIHUBMIX)
    }

    @Test
    fun openAi_invalidApiKeyFailsWithAuthError() {
        runInvalidApiKeyProbe(AiProviderMatrixTargets.OPENAI)
    }

    @Test
    fun anthropic_invalidApiKeyFailsWithAuthError() {
        runInvalidApiKeyProbe(AiProviderMatrixTargets.ANTHROPIC)
    }

    @Test
    fun openRouter_invalidApiKeyFailsWithAuthError() {
        runInvalidApiKeyProbe(AiProviderMatrixTargets.OPENROUTER)
    }

    @Test
    fun ollama_invalidApiKeyBehaviorWhenAuthenticatedEndpointConfigured() {
        val target = AiProviderMatrixTargets.OLLAMA
        // 默认本地 Ollama (http://localhost:11434) 无鉴权 (requiresApiKey == false)；仅当显式配置了带鉴权代理/远端端点时发起真实探针
        Assume.assumeTrue(
            "Ollama preset defaults to unauthenticated localhost (${target.preset.defaultBaseUrl}); 401 auth proxy failure is covered offline in LocalisationAiOfflineMatrixTest",
            target.hasCustomEndpoint() && target.resolveApiKey() != null,
        )
        runInvalidApiKeyProbe(target)
    }

    // endregion

    // TODO [review] 3.1.1 应继续补充 vic3 和 hoi4 的测试用例，使之数据量（关联脚本、包含的本地化条目数）与 stellaris 的对齐
    // NOTE 3.1.1 移除 `runValidDatasetTest` 的默认 `dataset` 参数，
    //  要求全部调用方显式指定目标数据集，提高可读性并避免隐式绑定某一数据集。
    // NOTE 3.1.1 在线矩阵采用分层抽样策略（主力渠道覆盖多数据集与翻译/润色双操作，其余渠道覆盖代表性冒烟组合），
    //  不全量展开 `model × operation × dataset` 笛卡尔积以控制 API 费用、耗时与限流抖动，
    //  而全量组合覆盖由离线测试 `LocalisationAiOfflineMatrixTest` 承担。

    private fun runValidDatasetTest(
        target: AiProviderMatrixTarget,
        dataset: LocalisationAiTestDataset,
        requireKey: Boolean = target.preset.requiresApiKey,
        operationOverride: LocalisationAiOperation? = null,
    ) {
        val apiKey = target.resolveApiKey()
        if (requireKey) {
            Assume.assumeTrue(
                "Missing environment API key for ${target.displayName} (${target.preset.apiKeyEnvNames.joinToString("/")})",
                apiKey != null,
            )
        }

        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, dataset)
        val entries = loaded.sampleContexts()
        Assert.assertTrue("Dataset ${dataset.id} returned no processable entries", entries.isNotEmpty())

        val baseUrl = target.resolveBaseUrl()
        val providerOptions = target.toProviderOptions(
            apiKey = apiKey,
            baseUrl = baseUrl,
            connectTimeoutMs = 15_000L,
            requestTimeoutMs = 90_000L,
            maxRetries = 1,
        )
        val operation = operationOverride ?: when (target.defaultOperation) {
            LocalisationAiOperation.POLISH -> LocalisationAiOperation.POLISH
            else -> dataset.operation
        }
        val targetLocale = when (operation) {
            LocalisationAiOperation.TRANSLATE -> dataset.resolveTargetLocale()
            else -> null
        }

        val subDir = when (operation) {
            LocalisationAiOperation.POLISH -> "live/polish-${dataset.id}-${target.id}"
            LocalisationAiOperation.TRANSLATE -> "live/translate-${dataset.id}-${target.id}"
        }
        val (auditOptions, auditSink) = AiTestMatrixSupport.createAuditContext(subDir)
        val (selectedModelId, summary) = runBlocking {
            val modelId = AiTestMatrixSupport.selectFastOrFirstModelId(target, providerOptions, liveTransport)
            val request = LocalisationAiRequest(
                operation = operation,
                project = project,
                file = loaded.targetFile,
                contexts = entries,
                providerOptions = providerOptions,
                modelOptions = AiModelOptions(id = modelId),
                presetId = target.id,
                targetLocale = targetLocale,
                aiOptions = LocalisationAiOptions(auditOptions = auditOptions),
            )
            modelId to LocalisationAiManager.execute(request, transport = liveTransport, auditSink = auditSink)
        }

        if (apiKey != null) {
            AiTestMatrixSupport.assertNoSecretLeaked(summary.toString(), apiKey, "${target.id} summary")
        }
        Assert.assertEquals(
            "[${target.id}] Processed count mismatch (model=$selectedModelId)",
            entries.size,
            summary.processedCount,
        )
        Assert.assertTrue(
            "[${target.id}] All processed entries must have non-blank newText (model=$selectedModelId)",
            entries.all { it.newText.isNotBlank() },
        )
        val expectedDirPrefix = when (operation) {
            LocalisationAiOperation.POLISH -> "localisation-polishing@"
            LocalisationAiOperation.TRANSLATE -> "localisation-translation@"
        }
        val sessionDir = Files.list(auditOptions.outputDirectory).use { stream ->
            stream.filter { it.fileName.toString().startsWith(expectedDirPrefix) }.findFirst().orElse(null)
        }
        Assert.assertNotNull("[${target.id}] Missing audit session dir $expectedDirPrefix", sessionDir)
        val chunk1 = sessionDir!!.resolve("chunks").resolve("001")
        Assert.assertTrue(Files.isRegularFile(chunk1.resolve("input.txt")))
        Assert.assertTrue(Files.isRegularFile(chunk1.resolve("output.txt")))
        println(
            "[AI LIVE MATRIX PASS] provider=${target.id}, dataset=${dataset.id}, op=$operation, " +
                "model=$selectedModelId, processed=${summary.processedCount}, warnings=${summary.warnings.size}, " +
                "tokens=${summary.usage?.totalTokens ?: -1}",
        )
    }

    private fun runInvalidApiKeyProbe(target: AiProviderMatrixTarget) {
        val fakeKey = AiTestMatrixSupport.INVALID_TEST_API_KEY
        val providerOptions = target.toProviderOptions(
            apiKey = fakeKey,
            baseUrl = target.resolveBaseUrl(),
            connectTimeoutMs = 10_000L,
            requestTimeoutMs = 30_000L,
            maxRetries = 0,
        )
        val provider = AiProviderRegistry.get(target.protocol)

        val failure = runCatching {
            runBlocking {
                val models = provider.listModels(providerOptions, liveTransport)
                // 部分聚合网关允许公开访问 GET /models，此时降级发送极小流式对话请求以触发鉴权校验
                val probeModelId = target.resolveExplicitModel()
                    ?: models.firstOrNull()?.id
                    ?: target.fallbackProbeModelId
                provider.streamChat(
                    providerOptions = providerOptions,
                    modelOptions = AiModelOptions(id = probeModelId, maxTokens = 8),
                    request = AiChatRequest(messages = listOf(AiMessage(AiRole.USER, "Reply OK"))),
                    transport = liveTransport,
                ).toList()
            }
        }.exceptionOrNull()

        Assert.assertNotNull("[${target.id}] Expected authentication failure with invalid key", failure)
        Assert.assertTrue(
            "[${target.id}] Expected AiHttpException, got ${failure!!::class.simpleName}: ${failure.message}",
            failure is AiHttpException,
        )
        val httpEx = failure as AiHttpException
        AiTestMatrixSupport.assertNoSecretLeaked(httpEx.message, fakeKey, "${target.id} invalid-key httpEx.message")
        AiTestMatrixSupport.assertNoSecretLeaked(httpEx.rawBody, fakeKey, "${target.id} invalid-key httpEx.rawBody")

        Assert.assertTrue(
            "[${target.id}] Expected statusCode in {400, 401, 403} or AiError.Authentication, " +
                "got status=${httpEx.statusCode}, error=${httpEx.error}",
            httpEx.error is AiError.Authentication || httpEx.statusCode in listOf(400, 401, 403),
        )
        Assert.assertFalse("[${target.id}] Authentication error should not be retryable", httpEx.isRetryable)
        println(
            "[AI LIVE AUTH FAILURE VERIFIED] provider=${target.id}, status=${httpEx.statusCode}, " +
                "errorType=${httpEx.error::class.simpleName}, retryable=${httpEx.isRetryable}",
        )
    }
}
