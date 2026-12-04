package icu.windea.pls.ai.providers

import kotlinx.serialization.json.JsonObject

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
