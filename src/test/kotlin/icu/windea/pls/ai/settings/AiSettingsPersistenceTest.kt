package icu.windea.pls.ai.settings

import com.intellij.configurationStore.deserializeAndLoadState
import com.intellij.configurationStore.serialize
import com.intellij.openapi.util.JDOMUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.providers.AiProtocol
import icu.windea.pls.ai.providers.AiProviderPresets
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 平台容器下 [AiSettings] 与 [AiSettings.State] 的 XML 持久化往返集成测试。
 *
 * @see AiSettings
 */
@RunWith(JUnit4::class)
class AiSettingsPersistenceTest : BasePlatformTestCase() {
    @Test
    fun xmlPersistenceRoundTrip_preservesNestedFlatModelsAndDefaults() {
        val original = AiSettings.State(
            enabled = true,
            defaultProviderId = "deepseek",
            defaultModelId = "deepseek-chat",
            providers = listOf(
                AiProviderSettings.fromPreset(AiProviderPresets.DEEPSEEK).copy(
                    preferEnvApiKey = true,
                    customHeaders = mapOf("X-Custom-Header" to "v1"),
                    extraBodyJson = """{"reasoning":{"effort":"low"}}""",
                    connectTimeoutMs = 8_000L,
                    requestTimeoutMs = 45_000L,
                    maxRetries = 2,
                    models = listOf(
                        AiModelSettings(
                            id = "deepseek-chat",
                            displayName = "DeepSeek Chat",
                            enabled = true,
                            temperature = 0.2,
                            maxTokens = 4096,
                            supportsThinking = false,
                            customHeaders = mapOf("X-Model-Header" to "m1"),
                            extraBodyJson = """{"top_p":0.9}""",
                        ),
                    ),
                ),
                AiProviderSettings(
                    id = "local-ollama",
                    name = "Local Ollama",
                    enabled = false,
                    protocol = AiProtocol.OLLAMA,
                    baseUrl = "http://localhost:11434",
                    models = listOf(AiModelSettings(id = "qwen3:8b", enabled = true)),
                ),
            ),
            features = AiFeatureSettings(
                enableLocalisationTranslation = true,
                enableLocalisationPolishing = false,
                extraInstructions = "Line 1: keep sci-fi terminology.\nLine 2: concise UI text.",
            ),
            context = AiContextSettings(
                enabled = true,
                neighborWindowSize = 4,
                referenceLocales = listOf("l_english", "l_japanese"),
                maxReferenceEntries = 6,
                maxMemoryAnchors = 4,
                includeParameterResolutions = false,
                includeConceptResolutions = true,
                maxResolutionDepth = 3,
                maxResolvedReferences = 12,
                preferPreferredLocaleForReferences = false,
                maxContextChars = 5000,
                maxEstimatedTokens = 1500,
            ),
            behavior = AiBehaviorSettings(
                chunkMaxEntries = 40,
                chunkMaxChars = 5500,
                chunkMaxEstimatedTokens = 1600,
                validateRichTextDelimiters = false,
                failOnKeyMismatch = true,
                enableAudit = true,
                connectTimeoutMs = 10_000L,
                requestTimeoutMs = 90_000L,
                maxRetries = 1,
            ),
        )

        // 验证 IDEA 263 SerializablePersistentStateComponent + @Serializable (KotlinxSerializationBinding) 使用的 serialize / deserializeAndLoadState 往返
        val service = AiSettings.getInstance()
        val backup = service.state
        try {
            service.loadState(original)
            val serializedElement = serialize(service.state)
            Assert.assertNotNull(serializedElement)
            val xmlText = JDOMUtil.writeElement(serializedElement!!)
            Assert.assertTrue(xmlText.contains("deepseek"))
            Assert.assertTrue(xmlText.contains("CDATA"))

            val reloadedService = AiSettings()
            deserializeAndLoadState(reloadedService, JDOMUtil.load(xmlText))
            Assert.assertEquals(original, reloadedService.state)
            Assert.assertTrue(reloadedService.isEnabled())
            Assert.assertTrue(reloadedService.isLocalisationTranslationEnabled())
            Assert.assertFalse(reloadedService.isLocalisationPolishingEnabled())

            val selection = reloadedService.state.resolveSelection()
            Assert.assertNotNull(selection)
            Assert.assertEquals("deepseek", selection!!.first.id)
            Assert.assertEquals("deepseek-chat", selection.second.id)

            // 验证部分字段缺失与未知未来字段（ignoreUnknownKeys + 默认字段回退）时的兼容性
            val partialXml = JDOMUtil.load(
                """
                <component name="ChronicleAiSettings"><![CDATA[{
                  "enabled": true,
                  "defaultProviderId": "custom",
                  "unknownFutureField": "ignored",
                  "providers": [
                    {
                      "id": "custom",
                      "protocol": "GOOGLE",
                      "baseUrl": "https://example.invalid/v1beta"
                    }
                  ]
                }]]></component>
                """.trimIndent(),
            )
            val partialService = AiSettings()
            deserializeAndLoadState(partialService, partialXml)
            val partialState = partialService.state
            Assert.assertTrue(partialState.enabled)
            Assert.assertEquals("custom", partialState.defaultProviderId)
            Assert.assertEquals(1, partialState.providers.size)
            Assert.assertEquals(AiProtocol.GOOGLE, partialState.providers[0].protocol)
            Assert.assertTrue(partialState.features.enableLocalisationTranslation)
            Assert.assertTrue(partialState.context.enabled)
            Assert.assertEquals(AiContextSettings().referenceLocales, partialState.context.referenceLocales)
            Assert.assertTrue(partialState.context.includeParameterResolutions)
            Assert.assertTrue(partialState.context.includeConceptResolutions)
            Assert.assertEquals(2, partialState.context.maxResolutionDepth)
            Assert.assertEquals(8, partialState.context.maxResolvedReferences)
            Assert.assertTrue(partialState.context.preferPreferredLocaleForReferences)

            // 验证空元素（新配置或已删除存储节点）反序列化为默认 State
            val emptyService = AiSettings()
            deserializeAndLoadState(emptyService, JDOMUtil.load("""<component name="ChronicleAiSettings" />"""))
            Assert.assertEquals(AiSettings.State(), emptyService.state)

            // 回归验证：update(...) 会递增 stateModificationCount 以触发平台持久化落盘，而 loadState(...) 不会
            val beforeModCount = service.stateModificationCount
            service.update { original }
            Assert.assertTrue(
                "AiSettings.update must increment stateModificationCount so IDE persists settings across restarts",
                service.stateModificationCount > beforeModCount,
            )
            Assert.assertEquals(original, service.state)
        } finally {
            service.loadState(backup)
        }
    }
}
