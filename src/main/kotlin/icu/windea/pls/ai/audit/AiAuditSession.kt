package icu.windea.pls.ai.audit

import icu.windea.pls.ai.settings.AiCredentialManager
import java.time.Instant

/**
 * 单次 AI 任务生命周期内持有的有状态审计会话实例。
 *
 * 负责收敛分块记录、去重活跃上下文贡献者列表、对全部敏感字段执行脱敏，
 * 并将生命周期事件委派给注入的 [AiAuditSink]。
 */
class AiAuditSession(
    val sessionId: String,
    val sessionDirName: String,
    private val startInfo: AiAuditSessionStartInfo,
    private val sink: AiAuditSink,
    private val secretsToRedact: List<String> = emptyList(),
) {
    private val startedInstant: Instant = Instant.now()
    private val startNs: Long = System.nanoTime()
    private val chunkSummaries = mutableListOf<AiAuditChunkSummary>()
    private val contributorIds = linkedSetOf<String>()
    private val aggregatedContributorStats = linkedMapOf<String, AiAuditContributorRecord>()
    private var finished: Boolean = false

    internal fun notifyStarted() {
        val initialRecord = AiAuditSessionRecord(
            sessionId = sessionId,
            taskName = startInfo.taskName,
            status = AiAuditSessionStatus.RUNNING,
            startedAt = startedInstant.toString(),
            providerId = startInfo.providerId,
            presetId = startInfo.presetId,
            protocol = startInfo.protocol,
            modelId = startInfo.modelId,
            endpoint = redact(startInfo.endpoint),
        )
        sink.onSessionStarted(sessionDirName, initialRecord)
    }

    /** 记录单个分块的请求遥测、上下文详情与输入/输出产物（自动脱敏）。 */
    @Synchronized
    fun recordChunk(record: AiAuditChunkRecord) {
        for (stat in record.contributorRecords) {
            contributorIds += stat.id
            val existing = aggregatedContributorStats[stat.id]
            aggregatedContributorStats[stat.id] = if (existing == null) {
                stat
            } else {
                existing.copy(
                    itemCount = existing.itemCount + stat.itemCount,
                    charCount = existing.charCount + stat.charCount,
                    acceptedCount = existing.acceptedCount + stat.acceptedCount,
                )
            }
        }

        val sanitizedAttemptLogs = record.attemptLogs.map { attempt ->
            attempt.copy(error = attempt.error?.let(::redact))
        }
        val sanitizedWarnings = record.warnings.map(::redact)
        val sanitizedRecord = record.copy(
            sanitizedHeaders = AiCredentialManager.sanitizeHeadersForLog(record.sanitizedHeaders),
            attemptLogs = sanitizedAttemptLogs,
            systemPrompt = redact(record.systemPrompt),
            userPrompt = redact(record.userPrompt),
            inputText = redact(record.inputText),
            thinkingText = redact(record.thinkingText),
            outputText = redact(record.outputText),
            warnings = sanitizedWarnings,
            error = record.error?.let(::redact),
        )

        chunkSummaries += AiAuditChunkSummary(
            chunkIndex = sanitizedRecord.chunkIndex,
            entryCount = sanitizedRecord.entryCount,
            processedCount = sanitizedRecord.processedCount,
            httpStatusCode = sanitizedRecord.httpStatusCode,
            retryCount = sanitizedRecord.retryCount,
            ttftMs = sanitizedRecord.ttftMs,
            durationMs = sanitizedRecord.durationMs,
            finishReason = sanitizedRecord.finishReason?.name,
            usage = sanitizedRecord.usage?.let(AiAuditUsageSnapshot::from),
            warningCount = sanitizedRecord.warnings.size,
        )

        sink.onChunkRecorded(sessionDirName, sanitizedRecord)
    }

    /** 结束当前审计会话并写出最终汇总（幂等）。 */
    @Synchronized
    fun finish(outcome: AiAuditSessionOutcome) {
        if (finished) return
        finished = true
        val finishedInstant = Instant.now()
        val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        val record = AiAuditSessionRecord(
            sessionId = sessionId,
            taskName = startInfo.taskName,
            status = outcome.status,
            startedAt = startedInstant.toString(),
            finishedAt = finishedInstant.toString(),
            durationMs = durationMs,
            providerId = startInfo.providerId,
            presetId = startInfo.presetId,
            protocol = startInfo.protocol,
            modelId = startInfo.modelId,
            endpoint = redact(startInfo.endpoint),
            contextContributors = contributorIds.toList(),
            contextStats = aggregatedContributorStats.values.toList(),
            usage = outcome.usage?.let(AiAuditUsageSnapshot::from),
            chunks = chunkSummaries.toList(),
            warnings = outcome.warnings.map(::redact),
            error = outcome.error?.let(::redact),
        )
        sink.onSessionFinished(sessionDirName, record)
    }

    private fun redact(text: String): String {
        return AiCredentialManager.redactSecrets(text, secretsToRedact)
    }
}
