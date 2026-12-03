package icu.windea.pls.ai.settings

import com.intellij.openapi.components.PersistentStateComponentWithModificationTracker
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import icu.windea.pls.ai.audit.AiAuditOptions
import icu.windea.pls.ai.context.AiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.providers.AiModality
import icu.windea.pls.ai.providers.AiModelDescriptor
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiProtocol
import icu.windea.pls.ai.providers.AiProviderOptions
import icu.windea.pls.ai.providers.AiProviderPreset
import icu.windea.pls.ai.providers.AiProviderPresets
import icu.windea.pls.ai.providers.AiThinkingLevel
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.core.data.JsonOptions
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.model.constants.ChronicleConstants
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.jdom.CDATA
import org.jdom.Element
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * AI 模块持久化设置（垂直自包含于 `icu.windea.pls.ai.settings`）。
 *
 * 采用 [PersistentStateComponentWithModificationTracker]`<Element>` + 内部 [JsonService]（`<state><![CDATA[...]]></state>`）
 * 结合扁平 `@Serializable` 不可变状态模型：
 * - 不直接保存明文 API Key 或挂载同步凭据属性委托，API Key 由 [AiCredentialManager] 按稳定提供商 ID 异步读写；
 * - 避开跨插件类加载器下 `KotlinxSerializationBinding` / `XmlSerializer` 的绑定不确定性，确保与同文件 `BaseState` 组件共同稳定落盘；
 * - 通过纯方法将持久化状态投影为运行时不可变的 `Options`（[AiProviderOptions]、[AiModelOptions]、[LocalisationAiContextOptions]、[LocalisationAiOptions]）。
 */
@Service
@State(name = "ChronicleAiSettings", storages = [Storage(ChronicleConstants.pluginSettingsFileName)])
class AiSettings : PersistentStateComponentWithModificationTracker<Element> {
    private val _state = AtomicReference(State())
    private val _modificationCount = AtomicLong(0L)

    /** 当前内存中的 AI 配置快照。 */
    val state: State
        get() = _state.get()

    fun isEnabled(): Boolean = state.enabled

    fun isLocalisationTranslationEnabled(): Boolean = state.enabled && state.features.enableLocalisationTranslation

    fun isLocalisationPolishingEnabled(): Boolean = state.enabled && state.features.enableLocalisationPolishing

    override fun getStateModificationCount(): Long = _modificationCount.get()

    override fun getState(): Element {
        val root = Element("component")
        val current = _state.get()
        if (current != State()) {
            val jsonText = JsonService.write(current, persistenceJsonOptions)
            root.addContent(Element("state").addContent(CDATA(jsonText)))
        }
        return root
    }

    override fun loadState(state: Element) {
        val jsonText = state.getChildTextTrim("state")?.takeIf { it.isNotEmpty() } ?: state.textTrim
        if (jsonText.isEmpty()) {
            _state.set(State())
            return
        }
        val decoded = runCatching {
            JsonService.read<State>(jsonText, persistenceJsonOptions)
        }.onFailure { error ->
            logger.warn("Failed to deserialize ChronicleAiSettings state from XML; falling back to defaults.", error)
        }.getOrDefault(State())
        _state.set(decoded)
    }

    override fun noStateLoaded() {
        _state.set(State())
    }

    /** 仅更新内存状态，用于测试还原或内部重放，不主动递增修改计数。 */
    fun loadState(state: State) {
        _state.set(state)
    }

    /** 以不可变转换更新持久化状态，并递增修改计数以通知平台存储写盘。 */
    fun update(transform: (State) -> State): State {
        val updated = _state.updateAndGet { prev -> transform(prev) }
        _modificationCount.incrementAndGet()
        return updated
    }

    /**
     * 持久化状态根节点（扁平 `@Serializable` 结构）。
     *
     * @property enabled AI 能力总开关。
     * @property defaultProviderId 默认选中的服务提供商 ID（为空表示未选择）。
     * @property defaultModelId 默认选中的模型 ID（为空表示未选择）。
     * @property providers 已配置的服务提供商列表。
     * @property features 各 AI 功能子开关与全局附加说明。
     * @property context 上下文注入与预算配置。
     * @property behavior 分块、校验与网络传输行为细节。
     */
    @Serializable
    data class State(
        val enabled: Boolean = false,
        val defaultProviderId: String? = null,
        val defaultModelId: String? = null,
        val providers: List<AiProviderSettings> = emptyList(),
        val features: AiFeatureSettings = AiFeatureSettings(),
        val context: AiContextSettings = AiContextSettings(),
        val behavior: AiBehaviorSettings = AiBehaviorSettings(),
    ) {
        /** 按 [providerId]（缺省回退至 [defaultProviderId]）解析已启用的提供商配置。 */
        fun resolveEnabledProvider(providerId: String? = defaultProviderId): AiProviderSettings? {
            val targetId = providerId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return providers.firstOrNull { it.enabled && it.id == targetId }
        }

        /**
         * 解析最终选定的已启用 `(Provider, Model)` 组合；若配置缺失、禁用或未选定模型则返回 `null`。
         */
        fun resolveSelection(
            providerId: String? = defaultProviderId,
            modelId: String? = defaultModelId,
        ): Pair<AiProviderSettings, AiModelSettings>? {
            val provider = resolveEnabledProvider(providerId) ?: return null
            val targetModelId = modelId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val model = provider.models.firstOrNull { it.enabled && it.id == targetModelId } ?: return null
            return provider to model
        }

        /** 返回全部已启用且至少包含一个已启用模型的提供商列表。 */
        @Suppress("unused")
        fun enabledProvidersWithModels(): List<AiProviderSettings> {
            return providers.filter { it.enabled && it.models.any { m -> m.enabled } }
        }

        /** 投影为本地化 AI 编排器的不可变运行期选项。 */
        fun toLocalisationAiOptions(): LocalisationAiOptions {
            return behavior.toLocalisationAiOptions(context.toOptions())
        }
    }

    companion object {
        private val logger = logger<AiSettings>()
        private val persistenceJsonOptions = JsonOptions(
            prettyPrint = true,
            encodeDefaults = false,
            explicitNulls = false,
            ignoreUnknownKeys = true,
        )

        @JvmStatic
        fun getInstance(): AiSettings = service()

        internal fun parseExtraBodyOrNull(rawJson: String?): JsonObject? {
            val trimmed = rawJson?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return runCatching { JsonService.read<JsonElement>(trimmed) as? JsonObject }.getOrNull()
        }
    }
}

/**
 * 单个 AI 服务提供商渠道的持久化设置。
 *
 * @property id 渠道稳定唯一标识（用于关联凭据与默认选择）。
 * @property name 展示名称。
 * @property enabled 是否启用该渠道。
 * @property protocol 底层通信协议。
 * @property baseUrl API 基础端点地址。
 * @property presetId 关联的内置预设 ID（若有，用于跳转控制台/计费页面等元数据）。
 * @property isAggregator 是否为多模型聚合中转服务商（用于快速模型选型策略）。
 * @property preferEnvApiKey 是否优先从环境变量读取 API Key。
 * @property apiKeyEnvNames 按优先级排列的候选环境变量名列表。
 * @property customHeaders 渠道级自定义 HTTP 请求头。
 * @property extraBodyJson 渠道级额外 JSON 请求体文本（需为合法 JSON 对象）。
 * @property connectTimeoutMs 可选渠道级连接超时覆盖（毫秒）。
 * @property requestTimeoutMs 可选渠道级请求超时覆盖（毫秒）。
 * @property maxRetries 可选渠道级重试次数覆盖。
 * @property models 该渠道下保存的模型列表。
 */
@Serializable
data class AiProviderSettings(
    val id: String = "",
    val name: String = "",
    val enabled: Boolean = true,
    val protocol: AiProtocol = AiProtocol.OPENAI,
    val baseUrl: String = "",
    val presetId: String? = null,
    val isAggregator: Boolean = false,
    val preferEnvApiKey: Boolean = false,
    val apiKeyEnvNames: List<String> = emptyList(),
    val customHeaders: Map<String, String> = emptyMap(),
    val extraBodyJson: String? = null,
    val connectTimeoutMs: Long? = null,
    val requestTimeoutMs: Long? = null,
    val maxRetries: Int? = null,
    val models: List<AiModelSettings> = emptyList(),
) {
    /** 查找匹配的内置预设元数据（用于获取控制台与计费链接等）。 */
    fun findPreset(): AiProviderPreset? {
        return presetId?.let { AiProviderPresets.findById(it) } ?: AiProviderPresets.findById(id)
    }

    /** 判定当前提供商是否应视为多模型聚合中转渠道。 */
    fun effectiveIsAggregator(): Boolean = isAggregator || (findPreset()?.isAggregator == true)

    /** 投影为运行时不可变的 [AiProviderOptions]。 */
    fun toOptions(
        resolvedApiKey: String?,
        behavior: AiBehaviorSettings = AiBehaviorSettings(),
    ): AiProviderOptions {
        return AiProviderOptions(
            id = id,
            name = name.ifBlank { id },
            protocol = protocol,
            baseUrl = baseUrl.trim(),
            apiKey = resolvedApiKey?.trim()?.takeIf { it.isNotEmpty() },
            apiKeyEnvNames = apiKeyEnvNames,
            isAggregator = effectiveIsAggregator(),
            customHeaders = customHeaders,
            extraBody = AiSettings.parseExtraBodyOrNull(extraBodyJson),
            connectTimeoutMs = (connectTimeoutMs ?: behavior.connectTimeoutMs).coerceAtLeast(100L),
            requestTimeoutMs = (requestTimeoutMs ?: behavior.requestTimeoutMs).coerceAtLeast(500L),
            maxRetries = (maxRetries ?: behavior.maxRetries).coerceAtLeast(0),
        )
    }

    companion object {
        /** 基于内置预设 [preset] 创建初始提供商配置。 */
        fun fromPreset(preset: AiProviderPreset, id: String = preset.id): AiProviderSettings {
            return AiProviderSettings(
                id = id,
                name = preset.name,
                enabled = true,
                protocol = preset.protocol,
                baseUrl = preset.defaultBaseUrl,
                presetId = preset.id,
                isAggregator = preset.isAggregator,
                preferEnvApiKey = false,
                apiKeyEnvNames = preset.apiKeyEnvNames,
            )
        }
    }
}

/**
 * 单个模型的持久化设置。
 *
 * @property id 模型标识符（发送至 API 的 `model` 字段）。
 * @property displayName 可选展示名称，为空时回退至 [id]。
 * @property enabled 是否在快速选择列表中启用该模型。
 * @property temperature 可选默认采样温度。
 * @property maxTokens 可选默认最大输出 Token 上限。
 * @property supportsThinking 是否支持推理/思考过程输出。
 * @property supportedThinkingLevels 模型支持的思考等级集合。
 * @property thinkingLevel 思考等级设置（默认 [AiThinkingLevel.AUTO] 按安全最低/关闭策略处理）。
 * @property contextLength 可选上下文窗口长度元数据。
 * @property inputModalities 支持的输入模态集合（默认仅含 [AiModality.TEXT]）。
 * @property outputModalities 支持的输出模态集合（默认仅含 [AiModality.TEXT]）。
 * @property customHeaders 模型级自定义 HTTP 请求头。
 * @property extraBodyJson 模型级额外 JSON 请求体文本（需为合法 JSON 对象）。
 */
@Serializable
data class AiModelSettings(
    val id: String = "",
    val displayName: String = "",
    val enabled: Boolean = true,
    val temperature: Double? = null,
    val maxTokens: Int? = null,
    val supportsThinking: Boolean = false,
    val supportedThinkingLevels: Set<AiThinkingLevel> = emptySet(),
    val thinkingLevel: AiThinkingLevel = AiThinkingLevel.AUTO,
    val contextLength: Int? = null,
    val inputModalities: Set<AiModality> = AiModelDescriptor.DEFAULT_MODALITIES,
    val outputModalities: Set<AiModality> = AiModelDescriptor.DEFAULT_MODALITIES,
    val customHeaders: Map<String, String> = emptyMap(),
    val extraBodyJson: String? = null,
) {
    /** 返回面向界面展示的名称。 */
    fun effectiveDisplayName(): String = displayName.trim().ifEmpty { id }

    /** 投影为运行时不可变的 [AiModelOptions]。 */
    fun toOptions(): AiModelOptions {
        return AiModelOptions(
            id = id.trim(),
            displayName = effectiveDisplayName(),
            temperature = temperature,
            maxTokens = maxTokens,
            supportsThinking = supportsThinking,
            supportedThinkingLevels = supportedThinkingLevels,
            thinkingLevel = thinkingLevel,
            contextLength = contextLength,
            inputModalities = inputModalities.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES },
            outputModalities = outputModalities.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES },
            customHeaders = customHeaders,
            extraBody = AiSettings.parseExtraBodyOrNull(extraBodyJson),
        )
    }

    companion object {
        /** 从在线拉取或静态推断得到的 [AiModelDescriptor] 构造可持久化的 [AiModelSettings]。 */
        fun fromDescriptor(descriptor: AiModelDescriptor, enabled: Boolean = true): AiModelSettings {
            return AiModelSettings(
                id = descriptor.id,
                displayName = descriptor.displayName.takeIf { it != descriptor.id }.orEmpty(),
                enabled = enabled,
                supportsThinking = descriptor.supportsThinking,
                supportedThinkingLevels = descriptor.supportedThinkingLevels,
                contextLength = descriptor.contextLength,
                inputModalities = descriptor.inputModalities.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES },
                outputModalities = descriptor.outputModalities.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES },
            )
        }
    }
}

/**
 * AI 功能开关与全局默认附加说明设置。
 *
 * @property enableLocalisationTranslation 是否启用本地化翻译相关动作与意向。
 * @property enableLocalisationPolishing 是否启用本地化润色相关动作与意向。
 * @property extraInstructions 持久化保存的全局多行附加要求文本。
 */
@Serializable
data class AiFeatureSettings(
    val enableLocalisationTranslation: Boolean = true,
    val enableLocalisationPolishing: Boolean = true,
    val extraInstructions: String = "",
)

/**
 * 上下文注入开关与预算持久化设置（默认全部启用）。
 */
@Serializable
data class AiContextSettings(
    val enabled: Boolean = true,
    val includeMetadata: Boolean = true,
    val includeKeyNamespaceHints: Boolean = true,
    val includeNeighborEntries: Boolean = true,
    val neighborWindowSize: Int = LocalisationAiContextOptions.DEFAULT_NEIGHBOR_WINDOW_SIZE,
    val includeOtherLocaleReferences: Boolean = true,
    val referenceLocales: List<String> = LocalisationAiContextOptions.DEFAULT_REFERENCE_LOCALES,
    val maxReferenceEntries: Int = LocalisationAiContextOptions.DEFAULT_MAX_REFERENCE_ENTRIES,
    val includeRichTextSyntaxNotes: Boolean = true,
    val includeSyntheticMemory: Boolean = true,
    val maxMemoryAnchors: Int = LocalisationAiContextOptions.DEFAULT_MAX_MEMORY_ANCHORS,
    val includeParameterResolutions: Boolean = true,
    val includeConceptResolutions: Boolean = true,
    val maxResolutionDepth: Int = LocalisationAiContextOptions.DEFAULT_MAX_RESOLUTION_DEPTH,
    val maxResolvedReferences: Int = LocalisationAiContextOptions.DEFAULT_MAX_RESOLVED_REFERENCES,
    val preferPreferredLocaleForReferences: Boolean = true,
    val maxContextChars: Int = AiContextOptions.DEFAULT_MAX_CONTEXT_CHARS,
    val maxEstimatedTokens: Int = AiContextOptions.DEFAULT_MAX_ESTIMATED_TOKENS,
) {
    /** 投影为运行时不可变的 [LocalisationAiContextOptions]。 */
    fun toOptions(): LocalisationAiContextOptions {
        return LocalisationAiContextOptions(
            enabled = enabled,
            includeMetadata = includeMetadata,
            includeKeyNamespaceHints = includeKeyNamespaceHints,
            includeNeighborEntries = includeNeighborEntries,
            neighborWindowSize = neighborWindowSize.coerceAtLeast(0),
            includeOtherLocaleReferences = includeOtherLocaleReferences,
            referenceLocales = referenceLocales.map { it.trim() }.filter { it.isNotEmpty() },
            maxReferenceEntries = maxReferenceEntries.coerceAtLeast(0),
            includeRichTextSyntaxNotes = includeRichTextSyntaxNotes,
            includeSyntheticMemory = includeSyntheticMemory,
            maxMemoryAnchors = maxMemoryAnchors.coerceAtLeast(0),
            includeParameterResolutions = includeParameterResolutions,
            includeConceptResolutions = includeConceptResolutions,
            maxResolutionDepth = maxResolutionDepth.coerceAtLeast(0),
            maxResolvedReferences = maxResolvedReferences.coerceAtLeast(0),
            preferPreferredLocaleForReferences = preferPreferredLocaleForReferences,
            maxContextChars = maxContextChars.coerceAtLeast(0),
            maxEstimatedTokens = maxEstimatedTokens.coerceAtLeast(0),
        )
    }
}

/**
 * 分块、校验、审计与网络传输行为细节持久化设置。
 */
@Serializable
data class AiBehaviorSettings(
    val chunkMaxEntries: Int = LocalisationAiOptions.DEFAULT_CHUNK_MAX_ENTRIES,
    val chunkMaxChars: Int = LocalisationAiOptions.DEFAULT_CHUNK_MAX_CHARS,
    val chunkMaxEstimatedTokens: Int = LocalisationAiOptions.DEFAULT_CHUNK_MAX_ESTIMATED_TOKENS,
    val validateRichTextDelimiters: Boolean = true,
    val failOnKeyMismatch: Boolean = true,
    val enableAudit: Boolean = false,
    val connectTimeoutMs: Long = AiHttpTransport.DEFAULT_CONNECT_TIMEOUT_MS,
    val requestTimeoutMs: Long = AiHttpTransport.DEFAULT_REQUEST_TIMEOUT_MS,
    val maxRetries: Int = AiHttpTransport.DEFAULT_MAX_RETRIES,
) {
    /** 投影为运行时不可变的 [LocalisationAiOptions]。 */
    fun toLocalisationAiOptions(contextOptions: LocalisationAiContextOptions): LocalisationAiOptions {
        return LocalisationAiOptions(
            chunkMaxEntries = chunkMaxEntries.coerceAtLeast(1),
            chunkMaxChars = chunkMaxChars.coerceAtLeast(1),
            chunkMaxEstimatedTokens = chunkMaxEstimatedTokens.coerceAtLeast(1),
            contextOptions = contextOptions,
            validateRichTextDelimiters = validateRichTextDelimiters,
            failOnKeyMismatch = failOnKeyMismatch,
            auditOptions = AiAuditOptions(enabled = enableAudit),
        )
    }
}
