package icu.windea.pls.ai.audit

import java.nio.file.Path

/**
 * 将脱敏后的关键 AI 审计摘要与会话目录路径直接打印至标准输出或指定接收函数的 [AiAuditSink]。
 */
class ConsoleAiAuditSink(
    private val printer: (String) -> Unit = ::println,
    private val sessionDirectoryResolver: ((String) -> Path?)? = null,
) : AiAuditSink {
    override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) {
        val dirHint = sessionDirectoryResolver?.invoke(sessionDirName)?.let { ", dir=$it" }.orEmpty()
        printer(
            "[AI AUDIT START] session=$sessionDirName, task=${record.taskName}, " +
                "provider=${record.providerId}, protocol=${record.protocol}, model=${record.modelId}, " +
                "endpoint=${record.endpoint}$dirHint",
        )
    }

    override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) {
        val usageSummary = record.usage?.let {
            "in=${it.inputTokens}, out=${it.outputTokens}, cached=${it.cachedInputTokens}, total=${it.totalTokens}"
        } ?: "N/A"
        val contribSummary = if (record.contributorRecords.isEmpty()) "none" else record.contributorRecords.joinToString { it.id }
        printer(
            "[AI AUDIT CHUNK] session=$sessionDirName, chunk=${record.chunkIndex}, " +
                "entries=${record.processedCount}/${record.entryCount}, status=${record.httpStatusCode ?: "N/A"}, " +
                "retries=${record.retryCount}, ttft=${record.ttftMs ?: -1}ms, duration=${record.durationMs}ms, " +
                "usage=[$usageSummary], contributors=[$contribSummary]",
        )
    }

    override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) {
        val dirHint = sessionDirectoryResolver?.invoke(sessionDirName)?.let { ", dir=$it" }.orEmpty()
        val usageSummary = record.usage?.let {
            "in=${it.inputTokens}, out=${it.outputTokens}, cached=${it.cachedInputTokens}, reasoning=${it.reasoningTokens}, total=${it.totalTokens}"
        } ?: "N/A"
        printer(
            "[AI AUDIT FINISH] session=$sessionDirName, status=${record.status}, duration=${record.durationMs}ms, " +
                "chunks=${record.chunks.size}, warnings=${record.warnings.size}, usage=[$usageSummary]" +
                (record.error?.let { ", error=$it" } ?: "") + dirHint,
        )
    }

    companion object {
        @JvmField
        val DEFAULT: ConsoleAiAuditSink = ConsoleAiAuditSink()
    }
}
