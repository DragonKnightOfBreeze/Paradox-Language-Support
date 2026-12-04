package icu.windea.pls.ai.providers.dialects

import icu.windea.pls.ai.providers.AiModelDialect
import icu.windea.pls.ai.providers.AiModelThinkingCapability
import icu.windea.pls.ai.providers.AiThinkingLevel

/**
 * OpenAI 原生推理与开放权重模型方言（`o1`/`o3`/`o4`、`gpt-5+` 非 `chat` 变体及 `gpt-oss`）。
 *
 * 在 OpenAI Chat Completions 接口下统一映射为顶层 `reasoning_effort` 字段（`minimal`/`low`/`medium`/`high`）。
 *
 * 参考文档：[OpenAI Reasoning Models](https://platform.openai.com/docs/guides/reasoning)。
 */
class OpenAiModelDialect : AiModelDialect {
    override fun matches(normalizedModelId: String, providerHost: String?): Boolean {
        return isOSeries(normalizedModelId) ||
            normalizedModelId.startsWith("gpt-5") ||
            normalizedModelId.startsWith("gpt-6") ||
            normalizedModelId.startsWith("gpt-oss")
    }

    override fun inferThinking(normalizedModelId: String): AiModelThinkingCapability? {
        if (isOSeries(normalizedModelId) || normalizedModelId.startsWith("gpt-oss")) {
            return AiModelThinkingCapability(
                supportsThinking = true,
                supportedLevels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        if ((normalizedModelId.startsWith("gpt-5") || normalizedModelId.startsWith("gpt-6")) && !normalizedModelId.contains("chat")) {
            val levels = if (normalizedModelId.contains("pro")) {
                setOf(AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            } else {
                setOf(AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            }
            return AiModelThinkingCapability(supportsThinking = true, supportedLevels = levels)
        }
        return null
    }

    private fun isOSeries(normalizedModelId: String): Boolean {
        return normalizedModelId == "o1" || normalizedModelId.startsWith("o1-") ||
            normalizedModelId == "o3" || normalizedModelId.startsWith("o3-") ||
            normalizedModelId == "o4" || normalizedModelId.startsWith("o4-")
    }

    companion object {
        @JvmField
        val DEFAULT: OpenAiModelDialect = OpenAiModelDialect()
    }
}
