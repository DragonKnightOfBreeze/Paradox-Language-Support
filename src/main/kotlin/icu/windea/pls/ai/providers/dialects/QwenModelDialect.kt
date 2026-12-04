package icu.windea.pls.ai.providers.dialects

import icu.windea.pls.ai.providers.AiThinkingLevel

/**
 * Qwen 思考模型方言（`qwen3*` 非 instruct/embedding 变体与 `qwq*`）。
 */
class QwenModelDialect : AiModelDialect {
    override fun matches(normalizedModelId: String, providerHost: String?): Boolean {
        return normalizedModelId.startsWith("qwen3") || normalizedModelId.startsWith("qwq")
    }

    override fun inferThinking(normalizedModelId: String): AiModelThinkingCapability? {
        if ((normalizedModelId.startsWith("qwen3") && !normalizedModelId.contains("instruct") && !normalizedModelId.contains("embedding")) ||
            normalizedModelId.startsWith("qwq")
        ) {
            return AiModelThinkingCapability(
                supportsThinking = true,
                supportedLevels = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        return null
    }

    companion object {
        @JvmField
        val DEFAULT: QwenModelDialect = QwenModelDialect()
    }
}
