package icu.windea.pls.ai.context

/**
 * 通用 AI 上下文注入开关与预算选项契约。
 *
 * 仅保留跨领域通用的总开关与预算限制字段；特定领域子开关由各领域实现子类型扩展承载。
 */
interface AiContextOptions {
    val enabled: Boolean
    val maxContextChars: Int
    val maxEstimatedTokens: Int

    companion object {
        const val DEFAULT_MAX_CONTEXT_CHARS: Int = 4_000
        const val DEFAULT_MAX_ESTIMATED_TOKENS: Int = 1_200

        val DEFAULT: AiContextOptions = BasicAiContextOptions()

        val DISABLED: AiContextOptions = BasicAiContextOptions(enabled = false)

        operator fun invoke(
            enabled: Boolean = true,
            maxContextChars: Int = DEFAULT_MAX_CONTEXT_CHARS,
            maxEstimatedTokens: Int = DEFAULT_MAX_ESTIMATED_TOKENS,
        ): AiContextOptions {
            return BasicAiContextOptions(
                enabled = enabled,
                maxContextChars = maxContextChars,
                maxEstimatedTokens = maxEstimatedTokens,
            )
        }
    }
}

/**
 * 通用 [AiContextOptions] 的默认不可变实现。
 */
data class BasicAiContextOptions(
    override val enabled: Boolean = true,
    override val maxContextChars: Int = AiContextOptions.DEFAULT_MAX_CONTEXT_CHARS,
    override val maxEstimatedTokens: Int = AiContextOptions.DEFAULT_MAX_ESTIMATED_TOKENS,
) : AiContextOptions
