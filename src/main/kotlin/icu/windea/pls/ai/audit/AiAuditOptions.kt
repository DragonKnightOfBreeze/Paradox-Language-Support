package icu.windea.pls.ai.audit

import icu.windea.pls.base.io.ChronicleDataPathService
import java.nio.file.Path

/**
 * AI 审计落盘与输出选项。
 *
 * @property enabled 是否启用审计输出。
 * @property outputDirectory 审计根目录。默认使用 `~/.windea/chronicle/ai-audit`。
 * @property sessionDirectoryNameFormatter 会话子目录命名策略。默认使用 `{taskName}@{uuid}`。
 */
data class AiAuditOptions(
    val enabled: Boolean = false,
    val outputDirectory: Path = ChronicleDataPathService.getInstance().aiAuditPath,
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
