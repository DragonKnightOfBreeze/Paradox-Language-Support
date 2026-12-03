package icu.windea.pls.ai.audit

import icu.windea.pls.base.io.ChronicleDataPathService
import java.nio.file.Path
import java.util.UUID

/**
 * AI 审计管理器入口。
 *
 * 根据 [AiAuditOptions] 按需创建并初始化 [AiAuditSession]；未启用时直接返回 `null` 以保持零开销。
 */
object AiAuditManager {
    /** 解析审计输出的基准目录路径。 */
    fun resolveOutputDirectory(options: AiAuditOptions = AiAuditOptions.DEFAULT): Path {
        return options.outputDirectory ?: ChronicleDataPathService.getInstance().aiAuditPath
    }

    /**
     * 按 [options] 创建并启动一个审计会话；当 `!options.enabled` 时返回 `null`。
     */
    fun startSession(
        startInfo: AiAuditSessionStartInfo,
        options: AiAuditOptions = AiAuditOptions.DEFAULT,
        sink: AiAuditSink? = null,
        secretsToRedact: Iterable<String?> = emptyList(),
        sessionId: String = UUID.randomUUID().toString(),
    ): AiAuditSession? {
        if (!options.enabled) return null
        val effectiveSink = sink ?: FileAiAuditSink { resolveOutputDirectory(options) }
        val sessionDirName = options.sessionDirectoryNameFormatter(startInfo.taskName, sessionId)
        val secrets = secretsToRedact.filterNotNull().filter { it.isNotBlank() }
        val session = AiAuditSession(
            sessionId = sessionId,
            sessionDirName = sessionDirName,
            startInfo = startInfo,
            sink = effectiveSink,
            secretsToRedact = secrets,
        )
        session.notifyStarted()
        return session
    }
}
