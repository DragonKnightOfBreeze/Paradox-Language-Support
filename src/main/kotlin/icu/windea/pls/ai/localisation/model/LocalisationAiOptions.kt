package icu.windea.pls.ai.localisation.model

import icu.windea.pls.ai.audit.AiAuditOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions

/**
 * `LocalisationAiManager` 的不可变运行期配置选项。
 *
 * @property chunkMaxEntries 单个分块允许的最大本地化条目数。
 * @property chunkMaxChars 单个分块允许的最大估算字符数。
 * @property chunkMaxEstimatedTokens 单个分块允许的最大估算 Token 数。
 * @property contextOptions 上下文收集与预算选项。
 * @property validateRichTextDelimiters 是否在结果收集阶段执行轻量富文本定界符校验与告警。
 * @property failOnKeyMismatch 当模型返回键名与输入条目顺序不一致时，是否抛出异常中止当前批次。
 * @property auditOptions AI 会话与逐分块审计落盘选项。
 */
data class LocalisationAiOptions(
    val chunkMaxEntries: Int = DEFAULT_CHUNK_MAX_ENTRIES,
    val chunkMaxChars: Int = DEFAULT_CHUNK_MAX_CHARS,
    val chunkMaxEstimatedTokens: Int = DEFAULT_CHUNK_MAX_ESTIMATED_TOKENS,
    val contextOptions: LocalisationAiContextOptions = LocalisationAiContextOptions.DEFAULT,
    val validateRichTextDelimiters: Boolean = true,
    val failOnKeyMismatch: Boolean = true,
    val auditOptions: AiAuditOptions = AiAuditOptions.DEFAULT,
) {
    companion object {
        const val DEFAULT_CHUNK_MAX_ENTRIES: Int = 100
        const val DEFAULT_CHUNK_MAX_CHARS: Int = 24_000
        const val DEFAULT_CHUNK_MAX_ESTIMATED_TOKENS: Int = 6_000

        @JvmField
        val DEFAULT: LocalisationAiOptions = LocalisationAiOptions()
    }
}
