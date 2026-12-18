package icu.windea.pls.ai.transport

/**
 * 单次 HTTP 请求尝试的脱敏诊断记录。
 */
data class AiHttpAttemptTelemetry(
    val attempt: Int,
    val statusCode: Int? = null,
    val retryDelayMs: Long? = null,
    val durationMs: Long = 0L,
    val error: String? = null,
)

/**
 * 单次 [AiHttpTransport] 传输调用（含退避重试）的汇总遥测快照（已完成脱敏）。
 */
data class AiHttpCallTelemetry(
    val method: String,
    val redactedUrl: String,
    val sanitizedHeaders: Map<String, String> = emptyMap(),
    val connectTimeoutMs: Long = 0L,
    val requestTimeoutMs: Long = 0L,
    val httpStatusCode: Int? = null,
    val retryCount: Int = 0,
    val ttftMs: Long? = null,
    val durationMs: Long = 0L,
    val attemptLogs: List<AiHttpAttemptTelemetry> = emptyList(),
)
