package icu.windea.pls.ai.model

/**
 * 协议中立的 Token 用量统计。
 *
 * @property inputTokens 输入 Token 数。
 * @property outputTokens 输出 Token 数。
 * @property totalTokens 总 Token 数。
 * @property cachedInputTokens 命中提示词缓存的输入 Token 数。
 * @property reasoningTokens 推理/思考消耗的 Token 数。
 */
data class AiUsage(
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val totalTokens: Int = inputTokens + outputTokens,
    val cachedInputTokens: Int = 0,
    val reasoningTokens: Int = 0,
)
