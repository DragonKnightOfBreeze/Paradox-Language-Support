package icu.windea.pls.ai.providers.dialects

import icu.windea.pls.ai.providers.AiModelDialect
import icu.windea.pls.ai.providers.AiModelThinkingCapability
import icu.windea.pls.ai.providers.AiThinkingLevel

/**
 * Qwen 思考模型方言（`qwen3*` 非 instruct/embedding 变体与 `qwq*`）。
 *
 * DashScope OpenAI 兼容接口支持通过 `enable_thinking`（及可选 `thinking_budget`）控制思考开关，
 * 并与 Ollama 原生 `think` 参数共同配合各端点的思考调节。
 *
 * 参考文档：[Alibaba Cloud Model Studio Docs](https://www.alibabacloud.com/help/en/model-studio/)。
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
