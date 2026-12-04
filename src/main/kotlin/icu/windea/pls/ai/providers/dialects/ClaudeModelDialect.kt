package icu.windea.pls.ai.providers.dialects

import icu.windea.pls.ai.providers.AiModelDialect
import icu.windea.pls.ai.providers.AiModelThinkingCapability
import icu.windea.pls.ai.providers.AiThinkingLevel

/**
 * Anthropic Claude 模型方言（支持自适应 `adaptive` 与预算思考版本区分）。
 *
 * Claude 3.7/4.x 支持按 `budget_tokens` 开关思考，Claude 4.6+ 则采用 `adaptive` 思考与 `output_config.effort` 调节深度。
 *
 * 参考文档：[Anthropic Extended Thinking](https://docs.anthropic.com/en/docs/build-with-claude/extended-thinking)。
 */
class ClaudeModelDialect : AiModelDialect {
    private val adaptiveRegex = Regex("""claude-(?:[a-z]+-)?(?:4[.-][6-9]|[5-9](?:[.-]\d+)?)(?:[-_.a-z0-9]*)""")
    private val thinkingRegex = Regex("""claude-(?:3[.-]7|(?:[a-z]+-)?4(?:[.-]\d+)?|[5-9](?:[.-]\d+)?)(?:[-_.a-z0-9]*)""")

    override fun matches(normalizedModelId: String, providerHost: String?): Boolean {
        return normalizedModelId.startsWith("claude-")
    }

    fun isAdaptive(normalizedModelId: String): Boolean = adaptiveRegex.matches(normalizedModelId)

    override fun inferThinking(normalizedModelId: String): AiModelThinkingCapability? {
        if (!matches(normalizedModelId)) return null
        if (isAdaptive(normalizedModelId)) {
            return AiModelThinkingCapability(
                supportsThinking = true,
                supportedLevels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        if (thinkingRegex.matches(normalizedModelId)) {
            return AiModelThinkingCapability(
                supportsThinking = true,
                supportedLevels = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        return null
    }

    companion object {
        @JvmField
        val DEFAULT: ClaudeModelDialect = ClaudeModelDialect()
    }
}
