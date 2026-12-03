package icu.windea.pls.ai.model

import icu.windea.pls.ai.providers.AiProviderPreset

/**
 * 携带结构化 [AiError] 分类信息的 AI 异常基类。
 */
open class AiException(
    val error: AiError,
    cause: Throwable? = error.cause,
) : RuntimeException(error.message, cause) {
    val isRetryable: Boolean get() = error.isRetryable
}

/**
 * 表示非 2xx HTTP 响应的 AI 异常。
 *
 * @property statusCode HTTP 状态码。
 * @property rawBody 原始响应体文本（若有）。
 * @property retryAfterMs 服务端通过 `Retry-After` 建议的重试等待毫秒数（若有）。
 */
class AiHttpException(
    val statusCode: Int,
    val rawBody: String?,
    error: AiError,
    val retryAfterMs: Long? = null,
    cause: Throwable? = error.cause,
) : AiException(error, cause)

/**
 * 本地化 AI 缺失可用 `(Provider, Model)` 配置时抛出的结构化异常。
 */
class MissingAiConfigurationException(
    message: String,
    val providerPreset: AiProviderPreset? = null,
) : IllegalStateException(message)
