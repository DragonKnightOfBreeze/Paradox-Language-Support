package icu.windea.pls.ai.model

/**
 * 协议中立的 AI 错误密封分类。
 *
 * @property message 面向展示或诊断的错误摘要。
 * @property cause 原始底层异常（若有）。
 * @property isRetryable 该错误是否适合在传输层自动退避重试。
 */
sealed class AiError(
    open val message: String,
    open val cause: Throwable? = null,
) {
    abstract val isRetryable: Boolean

    /** 鉴权失败（例如 API Key 缺失、无效或无权限）。 */
    data class Authentication(
        override val message: String,
        val statusCode: Int? = null,
        override val cause: Throwable? = null,
    ) : AiError(message, cause) {
        override val isRetryable: Boolean get() = false
    }

    /** 触发限流（HTTP 429）。 */
    data class RateLimit(
        override val message: String,
        val retryAfterMs: Long? = null,
        val statusCode: Int? = 429,
        override val cause: Throwable? = null,
    ) : AiError(message, cause) {
        override val isRetryable: Boolean get() = true
    }

    /** 额度或余额不足。 */
    data class QuotaExceeded(
        override val message: String,
        val statusCode: Int? = null,
        override val cause: Throwable? = null,
    ) : AiError(message, cause) {
        override val isRetryable: Boolean get() = false
    }

    /** 触发内容安全策略拦截。 */
    data class ContentPolicy(
        override val message: String,
        val statusCode: Int? = null,
        override val cause: Throwable? = null,
    ) : AiError(message, cause) {
        override val isRetryable: Boolean get() = false
    }

    /** 请求参数或上下文长度非法。 */
    data class InvalidRequest(
        override val message: String,
        val statusCode: Int? = null,
        val isContextOverflow: Boolean = false,
        override val cause: Throwable? = null,
    ) : AiError(message, cause) {
        override val isRetryable: Boolean get() = false
    }

    /** 服务端临时故障（5xx 或 408 请求超时）。 */
    data class ServerError(
        override val message: String,
        val statusCode: Int,
        override val cause: Throwable? = null,
    ) : AiError(message, cause) {
        override val isRetryable: Boolean get() = true
    }

    /** 网络连接、TLS 或读取超时故障。 */
    data class Transport(
        override val message: String,
        val isTimeout: Boolean = false,
        override val cause: Throwable? = null,
    ) : AiError(message, cause) {
        override val isRetryable: Boolean get() = true
    }

    /** 未归类的其他错误。 */
    data class Unknown(
        override val message: String,
        val statusCode: Int? = null,
        override val cause: Throwable? = null,
    ) : AiError(message, cause) {
        override val isRetryable: Boolean get() = false
    }
}
