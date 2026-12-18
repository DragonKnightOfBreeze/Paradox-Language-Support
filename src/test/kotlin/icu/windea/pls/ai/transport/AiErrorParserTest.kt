package icu.windea.pls.ai.transport

import icu.windea.pls.ai.model.AiError
import icu.windea.pls.core.data.JsonService
import kotlinx.serialization.json.JsonElement
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see AiErrorParser
 */
@RunWith(JUnit4::class)
class AiErrorParserTest {
    @Test
    fun toHttpException_handlesPlainTextBlankAndArrayBodies() {
        val plain = AiErrorParser.toHttpException(502, "Bad Gateway")
        Assert.assertTrue(plain.error is AiError.ServerError)
        Assert.assertEquals("Bad Gateway", plain.error.message)

        val blank = AiErrorParser.toHttpException(500, "   ")
        Assert.assertTrue(blank.error is AiError.ServerError)
        Assert.assertEquals("HTTP 500", blank.error.message)

        val arrayBody = AiErrorParser.toHttpException(400, """[{"error":{"message":"Invalid model","code":"bad_model"}}]""")
        Assert.assertTrue(arrayBody.error is AiError.InvalidRequest)
        Assert.assertEquals("Invalid model", arrayBody.error.message)
    }

    @Test
    fun toHttpException_classifies429QuotaVsRateLimitAndTimeoutAndContextOverflow() {
        val quota429 = AiErrorParser.toHttpException(429, """{"error":{"message":"You exceeded your current quota","code":"insufficient_quota"}}""")
        Assert.assertTrue(quota429.error is AiError.QuotaExceeded)

        val rateLimit429 = AiErrorParser.toHttpException(429, """{"error":{"message":"Too many requests"}}""", retryAfterMs = 2_000L)
        val rl = rateLimit429.error as AiError.RateLimit
        Assert.assertEquals(2_000L, rl.retryAfterMs)

        val timeout408 = AiErrorParser.toHttpException(408, "Request Timeout")
        Assert.assertTrue(timeout408.error is AiError.ServerError)

        val payloadTooLarge413 = AiErrorParser.toHttpException(413, """{"detail":"Entity too big"}""")
        val invalid413 = payloadTooLarge413.error as AiError.InvalidRequest
        Assert.assertTrue(invalid413.isContextOverflow)

        val teapot418 = AiErrorParser.toHttpException(418, "I am a teapot")
        Assert.assertTrue(teapot418.error is AiError.Unknown)
    }

    @Test
    fun parseStreamError_mapsKeywordsAndNestedCodes() {
        fun parse(json: String): AiError = AiErrorParser.parseStreamError(JsonService.read<JsonElement>(json))

        Assert.assertTrue(parse("""{"error":{"type":"overloaded_error","message":"Server busy"}}""") is AiError.RateLimit)
        Assert.assertTrue(parse("""{"error":{"code":"content_policy_violation","message":"Blocked"}}""") is AiError.ContentPolicy)
        val overflow = parse("""{"error":{"code":"context_length_exceeded","message":"Prompt is too long"}}""") as AiError.InvalidRequest
        Assert.assertTrue(overflow.isContextOverflow)
        Assert.assertTrue(parse("""{"error":{"message":"Insufficient balance for request"}}""") is AiError.QuotaExceeded)
        Assert.assertTrue(parse("""{"message":"Unexpected failure"}""") is AiError.Unknown)
    }

    @Test
    fun redactSecrets_skipsShortSecretsAndMasksTokensAndQueryKeys() {
        val input = "Bearer sk-secret-1234 with x-api-key: key9999 and https://h/v1?foo=1&key=AIzaSecret&abc=short"
        val redacted = AiErrorParser.redactSecrets(input, listOf("abc", "my-long-secret"))
        Assert.assertTrue("short secret must not be redacted", "abc=short" in redacted)
        Assert.assertFalse("sk-secret-1234" in redacted)
        Assert.assertFalse("key9999" in redacted)
        Assert.assertFalse("AIzaSecret" in redacted)
        Assert.assertTrue("Bearer ***" in redacted)
        Assert.assertTrue("key=***" in redacted)
    }

    @Test
    fun sanitizeHeadersForLog_masksAllSensitiveHeaderVariants() {
        val sanitized = AiErrorParser.sanitizeHeadersForLog(
            mapOf(
                "Authorization" to "Bearer secret",
                "x-api-key" to "ak-1",
                "X-Goog-Api-Key" to "gk-1",
                "Cookie" to "session=xyz",
                "Set-Cookie" to "session=xyz",
                "X-Auth-Token" to "tok-1",
                "Content-Type" to "application/json",
            ),
        )
        Assert.assertEquals("***", sanitized["Authorization"])
        Assert.assertEquals("***", sanitized["x-api-key"])
        Assert.assertEquals("***", sanitized["X-Goog-Api-Key"])
        Assert.assertEquals("***", sanitized["Cookie"])
        Assert.assertEquals("***", sanitized["Set-Cookie"])
        Assert.assertEquals("***", sanitized["X-Auth-Token"])
        Assert.assertEquals("application/json", sanitized["Content-Type"])
    }
}
