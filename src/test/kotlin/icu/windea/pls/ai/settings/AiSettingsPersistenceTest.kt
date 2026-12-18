package icu.windea.pls.ai.settings

import com.intellij.configurationStore.deserialize
import com.intellij.configurationStore.saveSettings
import com.intellij.configurationStore.serialize
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.PathManager
import com.intellij.openapi.util.JDOMUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.testFramework.runInEdtAndWait
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.provider.AiModality
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiThinkingLevel
import icu.windea.pls.ai.provider.presets.AiProviderPresets
import icu.windea.pls.base.settings.ChronicleConfigSettings
import icu.windea.pls.model.constants.ChronicleConstants
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.JCheckBox

/**
 * 平台容器下 [AiSettingsService] 与 [AiSettings] 的 XML 持久化往返集成测试。
 *
 * @see AiSettingsService
 * @see AiSettings
 * @see AiSettingsConfigurable
 */
@RunWith(JUnit4::class)
class AiSettingsPersistenceTest : BasePlatformTestCase() {
    override fun runInDispatchThread(): Boolean = false

    // region XML Persistence

    @Test
    fun xmlPersistenceRoundTrip_preservesNestedFlatModelsAndDefaults() {
        val original = AiSettings(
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

        // 验证原生 SerializablePersistentStateComponent<State> + KotlinxSerializationBinding XML 往返与兼容性
        val service = AiSettingsService.getInstance()
        val backup = service.state
        try {
            service.loadState(original)
            val serializedElement = serialize(service.state)!!
            val xmlText = JDOMUtil.writeElement(serializedElement)
            Assert.assertTrue(xmlText.contains("deepseek"))
            Assert.assertTrue(xmlText.contains("CDATA"))

            val reloadedService = AiSettingsService()
            reloadedService.loadState(deserialize<AiSettings>(JDOMUtil.load(xmlText)))
            Assert.assertEquals(original, reloadedService.state)
            Assert.assertTrue(reloadedService.isEnabled())
            Assert.assertTrue(reloadedService.isLocalisationTranslationEnabled())
            Assert.assertFalse(reloadedService.isLocalisationPolishingEnabled())

            val selection = reloadedService.state.resolveSelection()
            Assert.assertNotNull(selection)
            Assert.assertEquals("deepseek", selection!!.first.id)
            Assert.assertEquals("deepseek-chat", selection.second.id)

            // 验证 KotlinxSerializationBinding 部分字段反序列化与未知字段忽略（encodeDefaults=false + ignoreUnknownKeys=true）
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
            val partialService = AiSettingsService()
            partialService.loadState(deserialize<AiSettings>(partialXml))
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
            val emptyService = AiSettingsService()
            emptyService.loadState(deserialize<AiSettings>(JDOMUtil.load("""<component name="ChronicleAiSettings" />""")))
            Assert.assertEquals(AiSettings(), emptyService.state)

            // 回归验证：save(...) 与 updateDefaultSelection(...) 会递增 stateModificationCount 以触发平台持久化落盘，而 loadState(...) 不会
            val beforeModCount = service.stateModificationCount
            service.save(original)
            val afterSaveModCount = service.stateModificationCount
            Assert.assertTrue(
                "AiSettings.save must increment stateModificationCount so IDE persists settings across restarts",
                afterSaveModCount > beforeModCount,
            )
            service.updateDefaultSelection(providerId = "custom", modelId = "custom-model")
            Assert.assertTrue(
                "AiSettings.updateDefaultSelection must increment stateModificationCount",
                service.stateModificationCount > afterSaveModCount,
            )
            Assert.assertEquals("custom", service.state.defaultProviderId)
            Assert.assertEquals("custom-model", service.state.defaultModelId)
            service.save(original)
            Assert.assertEquals(original, service.state)
        } finally {
            service.loadState(backup)
        }
    }

    // endregion

    // region State Store & Configurable

    @Test
    fun stateStoreSave_configurableAndPreExistingXmlPersistAcrossRestart() {
        val service = AiSettingsService.getInstance()
        val backup = service.state
        val configSettings = ChronicleConfigSettings.getInstance()
        val backupOverrideBuiltIn = configSettings.state.overrideBuiltIn
        val optionsDir = Path.of(PathManager.getOptionsPath())
        val settingsFile = optionsDir.resolve(ChronicleConstants.pluginSettingsFileName)
        val originalXmlExists = Files.exists(settingsFile)
        val originalXmlContent = if (originalXmlExists) Files.readString(settingsFile) else null

        val configuredState = AiSettings(
            enabled = true,
            defaultProviderId = "deepseek",
            defaultModelId = "deepseek-flash",
            providers = listOf(
                AiProviderSettings.fromPreset(AiProviderPresets.DEEPSEEK).copy(
                    models = listOf(
                        AiModelSettings(
                            id = "deepseek-flash",
                            enabled = true,
                            supportsThinking = true,
                            supportedThinkingLevels = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH),
                            thinkingLevel = AiThinkingLevel.NONE,
                            inputModalities = setOf(AiModality.TEXT),
                            outputModalities = setOf(AiModality.TEXT),
                        ),
                    ),
                ),
            ),
            features = AiFeatureSettings(extraInstructions = "Keep glossary terms."),
        )

        try {
            // 模拟同文件已存在 PlsConfigSettings 时通过 AiSettingsConfigurable 提交修改并用 forceSavingAllSettings=false 落盘
            configSettings.state.overrideBuiltIn = true
            runBlocking {
                saveSettings(ApplicationManager.getApplication(), forceSavingAllSettings = true)
            }
            Assert.assertTrue(Files.exists(settingsFile))

            runInEdtAndWait {
                val configurable = AiSettingsConfigurable()
                val panel = configurable.createComponent()
                try {
                    // 模拟在设置 UI 勾选启用 AI，并通过 save + createComponent/apply 全链路验证
                    service.save(configuredState.copy(enabled = false))
                    configurable.reset()
                    Assert.assertFalse(configurable.isModified)

                    val enableCheckBox = findCheckBox(panel, ChronicleAiBundle.message("settings.ai.general.enable"))
                    Assert.assertNotNull("Expected enable AI checkbox in configurable panel", enableCheckBox)
                    enableCheckBox!!.isSelected = true
                    Assert.assertTrue("Configurable must report modified after checkbox toggle", configurable.isModified)

                    configurable.apply()
                    Assert.assertFalse("Configurable must not remain modified after apply()", configurable.isModified)
                } finally {
                    configurable.disposeUIResources()
                }
            }

            runBlocking {
                saveSettings(ApplicationManager.getApplication(), forceSavingAllSettings = false)
            }

            val content = Files.readString(settingsFile)
            Assert.assertTrue("Expected PlsConfigSettings in $settingsFile, actual:\n$content", content.contains("PlsConfigSettings"))
            Assert.assertTrue("Expected ChronicleAiSettings in $settingsFile, actual:\n$content", content.contains("ChronicleAiSettings"))
            Assert.assertTrue("Expected deepseek-flash in $settingsFile, actual:\n$content", content.contains("deepseek-flash"))

            // 模拟重启：经由 KotlinxSerializationBinding / deserialize + loadState 从磁盘 XML 重新加载新 AiSettings 实例
            val root = JDOMUtil.load(content)
            val componentEl = root.getChildren("component").firstOrNull { it.getAttributeValue("name") == "ChronicleAiSettings" }
            Assert.assertNotNull("Missing <component name=\"ChronicleAiSettings\">", componentEl)
            val reloaded = AiSettingsService()
            reloaded.loadState(deserialize<AiSettings>(componentEl!!))
            Assert.assertEquals(configuredState, reloaded.state)
        } finally {
            configSettings.state.overrideBuiltIn = backupOverrideBuiltIn
            service.loadState(backup)
            if (originalXmlExists && originalXmlContent != null) {
                Files.writeString(settingsFile, originalXmlContent)
            } else {
                Files.deleteIfExists(settingsFile)
            }
        }
    }

    // endregion

    // region Helpers

    private fun findCheckBox(component: java.awt.Component, text: String): JCheckBox? {
        if (component is JCheckBox && component.text == text) return component
        if (component is java.awt.Container) {
            for (child in component.components) {
                findCheckBox(child, text)?.let { return it }
            }
        }
        return null
    }

    // endregion
}
