package icu.windea.pls.ai.transport

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiException
import icu.windea.pls.ai.model.AiHttpException
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.provider.AiModelOptions
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderOptions
import icu.windea.pls.ai.provider.AiProviderRegistry
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URI
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * @see AiHttpTransport
 */
@RunWith(JUnit4::class)
class AiHttpTransportEdgeTest {
    private val fastTransport = AiHttpTransport(
        defaultMaxRetries = 2,
        initialRetryDelayMs = 15L,
        maxRetryDelayMs = 45L,
        includePlatformProxySettings = false,
    )

    // region Streaming & Retry Edges

    @Test
    fun streamChat_doesNotRetryAfterFirstChunkEmitted() {
        val attempts = AtomicInteger(0)
        val firstChunkObserved = CountDownLatch(1)
        val telemetryRef = AtomicReference<AiHttpCallTelemetry?>()

        withServer({ exchange ->
            attempts.incrementAndGet()
            exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
            // Declare larger Content-Length so closing early triggers IOException mid-stream
            exchange.sendResponseHeaders(200, 10_000L)
            val firstFrame = "data: {\"choices\":[{\"delta\":{\"content\":\"hi\"}}]}\n\n"
            exchange.responseBody.write(firstFrame.toByteArray(Charsets.UTF_8))
            exchange.responseBody.flush()
            firstChunkObserved.await(5, TimeUnit.SECONDS)
            exchange.responseBody.close()
        }) { baseUrl ->
            val provider = AiProviderRegistry.get(AiProtocol.OPENAI)
            val thrown = Assert.assertThrows(AiException::class.java) {
                runBlocking {
                    provider.streamChat(
                        providerOptions = AiProviderOptions(
                            id = "midstream-fail",
                            protocol = AiProtocol.OPENAI,
                            baseUrl = baseUrl,
                            apiKey = "sk-midstream",
                            maxRetries = 3,
                        ),
                        modelOptions = AiModelOptions(id = "gpt-5"),
                        request = AiChatRequest(listOf(AiMessage(AiRole.USER, "hi"))),
                        transport = fastTransport,
                        onTelemetry = { telemetryRef.set(it) },
                    ).collect { chunk ->
                        if (chunk is AiStreamChunk.TextDelta) {
                            firstChunkObserved.countDown()
                        }
                    }
                }
            }
            Assert.assertTrue(thrown.error is AiError.Transport)
        }

        Assert.assertEquals("Must not retry once first chunk has been emitted", 1, attempts.get())
        val telemetry = telemetryRef.get()
        Assert.assertNotNull(telemetry)
        Assert.assertEquals(0, telemetry!!.retryCount)
        Assert.assertNotNull(telemetry.ttftMs)
    }

    @Test
    fun executeText_honorsAndClampsRetryAfterHeaderAndRecordsTelemetry() {
        val attempts = AtomicInteger(0)
        val telemetryRef = AtomicReference<AiHttpCallTelemetry?>()

        withServer({ exchange ->
            exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val n = attempts.incrementAndGet()
            if (n == 1) {
                exchange.responseHeaders.add("Retry-After", "5")
                val body = """{"error":{"message":"slow down"}}""".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(429, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } else {
                val body = """{"data":[]}""".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }) { baseUrl ->
            val text = runBlocking {
                fastTransport.executeText(
                    request = AiHttpRequest(
                        uri = URI.create("$baseUrl/models?key=AIzaSuperSecretKey"),
                        method = "GET",
                        headers = mapOf("Authorization" to "Bearer sk-super-secret", "X-Trace" to "trace-1"),
                    ),
                    maxRetries = 2,
                    onTelemetry = { telemetryRef.set(it) },
                )
            }
            Assert.assertEquals("""{"data":[]}""", text)
        }

        Assert.assertEquals(2, attempts.get())
        val telemetry = telemetryRef.get()!!
        Assert.assertEquals(1, telemetry.retryCount)
        Assert.assertEquals(200, telemetry.httpStatusCode)
        Assert.assertFalse("AIzaSuperSecretKey" in telemetry.redactedUrl)
        Assert.assertEquals("***", telemetry.sanitizedHeaders["Authorization"])
        Assert.assertEquals("trace-1", telemetry.sanitizedHeaders["X-Trace"])
        Assert.assertEquals(2, telemetry.attemptLogs.size)
        // Clamped to maxRetryDelayMs = 45L instead of 5000L
        Assert.assertEquals(45L, telemetry.attemptLogs[0].retryDelayMs)
    }

    @Test
    fun executeText_ignoresNegativeAndNonNumericRetryAfter() {
        val attempts = AtomicInteger(0)
        val telemetryRef = AtomicReference<AiHttpCallTelemetry?>()

        withServer({ exchange ->
            exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val n = attempts.incrementAndGet()
            exchange.responseHeaders.add("Retry-After", if (n == 1) "not-a-number" else "-10")
            val body = """{"error":{"message":"busy"}}""".toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(429, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }) { baseUrl ->
            Assert.assertThrows(AiHttpException::class.java) {
                runBlocking {
                    fastTransport.executeText(
                        request = AiHttpRequest(uri = URI.create("$baseUrl/test"), method = "GET"),
                        maxRetries = 1,
                        onTelemetry = { telemetryRef.set(it) },
                    )
                }
            }
        }

        val retryDelay = telemetryRef.get()!!.attemptLogs[0].retryDelayMs
        Assert.assertTrue(retryDelay in 0L..45L)
    }

    @Test
    fun streamChat_handlesNon2xxLargeErrorBodyWithReadLimitTruncation() {
        val largeError = "E".repeat(80 * 1024)
        withServer({ exchange ->
            exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val bytes = largeError.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(500, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }) { baseUrl ->
            val provider = AiProviderRegistry.get(AiProtocol.OPENAI)
            val ex = Assert.assertThrows(AiHttpException::class.java) {
                runBlocking {
                    provider.streamChat(
                        providerOptions = AiProviderOptions(
                            id = "large-err",
                            protocol = AiProtocol.OPENAI,
                            baseUrl = baseUrl,
                            apiKey = "sk-err",
                            maxRetries = 0,
                        ),
                        modelOptions = AiModelOptions(id = "gpt-5"),
                        request = AiChatRequest(listOf(AiMessage(AiRole.USER, "hi"))),
                        transport = fastTransport,
                    ).toList()
                }
            }
            Assert.assertEquals(500, ex.statusCode)
            Assert.assertTrue((ex.rawBody?.length ?: 0) <= 64 * 1024)
        }
    }

    @Test
    fun executeText_connectionRefusedWrapsAsRetryableTransportError() {
        val unusedPort = ServerSocket(0).use { it.localPort }
        val ex = Assert.assertThrows(AiException::class.java) {
            runBlocking {
                fastTransport.executeText(
                    request = AiHttpRequest(uri = URI.create("http://127.0.0.1:$unusedPort/v1/models"), method = "GET"),
                    connectTimeoutMs = 500L,
                    requestTimeoutMs = 1000L,
                    maxRetries = 1,
                )
            }
        }
        val transportError = ex.error as AiError.Transport
        Assert.assertFalse(transportError.isTimeout)
        Assert.assertTrue(transportError.isRetryable)
    }

    @Test
    fun executeText_readTimeoutWhileWaitingForResponse_wrapsAsTimeoutTransportError() {
        // Block the handler longer than the client request timeout without sending any response headers.
        withServer({ exchange ->
            Thread.sleep(2000)
            runCatching {
                exchange.sendResponseHeaders(200, 0)
                exchange.responseBody.close()
            }
        }) { baseUrl ->
            val ex = Assert.assertThrows(AiException::class.java) {
                runBlocking {
                    fastTransport.executeText(
                        request = AiHttpRequest(uri = URI.create("$baseUrl/v1/models"), method = "GET"),
                        connectTimeoutMs = 1000L,
                        requestTimeoutMs = 250L,
                        maxRetries = 0,
                    )
                }
            }
            val transportError = ex.error as AiError.Transport
            Assert.assertTrue("Blocked response should surface as a timeout transport error", transportError.isTimeout)
        }
    }

    // endregion

    // region Helpers

    private fun <T> withServer(handler: (HttpExchange) -> Unit, block: (String) -> T): T {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val executor = Executors.newCachedThreadPool()
        server.executor = executor
        server.createContext("/") { exchange -> handler(exchange) }
        server.start()
        return try {
            block("http://127.0.0.1:${server.address.port}")
        } finally {
            server.stop(0)
            executor.shutdownNow()
        }
    }

    // endregion
}
