package icu.windea.pls.ai.settings

import com.intellij.openapi.components.SerializablePersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import icu.windea.pls.model.constants.ChronicleConstants


/**
 * AI 模块的持久化设置服务。
 *
 * 采用平台原生的 [SerializablePersistentStateComponent] 与扁平 `@Serializable` 不可变状态模型：
 * - 不直接保存明文 API Key 或挂载同步凭据属性委托，API Key 由 [AiCredentialManager] 按稳定提供商 ID 异步读写；
 * - 编译期对齐平台内置 `kotlinx-serialization`（1.11.0）且不在插件 `lib/` 重复打包，避免 `PluginClassLoader` 自优先冲突导致平台绑定降级；
 * - 通过纯方法将持久化状态投影为运行时不可变的 `Options`。
 *
 * @see AiSettings
 */
@Service
@State(name = "ChronicleAiSettings", storages = [Storage(ChronicleConstants.pluginSettingsFileName)])
class AiSettingsService : SerializablePersistentStateComponent<AiSettings>(AiSettings()) {
    fun isEnabled(): Boolean = state.enabled

    fun isLocalisationTranslationEnabled(): Boolean = state.enabled && state.features.enableLocalisationTranslation

    fun isLocalisationPolishingEnabled(): Boolean = state.enabled && state.features.enableLocalisationPolishing

    /** 保存整体持久化状态并自动递增修改计数，用于设置面板应用提交。 */
    fun save(newState: AiSettings): AiSettings {
        return updateState { newState }
    }

    /** 语义更新默认服务提供商与模型选择并自动递增修改计数。 */
    fun updateDefaultSelection(
        providerId: String? = state.defaultProviderId,
        modelId: String? = state.defaultModelId,
    ): AiSettings {
        val normalizedProviderId = providerId?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedModelId = modelId?.trim()?.takeIf { it.isNotEmpty() }
        return updateState {
            it.copy(
                defaultProviderId = normalizedProviderId,
                defaultModelId = normalizedModelId,
            )
        }
    }

    companion object {
        @JvmStatic
        fun getInstance(): AiSettingsService = service()
    }
}
