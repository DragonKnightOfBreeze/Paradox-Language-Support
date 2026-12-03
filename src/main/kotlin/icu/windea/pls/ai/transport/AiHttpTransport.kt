package icu.windea.pls.ai.transport

import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProcessCanceledException
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiException
import icu.windea.pls.ai.model.AiHttpException
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.core.util.net.ProxyService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.future.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.channels.awaitClose

/**
 * 协议适配器构造完成的待发送 HTTP 请求描述。
 *
 * @property uri 目标请求地址。
 * @property method HTTP 请求方法（如 `GET`、`POST`）。
 * @property headers HTTP 请求头映射。
 * @property body 可选请求体字符串（JSON 文本）。
 */
data class AiPreparedRequest(
    val uri: URI,
    val method: String = "POST",
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
)

/**
 * 基于 JDK [HttpClient]、[ProxyService] 与 Kotlin 协程的 AI HTTP 传输层。
 *
 * - 通过 [HttpClient.sendAsync] 与 [CompletableFuture.await] 实现纯非阻塞请求；
 * - 流式请求基于 [callbackFlow]，在协程取消或通道关闭时立即取消 future 并关闭底层输入流；
 * - 默认对可重试故障（网络异常、超时、408/429、5xx）执行最多 3 次退避重试，严格放行 [CancellationException]。
 */
class AiHttpTransport(
    private val defaultMaxRetries: Int = DEFAULT_MAX_RETRIES,
    private val initialRetryDelayMs: Long = DEFAULT_INITIAL_RETRY_DELAY_MS,
    private val maxRetryDelayMs: Long = DEFAULT_MAX_RETRY_DELAY_MS,
    private val includePlatformProxySettings: Boolean = true,
) {
    private val logger = logger<AiHttpTransport>()
    private val clients = ConcurrentHashMap<ClientKey, HttpClient>()

    /** 执行一次性文本请求（例如拉取 `/models` 或 `/api/tags`），返回响应体字符串。 */
    suspend fun executeText(
        request: AiPreparedRequest,
        connectTimeoutMs: Long = DEFAULT_CONNECT_TIMEOUT_MS,
        requestTimeoutMs: Long = DEFAULT_REQUEST_TIMEOUT_MS,
        maxRetries: Int = defaultMaxRetries,
        onTelemetry: ((AiHttpCallTelemetry) -> Unit)? = null,
    ): String {
        val totalAttempts = 1 + maxRetries.coerceAtLeast(0)
        val secrets = extractSecretValues(request)
        val redactedUrl = AiErrorParser.redactSecrets(request.uri.toString(), secrets)
        val sanitizedHeaders = AiErrorParser.sanitizeHeadersForLog(request.headers)
        val callStartNs = System.nanoTime()
        val attemptLogs = mutableListOf<AiHttpAttemptTelemetry>()
        var lastStatusCode: Int? = null
        var attempt = 0
        while (true) {
            attempt++
            val attemptStartNs = System.nanoTime()
            logger.debug {
                "[AI HTTP] ${request.method} $redactedUrl headers=$sanitizedHeaders " +
                    "connectTimeout=${connectTimeoutMs}ms requestTimeout=${requestTimeoutMs}ms attempt=$attempt/$totalAttempts"
            }
            try {
                val (statusCode, text) = withContext(Dispatchers.IO) {
                    executeTextOnce(request, connectTimeoutMs, requestTimeoutMs)
                }
                val attemptDurationMs = (System.nanoTime() - attemptStartNs) / 1_000_000L
                val totalDurationMs = (System.nanoTime() - callStartNs) / 1_000_000L
                lastStatusCode = statusCode
                attemptLogs += AiHttpAttemptTelemetry(attempt = attempt, statusCode = statusCode, durationMs = attemptDurationMs)
                logger.debug {
                    "[AI HTTP] Completed ${request.method} $redactedUrl status=$statusCode retries=${attempt - 1} duration=${totalDurationMs}ms"
                }
                onTelemetry?.invoke(
                    AiHttpCallTelemetry(
                        method = request.method,
                        redactedUrl = redactedUrl,
                        sanitizedHeaders = sanitizedHeaders,
                        connectTimeoutMs = connectTimeoutMs,
                        requestTimeoutMs = requestTimeoutMs,
                        httpStatusCode = statusCode,
                        retryCount = attempt - 1,
                        ttftMs = totalDurationMs,
                        durationMs = totalDurationMs,
                        attemptLogs = attemptLogs.toList(),
                    ),
                )
                return text
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val wrapped = wrapTransportError(e)
                val attemptDurationMs = (System.nanoTime() - attemptStartNs) / 1_000_000L
                val statusCode = (wrapped as? AiHttpException)?.statusCode
                if (statusCode != null) lastStatusCode = statusCode
                val willRetry = attempt < totalAttempts && isRetryable(wrapped)
                val backoffMs = if (willRetry) computeBackoffMs(attempt, wrapped) else null
                attemptLogs += AiHttpAttemptTelemetry(
                    attempt = attempt,
                    statusCode = statusCode,
                    retryDelayMs = backoffMs,
                    durationMs = attemptDurationMs,
                    error = wrapped.message?.let { AiErrorParser.redactSecrets(it, secrets) },
                )
                if (!willRetry) {
                    val totalDurationMs = (System.nanoTime() - callStartNs) / 1_000_000L
                    logger.debug {
                        "[AI HTTP] Failed ${request.method} $redactedUrl status=${lastStatusCode ?: -1} retries=${attempt - 1} duration=${totalDurationMs}ms error=${wrapped.message}"
                    }
                    onTelemetry?.invoke(
                        AiHttpCallTelemetry(
                            method = request.method,
                            redactedUrl = redactedUrl,
                            sanitizedHeaders = sanitizedHeaders,
                            connectTimeoutMs = connectTimeoutMs,
                            requestTimeoutMs = requestTimeoutMs,
                            httpStatusCode = lastStatusCode,
                            retryCount = attempt - 1,
                            durationMs = totalDurationMs,
                            attemptLogs = attemptLogs.toList(),
                        ),
                    )
                    throw wrapped
                }
                logger.debug {
                    "[AI HTTP] Retrying ${request.method} $redactedUrl attempt=$attempt/$totalAttempts status=${statusCode ?: -1} backoff=${backoffMs}ms error=${wrapped.message}"
                }
                delay(backoffMs!!)
            }
        }
    }

    /** 执行流式请求，按 [framing] 分帧并经由 [decoderFactory] 解码为统一 [AiStreamChunk] 流。 */
    fun stream(
        request: AiPreparedRequest,
        framing: AiStreamFraming,
        decoderFactory: () -> AiStreamDecoder,
        connectTimeoutMs: Long = DEFAULT_CONNECT_TIMEOUT_MS,
        requestTimeoutMs: Long = DEFAULT_REQUEST_TIMEOUT_MS,
        maxRetries: Int = defaultMaxRetries,
        onTelemetry: ((AiHttpCallTelemetry) -> Unit)? = null,
    ): Flow<AiStreamChunk> = flow {
        val totalAttempts = 1 + maxRetries.coerceAtLeast(0)
        val secrets = extractSecretValues(request)
        val redactedUrl = AiErrorParser.redactSecrets(request.uri.toString(), secrets)
        val sanitizedHeaders = AiErrorParser.sanitizeHeadersForLog(request.headers)
        val callStartNs = System.nanoTime()
        val attemptLogs = mutableListOf<AiHttpAttemptTelemetry>()
        var attempt = 0
        while (true) {
            attempt++
            val attemptStartNs = System.nanoTime()
            var emitted = false
            var statusCodeHolder: Int? = null
            var ttftMs: Long? = null
            logger.debug {
                "[AI HTTP] STREAM ${request.method} $redactedUrl headers=$sanitizedHeaders " +
                    "connectTimeout=${connectTimeoutMs}ms requestTimeout=${requestTimeoutMs}ms attempt=$attempt/$totalAttempts"
            }
            try {
                streamOnce(
                    request = request,
                    framing = framing,
                    decoder = decoderFactory(),
                    connectTimeoutMs = connectTimeoutMs,
                    requestTimeoutMs = requestTimeoutMs,
                    onResponseStatus = { status -> statusCodeHolder = status },
                ).collect { chunk ->
                    if (!emitted) {
                        emitted = true
                        ttftMs = (System.nanoTime() - callStartNs) / 1_000_000L
                    }
                    emit(chunk)
                }
                val attemptDurationMs = (System.nanoTime() - attemptStartNs) / 1_000_000L
                val totalDurationMs = (System.nanoTime() - callStartNs) / 1_000_000L
                attemptLogs += AiHttpAttemptTelemetry(attempt = attempt, statusCode = statusCodeHolder, durationMs = attemptDurationMs)
                logger.debug {
                    "[AI HTTP] Stream completed ${request.method} $redactedUrl status=${statusCodeHolder ?: -1} " +
                        "ttft=${ttftMs ?: -1}ms duration=${totalDurationMs}ms retries=${attempt - 1}"
                }
                onTelemetry?.invoke(
                    AiHttpCallTelemetry(
                        method = request.method,
                        redactedUrl = redactedUrl,
                        sanitizedHeaders = sanitizedHeaders,
                        connectTimeoutMs = connectTimeoutMs,
                        requestTimeoutMs = requestTimeoutMs,
                        httpStatusCode = statusCodeHolder,
                        retryCount = attempt - 1,
                        ttftMs = ttftMs,
                        durationMs = totalDurationMs,
                        attemptLogs = attemptLogs.toList(),
                    ),
                )
                return@flow
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val wrapped = wrapTransportError(e)
                val attemptDurationMs = (System.nanoTime() - attemptStartNs) / 1_000_000L
                val statusCode = (wrapped as? AiHttpException)?.statusCode ?: statusCodeHolder
                val willRetry = !emitted && attempt < totalAttempts && isRetryable(wrapped)
                val backoffMs = if (willRetry) computeBackoffMs(attempt, wrapped) else null
                attemptLogs += AiHttpAttemptTelemetry(
                    attempt = attempt,
                    statusCode = statusCode,
                    retryDelayMs = backoffMs,
                    durationMs = attemptDurationMs,
                    error = wrapped.message?.let { AiErrorParser.redactSecrets(it, secrets) },
                )
                if (!willRetry) {
                    val totalDurationMs = (System.nanoTime() - callStartNs) / 1_000_000L
                    logger.debug {
                        "[AI HTTP] Stream failed ${request.method} $redactedUrl status=${statusCode ?: -1} " +
                            "ttft=${ttftMs ?: -1}ms retries=${attempt - 1} duration=${totalDurationMs}ms error=${wrapped.message}"
                    }
                    onTelemetry?.invoke(
                        AiHttpCallTelemetry(
                            method = request.method,
                            redactedUrl = redactedUrl,
                            sanitizedHeaders = sanitizedHeaders,
                            connectTimeoutMs = connectTimeoutMs,
                            requestTimeoutMs = requestTimeoutMs,
                            httpStatusCode = statusCode,
                            retryCount = attempt - 1,
                            ttftMs = ttftMs,
                            durationMs = totalDurationMs,
                            attemptLogs = attemptLogs.toList(),
                        ),
                    )
                    throw wrapped
                }
                logger.debug {
                    "[AI HTTP] Retrying stream ${request.method} $redactedUrl attempt=$attempt/$totalAttempts " +
                        "status=${statusCode ?: -1} backoff=${backoffMs}ms error=${wrapped.message}"
                }
                delay(backoffMs!!)
            }
        }
    }

    private suspend fun executeTextOnce(
        request: AiPreparedRequest,
        connectTimeoutMs: Long,
        requestTimeoutMs: Long,
    ): Pair<Int, String> {
        val client = resolveClient(request.uri, connectTimeoutMs)
        val httpRequest = buildHttpRequest(request, requestTimeoutMs)
        val future = client.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofInputStream())
        val bodyRef = AtomicReference<InputStream?>()
        try {
            val response = future.await()
            val body = response.body()
            bodyRef.set(body)
            val statusCode = response.statusCode()
            val text = body.bufferedReader(Charsets.UTF_8).use { it.readText() }
            bodyRef.set(null)
            if (statusCode !in 200..299) {
                val retryAfterMs = parseRetryAfterMs(response.headers().firstValue("Retry-After").orElse(null))
                throw AiErrorParser.toHttpException(statusCode, text, retryAfterMs, extractSecretValues(request))
            }
            return statusCode to text
        } catch (e: ProcessCanceledException) {
            future.cancel(true)
            bodyRef.getAndSet(null)?.closeQuietly()
            throw e
        } catch (e: CancellationException) {
            future.cancel(true)
            bodyRef.getAndSet(null)?.closeQuietly()
            throw e
        } finally {
            bodyRef.getAndSet(null)?.closeQuietly()
        }
    }

    private fun streamOnce(
        request: AiPreparedRequest,
        framing: AiStreamFraming,
        decoder: AiStreamDecoder,
        connectTimeoutMs: Long,
        requestTimeoutMs: Long,
        onResponseStatus: (Int) -> Unit,
    ): Flow<AiStreamChunk> = callbackFlow {
        val futureRef = AtomicReference<CompletableFuture<HttpResponse<InputStream>>?>()
        val bodyRef = AtomicReference<InputStream?>()
        val readerJob = launch(Dispatchers.IO) {
            try {
                val client = resolveClient(request.uri, connectTimeoutMs)
                val httpRequest = buildHttpRequest(request, requestTimeoutMs)
                val future = client.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofInputStream())
                futureRef.set(future)
                val response = future.await()
                val body = response.body()
                if (!isActive) {
                    body.closeQuietly()
                    throw CancellationException("Stream cancelled")
                }
                bodyRef.set(body)
                val statusCode = response.statusCode()
                onResponseStatus(statusCode)
                if (statusCode !in 200..299) {
                    val rawBody = readLimitedText(body)
                    bodyRef.getAndSet(null)?.closeQuietly()
                    val retryAfterMs = parseRetryAfterMs(response.headers().firstValue("Retry-After").orElse(null))
                    throw AiErrorParser.toHttpException(statusCode, rawBody, retryAfterMs, extractSecretValues(request))
                }

                body.bufferedReader(Charsets.UTF_8).use { reader ->
                    when (framing) {
                        AiStreamFraming.SSE -> readSseStream(reader, decoder) { send(it) }
                        AiStreamFraming.NDJSON -> readNdjsonStream(reader, decoder) { send(it) }
                    }
                }
                close()
            } catch (e: ProcessCanceledException) {
                close(e)
                throw e
            } catch (e: CancellationException) {
                close(e)
                throw e
            } catch (e: Throwable) {
                close(wrapTransportError(e))
            } finally {
                futureRef.getAndSet(null)?.cancel(true)
                bodyRef.getAndSet(null)?.closeQuietly()
            }
        }

        awaitClose {
            futureRef.getAndSet(null)?.cancel(true)
            bodyRef.getAndSet(null)?.closeQuietly()
            readerJob.cancel()
        }
    }

    private suspend fun kotlinx.coroutines.CoroutineScope.readSseStream(
        reader: java.io.BufferedReader,
        decoder: AiStreamDecoder,
        emitChunk: suspend (AiStreamChunk) -> Unit,
    ) {
        val parser = SseParser()
        while (isActive) {
            val line = reader.readLine() ?: break
            val event = parser.feedLine(line) ?: continue
            for (chunk in decoder.decode(event)) {
                emitChunk(chunk)
            }
        }
        if (!isActive) return
        parser.flush()?.let { event ->
            for (chunk in decoder.decode(event)) {
                emitChunk(chunk)
            }
        }
        for (chunk in decoder.onClosed()) {
            emitChunk(chunk)
        }
    }

    private suspend fun kotlinx.coroutines.CoroutineScope.readNdjsonStream(
        reader: java.io.BufferedReader,
        decoder: AiStreamDecoder,
        emitChunk: suspend (AiStreamChunk) -> Unit,
    ) {
        while (isActive) {
            val line = reader.readLine() ?: break
            if (line.isBlank()) continue
            for (chunk in decoder.decode(line)) {
                emitChunk(chunk)
            }
        }
        if (!isActive) return
        for (chunk in decoder.onClosed()) {
            emitChunk(chunk)
        }
    }

    private fun resolveClient(uri: URI, connectTimeoutMs: Long): HttpClient {
        val proxy = ProxyService.resolve(uri, includePlatformSettings = includePlatformProxySettings)
        val key = ClientKey(proxy = proxy, connectTimeoutMs = connectTimeoutMs.coerceAtLeast(1L))
        return clients.computeIfAbsent(key) { k ->
            val builder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(k.connectTimeoutMs))
                .followRedirects(HttpClient.Redirect.NORMAL)
            if (k.proxy != null) {
                builder.proxy(FixedProxySelector(k.proxy))
            }
            builder.build()
        }
    }

    private fun buildHttpRequest(request: AiPreparedRequest, requestTimeoutMs: Long): HttpRequest {
        val builder = HttpRequest.newBuilder(request.uri)
            .timeout(Duration.ofMillis(requestTimeoutMs.coerceAtLeast(1L)))
        for ((name, value) in request.headers) {
            builder.header(name, value)
        }
        val bodyPublisher = if (request.body != null) {
            HttpRequest.BodyPublishers.ofString(request.body, Charsets.UTF_8)
        } else {
            HttpRequest.BodyPublishers.noBody()
        }
        builder.method(request.method, bodyPublisher)
        return builder.build()
    }

    private fun readLimitedText(input: InputStream, maxBytes: Int = MAX_ERROR_BODY_BYTES): String {
        val buffer = ByteArray(4096)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val read = input.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toString(Charsets.UTF_8)
    }

    private fun parseRetryAfterMs(headerValue: String?): Long? {
        val seconds = headerValue?.trim()?.toLongOrNull() ?: return null
        return (seconds.coerceAtLeast(0L)) * 1000L
    }

    private fun wrapTransportError(e: Throwable): Throwable {
        if (e is AiException || e is CancellationException || e is ProcessCanceledException) return e
        val isTimeout = e is HttpTimeoutException || e is SocketTimeoutException
        if (e is IOException || isTimeout) {
            val rawMessage = e.message?.takeIf { it.isNotBlank() } ?: if (isTimeout) "Request timed out" else "Network I/O error"
            val message = AiErrorParser.redactSecrets(rawMessage)
            return AiException(AiError.Transport(message = message, isTimeout = isTimeout, cause = e), e)
        }
        return e
    }

    private fun extractSecretValues(request: AiPreparedRequest): List<String> {
        if (request.headers.isEmpty()) return emptyList()
        return buildList {
            for ((name, value) in request.headers) {
                val normalizedName = name.trim().lowercase()
                if (normalizedName !in SENSITIVE_HEADER_NAMES) continue
                val trimmed = value.trim()
                if (trimmed.isEmpty()) continue
                add(trimmed)
                if (trimmed.startsWith("Bearer ", ignoreCase = true)) {
                    trimmed.substring(7).trim().takeIf { it.isNotEmpty() }?.let(::add)
                }
            }
        }
    }

    private fun isRetryable(e: Throwable): Boolean {
        return when (e) {
            is AiException -> e.isRetryable
            is IOException -> true
            else -> false
        }
    }

    private fun computeBackoffMs(attempt: Int, e: Throwable): Long {
        val exponential = (initialRetryDelayMs * (1L shl (attempt - 1).coerceAtMost(10)))
            .coerceAtMost(maxRetryDelayMs)
        val retryAfter = (e as? AiHttpException)?.retryAfterMs
            ?.coerceAtMost(maxRetryDelayMs)
            ?: 0L
        return maxOf(exponential, retryAfter).coerceAtLeast(0L)
    }

    private fun InputStream.closeQuietly() {
        try {
            close()
        } catch (_: IOException) {
            // 忽略关闭流时可能产生的次生异常
        }
    }

    private data class ClientKey(
        val proxy: Proxy?,
        val connectTimeoutMs: Long,
    )

    private class FixedProxySelector(private val proxy: Proxy) : ProxySelector() {
        override fun select(uri: URI): List<Proxy> = listOf(proxy)

        override fun connectFailed(uri: URI, sa: SocketAddress, ioe: IOException) {
            // 无需额外回调
        }
    }

    companion object {
        const val DEFAULT_MAX_RETRIES: Int = 3
        const val DEFAULT_CONNECT_TIMEOUT_MS: Long = 15_000L
        const val DEFAULT_REQUEST_TIMEOUT_MS: Long = 120_000L
        const val DEFAULT_INITIAL_RETRY_DELAY_MS: Long = 500L
        const val DEFAULT_MAX_RETRY_DELAY_MS: Long = 10_000L
        private const val MAX_ERROR_BODY_BYTES: Int = 64 * 1024
        private val SENSITIVE_HEADER_NAMES = setOf("authorization", "x-api-key", "x-goog-api-key", "api-key", "x-auth-token")

        val DEFAULT: AiHttpTransport = AiHttpTransport()
    }
}
