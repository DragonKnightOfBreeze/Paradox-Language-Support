package icu.windea.pls.ai.audit

import java.nio.file.Path

/**
 * AI 审计落盘与输出选项。
 *
 * @property enabled 是否启用审计输出。
 * @property outputDirectory 可选自定义审计根目录；为 `null` 时使用 `ChronicleDataPathService.aiAuditPath`。
 * @property sessionDirectoryNameFormatter 会话子目录命名策略（默认 `{taskName}@{uuid}`，仅限代码与测试注入，不暴露至用户设置界面）。
 */
data class AiAuditOptions(
    val enabled: Boolean = false,
    val outputDirectory: Path? = null,
    val sessionDirectoryNameFormatter: (taskName: String, sessionId: String) -> String = ::defaultSessionDirectoryName,
) {
    companion object {
        @JvmField
        val DEFAULT: AiAuditOptions = AiAuditOptions()

        @JvmField
        val DISABLED: AiAuditOptions = AiAuditOptions(enabled = false)

        fun defaultSessionDirectoryName(taskName: String, sessionId: String): String {
            val cleanTask = taskName.trim()
                .replace(Regex("""[^a-zA-Z0-9_-]+"""), "-")
                .trim('-')
                .ifEmpty { "ai-task" }
            val cleanSessionId = sessionId.trim().ifEmpty { "session" }
            return "$cleanTask@$cleanSessionId"
        }
    }
}
