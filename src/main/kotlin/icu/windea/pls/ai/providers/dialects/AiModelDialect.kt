package icu.windea.pls.ai.providers.dialects

import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiProviderOptions
import icu.windea.pls.ai.providers.AiThinkingLevel
import kotlinx.serialization.json.JsonObject
import icu.windea.pls.ai.providers.AiProvider

/**
 * 特定模型家族/厂商的思考能力推断结果。
 */
data class AiModelThinkingCapability(
    val supportsThinking: Boolean = false,
    val supportedLevels: Set<AiThinkingLevel> = emptySet(),
)

/**
 * OpenAI 兼容协议下的模型方言思考参数载体。
 */
data class AiOpenAiThinkingRequestParams(
    val reasoningEffort: String? = null,
    val thinking: JsonObject? = null,
)

/**
 * 轻量模型厂商方言契约，用于封装跨兼容渠道复用的模型能力推断与思考参数格式方言。
 *
 * 各具体方言按厂商文档定义模型 ID 前缀识别、`AiThinkingLevel` 能力集合及 OpenAI 兼容通道的专属请求参数映射：
 * - [OpenAiModelDialect]
 * - [DeepSeekModelDialect]
 * - [ClaudeModelDialect]
 * - [GeminiModelDialect]
 * - [QwenModelDialect]
 *
 * @see AiProvider
 */
interface AiModelDialect {
    /** 判断当前方言是否适用于归一化后的模型 ID [normalizedModelId] 与可选端点主机 [providerHost]。 */
    fun matches(normalizedModelId: String, providerHost: String? = null): Boolean

    /** 根据归一化模型 ID 推断思考能力与支持的思考等级；不匹配时返回 `null`。 */
    fun inferThinking(normalizedModelId: String): AiModelThinkingCapability?

    /** 可选在 OpenAI 兼容请求下生成厂商专属思考控制参数；返回 `null` 时由协议适配器按默认策略处理。 */
    fun buildOpenAiThinkingParams(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
        effectiveSupportsThinking: Boolean,
        effectiveSupportedLevels: Set<AiThinkingLevel>,
    ): AiOpenAiThinkingRequestParams? = null
}

