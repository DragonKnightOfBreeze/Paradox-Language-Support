package icu.windea.pls.ai.providers

/**
 * [AiModelSelector] 使用的不可变启发式关键词与中转站家族权重策略选项。
 *
 * @property fastKeywords 识别轻量快速模型的关键字集合。
 * @property aggregatorFamilyRanks 聚合中转渠道的模型家族优先级权重（数值越小越优先）。
 * @property nonChatKeywords 非文本对话或专用模型排除关键字集合。
 * @property reasoningKeywords 默认倾向于深度推理而非快速响应的关键字集合。
 * @property unstableKeywords 实验或预览版本标记关键字集合。
 */
data class AiModelSelectionOptions(
    val fastKeywords: Set<String> = DEFAULT_FAST_KEYWORDS,
    val aggregatorFamilyRanks: Map<String, Int> = DEFAULT_AGGREGATOR_FAMILY_RANKS,
    val nonChatKeywords: Set<String> = DEFAULT_NON_CHAT_KEYWORDS,
    val reasoningKeywords: Set<String> = DEFAULT_REASONING_KEYWORDS,
    val unstableKeywords: Set<String> = DEFAULT_UNSTABLE_KEYWORDS,
) {
    companion object {
        val DEFAULT_FAST_KEYWORDS: Set<String> = setOf("flash", "mini", "nano", "haiku", "lite", "luna")
        val DEFAULT_AGGREGATOR_FAMILY_RANKS: Map<String, Int> = mapOf(
            "deepseek" to 0,
            "gpt" to 1,
            "claude" to 2,
            "gemini" to 3,
        )
        val DEFAULT_NON_CHAT_KEYWORDS: Set<String> = setOf(
            "embedding", "embed", "whisper", "tts", "dall-e", "moderation",
            "rerank", "imagen", "veo", "transcribe", "realtime", "audio",
            "image", "live", "robotics",
        )
        val DEFAULT_REASONING_KEYWORDS: Set<String> = setOf("reasoner", "thinking", "r1", "o1", "o3", "o4")
        val DEFAULT_UNSTABLE_KEYWORDS: Set<String> = setOf("preview", "exp", "experimental", "alpha", "beta")

        @JvmField
        val DEFAULT: AiModelSelectionOptions = AiModelSelectionOptions()
    }
}
