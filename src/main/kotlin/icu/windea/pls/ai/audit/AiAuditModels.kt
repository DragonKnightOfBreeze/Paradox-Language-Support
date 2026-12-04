package icu.windea.pls.ai.audit

import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.transport.AiHttpAttemptTelemetry
import kotlinx.serialization.Serializable

/**
 * AI 审计会话终态。
 */
@Serializable
enum class AiAuditSessionStatus {
    RUNNING,
    SUCCEEDED,
    PARTIAL_SUCCESS,
    FAILED,
}

/**
 * 审计文件内的 Token 用量可序列化快照。
 */
@Serializable
data class AiAuditUsageSnapshot(
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val cachedInputTokens: Int = 0,
    val reasoningTokens: Int = 0,
    val totalTokens: Int = 0,
) {
    companion object {
        fun from(usage: AiUsage): AiAuditUsageSnapshot {
            return AiAuditUsageSnapshot(
                inputTokens = usage.inputTokens,
                outputTokens = usage.outputTokens,
                cachedInputTokens = usage.cachedInputTokens,
                reasoningTokens = usage.reasoningTokens,
                totalTokens = usage.totalTokens,
            )
        }
    }
}

/**
 * 单个上下文贡献者统计记录。
 */
@Serializable
data class AiAuditContributorRecord(
    val id: String,
    val className: String,
    val itemCount: Int,
    val charCount: Int,
    val acceptedCount: Int,
)

/**
 * 分块目录内 `chunks/<001>/metadata.json` 的持久化结构。
 */
@Serializable
data class AiAuditChunkMetadata(
    val chunkIndex: Int,
    val entryCount: Int,
    val processedCount: Int,
    val httpStatusCode: Int? = null,
    val retryCount: Int = 0,
    val ttftMs: Long? = null,
    val durationMs: Long = 0L,
    val finishReason: String? = null,
    val usage: AiAuditUsageSnapshot? = null,
    val warnings: List<String> = emptyList(),
    val error: String? = null,
)

/**
 * 分块目录内 `chunks/<001>/context.json` 的持久化结构。
 */
@Serializable
data class AiAuditChunkContext(
    val enabled: Boolean,
    val itemCount: Int,
    val totalChars: Int,
    val estimatedTokens: Int,
    val truncated: Boolean,
    val contributors: List<AiAuditContributorRecord> = emptyList(),
)

/**
 * 会话级分块摘要记录（写入 `session.json`）。
 */
@Serializable
data class AiAuditChunkSummary(
    val chunkIndex: Int,
    val entryCount: Int,
    val processedCount: Int,
    val httpStatusCode: Int? = null,
    val retryCount: Int = 0,
    val ttftMs: Long? = null,
    val durationMs: Long = 0L,
    val finishReason: String? = null,
    val usage: AiAuditUsageSnapshot? = null,
    val warningCount: Int = 0,
)

/**
 * 会话目录根 `session.json` 的完整可序列化审计快照。
 */
@Serializable
data class AiAuditSessionRecord(
    val sessionId: String,
    val taskName: String,
    val status: AiAuditSessionStatus,
    val startedAt: String,
    val finishedAt: String? = null,
    val durationMs: Long = 0L,
    val providerId: String,
    val presetId: String? = null,
    val protocol: String,
    val modelId: String,
    val endpoint: String,
    val contextContributors: List<String> = emptyList(),
    val contextStats: List<AiAuditContributorRecord> = emptyList(),
    val usage: AiAuditUsageSnapshot? = null,
    val chunks: List<AiAuditChunkSummary> = emptyList(),
    val warnings: List<String> = emptyList(),
    val error: String? = null,
)

/**
 * 启动审计会话时传入的静态元数据。
 */
data class AiAuditSessionStartInfo(
    val taskName: String,
    val providerId: String,
    val presetId: String? = null,
    val protocol: String,
    val modelId: String,
    val endpoint: String,
)

/**
 * 单个分块执行完成后上送至审计会话的完整荷载（文本在落盘前会经过统一脱敏）。
 */
data class AiAuditChunkRecord(
    val chunkIndex: Int,
    val entryCount: Int,
    val processedCount: Int,
    val httpStatusCode: Int? = null,
    val retryCount: Int = 0,
    val ttftMs: Long? = null,
    val durationMs: Long = 0L,
    val finishReason: AiFinishReason? = null,
    val usage: AiUsage? = null,
    val sanitizedHeaders: Map<String, String> = emptyMap(),
    val attemptLogs: List<AiHttpAttemptTelemetry> = emptyList(),
    val contextEnabled: Boolean = false,
    val contextItemCount: Int = 0,
    val contextChars: Int = 0,
    val contextEstimatedTokens: Int = 0,
    val contextTruncated: Boolean = false,
    val contributorRecords: List<AiAuditContributorRecord> = emptyList(),
    val systemPrompt: String = "",
    val userPrompt: String = "",
    val inputText: String = "",
    val thinkingText: String = "",
    val outputText: String = "",
    val warnings: List<String> = emptyList(),
    val error: String? = null,
)

/**
 * 会话结束时上送的结果状态。
 */
data class AiAuditSessionOutcome(
    val status: AiAuditSessionStatus,
    val usage: AiUsage? = null,
    val warnings: List<String> = emptyList(),
    val error: String? = null,
)
