package icu.windea.pls.ai.util

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.prompts.LocalisationAiOperation
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiModelSelector
import icu.windea.pls.ai.providers.AiProtocol
import icu.windea.pls.ai.providers.AiProviderOptions
import icu.windea.pls.ai.providers.AiProviderPresets
import icu.windea.pls.ai.providers.AiProviders
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 受 [ChronicleAssume.includeAi] 门控的真实端点端到端本地化 AI 冒烟测试。
 *
 * 默认测试构建中自动跳过；仅当显式开启 `-Dchronicle.test.include.ai=true` 且环境中存在对应 API Key 时执行。
 *
 * @see ParadoxLocalisationAiManager
 * @see AiModelSelector
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class LocalisationAiSmokeTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        ChronicleAssume.includeAi()
    }

    @After
    fun doTearDown() {
        clearIntegrationTest()
    }

    @Test
    fun smoke_openAiCompatibleTranslation() {
        val openAiKey = System.getenv("OPENAI_API_KEY")?.trim()?.takeIf { it.isNotEmpty() }
        val deepSeekKey = (System.getenv("DEEPSEEK_API_KEY") ?: System.getenv("DEEPSEEK_KEY"))
            ?.trim()?.takeIf { it.isNotEmpty() }

        val providerOptions = when {
            openAiKey != null -> AiProviderPresets.OPENAI.toOptions(
                baseUrl = System.getenv("OPENAI_BASE_URL")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: AiProviderPresets.OPENAI.defaultBaseUrl,
                apiKey = openAiKey,
            )
            deepSeekKey != null -> AiProviderPresets.DEEPSEEK.toOptions(
                baseUrl = System.getenv("DEEPSEEK_BASE_URL")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: AiProviderPresets.DEEPSEEK.defaultBaseUrl,
                apiKey = deepSeekKey,
            )
            else -> {
                Assume.assumeTrue("Missing OPENAI_API_KEY / DEEPSEEK_API_KEY / DEEPSEEK_KEY", false)
                return
            }
        }

        val explicitModel = (System.getenv("OPENAI_MODEL") ?: System.getenv("DEEPSEEK_MODEL"))
            ?.trim()?.takeIf { it.isNotEmpty() }

        runSmoke(providerOptions, explicitModel, LocalisationAiOperation.TRANSLATE)
    }

    @Test
    fun smoke_anthropicPolishing() {
        val apiKey = System.getenv("ANTHROPIC_API_KEY")?.trim()?.takeIf { it.isNotEmpty() }
        Assume.assumeTrue("Missing ANTHROPIC_API_KEY", apiKey != null)

        val providerOptions = AiProviderPresets.ANTHROPIC.toOptions(
            baseUrl = System.getenv("ANTHROPIC_BASE_URL")?.trim()?.takeIf { it.isNotEmpty() }
                ?: AiProviderPresets.ANTHROPIC.defaultBaseUrl,
            apiKey = apiKey,
        )
        val explicitModel = System.getenv("ANTHROPIC_MODEL")?.trim()?.takeIf { it.isNotEmpty() }

        runSmoke(providerOptions, explicitModel, LocalisationAiOperation.POLISH)
    }

    private fun runSmoke(
        providerOptions: AiProviderOptions,
        explicitModelId: String?,
        operation: LocalisationAiOperation,
    ) {
        myFixture.configureByFile("ai/wilderness_l_simp_chinese_stellaris.test.yml")
        val file = myFixture.file as ParadoxLocalisationFile
        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(file)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .filter { it.needProcess }
                .take(4)
                .toList()
        }
        Assert.assertTrue(contexts.isNotEmpty())

        val adapter = AiProviders.get(providerOptions.protocol)
        val summary = runBlocking {
            val resolvedModelId = explicitModelId ?: run {
                val models = adapter.listModels(providerOptions)
                AiModelSelector.selectFastModel(models)?.id
                    ?: models.firstOrNull()?.id
                    ?: if (providerOptions.protocol == AiProtocol.ANTHROPIC) "claude-3-5-haiku-latest" else null
            }
            requireNotNull(resolvedModelId) { "Failed to select a smoke-test model for ${providerOptions.id}" }

            val request = ParadoxLocalisationAiRequest(
                operation = operation,
                project = project,
                file = file,
                contexts = contexts,
                providerOptions = providerOptions,
                modelOptions = AiModelOptions(id = resolvedModelId),
                targetLocale = if (operation == LocalisationAiOperation.TRANSLATE) CwtLocaleConfig.resolveFallback() else null,
            )
            ParadoxLocalisationAiManager.execute(request)
        }

        Assert.assertEquals(contexts.size, summary.processedCount)
    }
}
