package icu.windea.pls.ai.providers.dialects

import icu.windea.pls.ai.providers.AiModelDialect
import icu.windea.pls.ai.providers.AiModelDialectSupport
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiModelThinkingCapability
import icu.windea.pls.ai.providers.AiOpenAiThinkingRequestParams
import icu.windea.pls.ai.providers.AiProviderOptions
import icu.windea.pls.ai.providers.AiThinkingLevel
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * DeepSeek 模型方言（区分纯推理模型 `deepseek-reasoner`/`deepseek-r1` 与新代混合思考模型 `deepseek-flash`/`chat`/`v3`/`v4`）。
 *
 * DeepSeek 官方端点的混合思考模型默认启用思考，关闭需显式传入 `thinking: { type: "disabled" }`；
 * OpenRouter 等兼容聚合渠道则统一使用顶层 `reasoning_effort`（含 `none`/`low`/`high`）。
 *
 * 参考文档：
 * - [DeepSeek API Docs](https://api-docs.deepseek.com/)
 * - [OpenRouter Reasoning Docs](https://openrouter.ai/docs/features/reasoning)
 */
class DeepSeekModelDialect : AiModelDialect {
    override fun matches(normalizedModelId: String, providerHost: String?): Boolean {
        return normalizedModelId.contains("deepseek") || (providerHost?.contains("deepseek") == true)
    }

    override fun inferThinking(normalizedModelId: String): AiModelThinkingCapability? {
        if (!normalizedModelId.startsWith("deepseek")) return null
        if (normalizedModelId == "deepseek-reasoner" ||
            normalizedModelId.startsWith("deepseek-reasoner-") ||
            normalizedModelId.startsWith("deepseek-r1") ||
            normalizedModelId.contains("thinking")
        ) {
            return AiModelThinkingCapability(
                supportsThinking = true,
                supportedLevels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.HIGH),
            )
        }
        if (normalizedModelId == "deepseek-flash" ||
            normalizedModelId.startsWith("deepseek-flash-") ||
            normalizedModelId == "deepseek-chat" ||
            normalizedModelId.startsWith("deepseek-chat-") ||
            normalizedModelId.startsWith("deepseek-v3") ||
            normalizedModelId.startsWith("deepseek-v4")
        ) {
            return AiModelThinkingCapability(
                supportsThinking = true,
                supportedLevels = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH),
            )
        }
        return null
    }

    override fun buildOpenAiThinkingParams(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
        effectiveSupportsThinking: Boolean,
        effectiveSupportedLevels: Set<AiThinkingLevel>,
    ): AiOpenAiThinkingRequestParams {
        if (!effectiveSupportsThinking) return AiOpenAiThinkingRequestParams()
        val supported = effectiveSupportedLevels.ifEmpty { setOf(AiThinkingLevel.LOW, AiThinkingLevel.HIGH) }
        val effectiveLevel = if (modelOptions.thinkingLevel == AiThinkingLevel.AUTO) {
            AiModelDialectSupport.lowestNonAutoLevel(supported, allowNone = true)
        } else {
            AiModelDialectSupport.clampThinkingLevel(modelOptions.thinkingLevel, supported)
        }
        val host = AiModelDialectSupport.extractHost(providerOptions.baseUrl)
        if (host == "openrouter.ai" || host.endsWith(".openrouter.ai")) {
            val effort = when (effectiveLevel) {
                AiThinkingLevel.NONE -> "none"
                AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> "low"
                else -> "high"
            }
            return AiOpenAiThinkingRequestParams(reasoningEffort = effort)
        }
        return when (effectiveLevel) {
            AiThinkingLevel.NONE -> AiOpenAiThinkingRequestParams(
                thinking = buildJsonObject { put("type", "disabled") },
            )
            AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> AiOpenAiThinkingRequestParams(
                reasoningEffort = "low",
                thinking = buildJsonObject { put("type", "enabled") },
            )
            AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH -> AiOpenAiThinkingRequestParams(
                reasoningEffort = "high",
                thinking = buildJsonObject { put("type", "enabled") },
            )
            AiThinkingLevel.AUTO -> AiOpenAiThinkingRequestParams()
        }
    }

    companion object {
        @JvmField
        val DEFAULT: DeepSeekModelDialect = DeepSeekModelDialect()
    }
}
