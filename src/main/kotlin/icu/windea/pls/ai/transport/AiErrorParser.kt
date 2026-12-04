package icu.windea.pls.ai.transport

import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiHttpException
import icu.windea.pls.core.data.JsonService
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 基于 [JsonService] 的 HTTP 与流内错误响应解析器。
 *
 * 从厂商 JSON 错误体中递归抽取 `error`、`detail`、`message`、`description` 文本，并映射为结构化 [AiError]。
 */
object AiErrorParser {
    private val detailKeys = listOf("error", "detail", "message", "description")

    private val quotaMarkers = listOf(
        "insufficient_quota",
        "quota",
        "exceeded your current quota",
        "insufficient balance",
        "balance",
        "credit",
        "billing",
    )

    private val contextOverflowMarkers = listOf(
        "context_length_exceeded",
        "maximum context length",
        "context window",
        "token limit",
        "too many tokens",
        "prompt is too long",
        "input is too long",
    )

    private val contentPolicyMarkers = listOf(
        "content_policy",
        "content_filter",
        "safety",
        "moderation",
        "blocked",
    )

    private val authMarkers = listOf(
        "api key",
        "api_key",
        "api_key_invalid",
        "unauthorized",
        "authentication",
        "invalid x-api-key",
        "invalid_api_key",
    )

    private val bearerTokenRegex = Regex("""(?i)(Bearer\s+)([^\s,;]+)""")
    private val headerKeyRegex = Regex("""(?i)((?:x-api-key|x-goog-api-key|api-key)\s*[:=]\s*)([^\s,;]+)""")
    private val queryKeyRegex = Regex("""(?i)([?&]key=)([^&\s]+)""")
    private val sensitiveHeaderNames = setOf(
        "authorization",
        "x-api-key",
        "x-goog-api-key",
        "api-key",
        "cookie",
        "set-cookie",
        "x-auth-token",
    )

    /** 根据 HTTP 状态码、原始响应体与可选 `Retry-After` 构造 [AiHttpException]，并对敏感凭据进行脱敏。 */
    fun toHttpException(
        statusCode: Int,
        rawBody: String?,
        retryAfterMs: Long? = null,
        secrets: Iterable<String?> = emptyList(),
    ): AiHttpException {
        val sanitizedRawBody = rawBody?.let { redactSecrets(it, secrets) }
        val trimmed = sanitizedRawBody?.trim()?.takeIf { it.isNotEmpty() }
        val element = trimmed?.let { runCatching { JsonService.read<JsonElement>(it) }.getOrNull() }
        val extracted = element?.let { extractMessage(it) }?.takeIf { it.isNotBlank() } ?: trimmed ?: "HTTP $statusCode"
        val sanitizedMessage = redactSecrets(extracted, secrets)
        val errorCode = element?.let { extractCode(it) }
        val error = classify(statusCode = statusCode, message = sanitizedMessage, code = errorCode, retryAfterMs = retryAfterMs)
        return AiHttpException(statusCode = statusCode, rawBody = sanitizedRawBody, error = error, retryAfterMs = retryAfterMs)
    }

    fun redactSecrets(text: String, secrets: Iterable<String?> = emptyList()): String {
        if (text.isEmpty()) return text
        var result = text
        for (rawSecret in secrets) {
            val secret = rawSecret?.trim() ?: continue
            if (secret.length >= 4) {
                result = result.replace(secret, "***")
            }
        }
        result = bearerTokenRegex.replace(result) { "${it.groupValues[1]}***" }
        result = headerKeyRegex.replace(result) { "${it.groupValues[1]}***" }
        result = queryKeyRegex.replace(result) { "${it.groupValues[1]}***" }
        return result
    }

    fun sanitizeHeadersForLog(headers: Map<String, String>): Map<String, String> {
        if (headers.isEmpty()) return emptyMap()
        return headers.mapValues { (name, value) ->
            if (name.trim().lowercase() in sensitiveHeaderNames) "***" else value
        }
    }

    /** 将流内 JSON 错误负载映射为 [AiError]。 */
    fun parseStreamError(element: JsonElement, fallbackMessage: String = "Stream error"): AiError {
        val extracted = extractMessage(element)?.takeIf { it.isNotBlank() } ?: fallbackMessage
        val code = extractCode(element)
        return classify(statusCode = null, message = extracted, code = code, retryAfterMs = null)
    }

    /** 按优先级从任意 [JsonElement] 中递归提取最具可读性的错误描述。 */
    @Suppress("unused")
    fun extractDetail(element: JsonElement): String {
        return extractMessage(element) ?: element.toString()
    }

    private fun extractMessage(element: JsonElement): String? {
        return when (element) {
            is JsonObject -> {
                for (key in detailKeys) {
                    val child = element[key] ?: continue
                    val resolved = extractMessage(child)
                    if (!resolved.isNullOrBlank()) return resolved
                }
                element.toString()
            }
            is JsonArray -> element.firstOrNull()?.let { extractMessage(it) }
            is JsonPrimitive -> element.contentOrNull
        }
    }

    private fun extractCode(element: JsonElement): String? {
        if (element !is JsonObject) return null
        val direct = (element["code"] as? JsonPrimitive)?.contentOrNull
            ?: (element["type"] as? JsonPrimitive)?.contentOrNull
            ?: (element["status"] as? JsonPrimitive)?.contentOrNull
        if (!direct.isNullOrBlank()) return direct
        val nestedError = element["error"]
        return if (nestedError != null) extractCode(nestedError) else null
    }

    private fun classify(
        statusCode: Int?,
        message: String,
        code: String?,
        retryAfterMs: Long?,
    ): AiError {
        val normalized = "${code.orEmpty()} $message".lowercase()
        return when (statusCode) {
            401, 403 -> AiError.Authentication(message = message, statusCode = statusCode)
            402 -> AiError.QuotaExceeded(message = message, statusCode = statusCode)
            429 -> {
                if (quotaMarkers.any { it in normalized }) {
                    AiError.QuotaExceeded(message = message, statusCode = statusCode)
                } else {
                    AiError.RateLimit(message = message, retryAfterMs = retryAfterMs, statusCode = statusCode)
                }
            }
            408 -> AiError.ServerError(message = message, statusCode = statusCode)
            in 500..599 -> AiError.ServerError(message = message, statusCode = statusCode!!)
            400, 404, 413, 422 -> classifyClientError(statusCode, message, normalized)
            null -> classifyByKeywords(message, normalized)
            else -> AiError.Unknown(message = message, statusCode = statusCode)
        }
    }

    private fun classifyClientError(statusCode: Int?, message: String, normalized: String): AiError {
        return when {
            authMarkers.any { it in normalized } -> AiError.Authentication(message = message, statusCode = statusCode)
            quotaMarkers.any { it in normalized } -> AiError.QuotaExceeded(message = message, statusCode = statusCode)
            contentPolicyMarkers.any { it in normalized } -> AiError.ContentPolicy(message = message, statusCode = statusCode)
            contextOverflowMarkers.any { it in normalized } || statusCode == 413 -> {
                AiError.InvalidRequest(message = message, statusCode = statusCode, isContextOverflow = true)
            }
            else -> AiError.InvalidRequest(message = message, statusCode = statusCode)
        }
    }

    private fun classifyByKeywords(message: String, normalized: String): AiError {
        return when {
            "auth" in normalized || authMarkers.any { it in normalized } -> {
                AiError.Authentication(message = message)
            }
            "rate_limit" in normalized || "rate limit" in normalized || "overloaded" in normalized -> {
                AiError.RateLimit(message = message, statusCode = null)
            }
            quotaMarkers.any { it in normalized } -> AiError.QuotaExceeded(message = message)
            contentPolicyMarkers.any { it in normalized } -> AiError.ContentPolicy(message = message)
            contextOverflowMarkers.any { it in normalized } -> AiError.InvalidRequest(message = message, isContextOverflow = true)
            else -> AiError.Unknown(message = message)
        }
    }
}
