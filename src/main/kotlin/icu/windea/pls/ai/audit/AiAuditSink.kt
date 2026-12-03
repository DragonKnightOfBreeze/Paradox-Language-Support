package icu.windea.pls.ai.audit

/**
 * AI 审计事件输出接收器契约。
 *
 * 所有实现均需保持异常隔离：写入审计信息失败时仅允许记录警告日志，不得中断 AI 主链路执行。
 */
interface AiAuditSink {
    fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord)

    fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord)

    fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord)
}
