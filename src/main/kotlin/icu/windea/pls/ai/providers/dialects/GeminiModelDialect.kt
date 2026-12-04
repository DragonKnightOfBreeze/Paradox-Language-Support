package icu.windea.pls.ai.providers.dialects

import icu.windea.pls.ai.providers.AiModelDialect
import icu.windea.pls.ai.providers.AiModelThinkingCapability
import icu.windea.pls.ai.providers.AiThinkingLevel

/**
 * Google Gemini 模型方言（涵盖 Gemini 2.5 预算模式及 Gemini 3+/4+ 等级模式）。
 *
 * Gemini 2.5 通过 `thinkingConfig.thinkingBudget` 控制（非 Pro 变体允许 `0` 关闭）；
 * Gemini 3+/4+ 通过 `thinkingConfig.thinkingLevel` 控制（其中 3.7+/4.x 及 Pro 变体最低为 `low`）。
 *
 * 参考文档：[Google Gemini Thinking Guide](https://ai.google.dev/gemini-api/docs/thinking)。
 */
class GeminiModelDialect : AiModelDialect {
    private val generationRegex = Regex("""gemini-(3|4)(?:\.(\d+))?(?:[-_.a-z0-9]*)""")

    override fun matches(normalizedModelId: String, providerHost: String?): Boolean {
        return normalizedModelId.startsWith("gemini-")
    }

    fun matchGeneration(normalizedModelId: String): MatchResult? = generationRegex.find(normalizedModelId)

    override fun inferThinking(normalizedModelId: String): AiModelThinkingCapability? {
        if (!matches(normalizedModelId)) return null
        val match = matchGeneration(normalizedModelId)
        if (match != null) {
            val major = match.groupValues[1].toIntOrNull() ?: 3
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            val isPro = normalizedModelId.contains("pro")
            val levels = if (major >= 4 || (major == 3 && minor >= 7) || isPro) {
                setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            } else {
                setOf(AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            }
            return AiModelThinkingCapability(supportsThinking = true, supportedLevels = levels)
        }
        if (normalizedModelId.startsWith("gemini-2.5")) {
            val isPro = normalizedModelId.contains("pro")
            val levels = if (isPro) {
                setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            } else {
                setOf(AiThinkingLevel.NONE, AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            }
            return AiModelThinkingCapability(supportsThinking = true, supportedLevels = levels)
        }
        if (normalizedModelId.contains("thinking")) {
            return AiModelThinkingCapability(
                supportsThinking = true,
                supportedLevels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        return null
    }

    companion object {
        @JvmField
        val DEFAULT: GeminiModelDialect = GeminiModelDialect()
    }
}
