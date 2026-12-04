package icu.windea.pls.ai.transport

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiHttpException
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiProtocol
import icu.windea.pls.ai.providers.AiProviderOptions
import icu.windea.pls.ai.providers.AiProviderRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.net.InetSocketAddress
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * 基于本地 [HttpServer] 的全离线传输层测试与“配置 × 数据集”组合测试矩阵。
 *
 * @see AiHttpTransport
 * @see AiErrorParser
 * @see AiProviderRegistry
 */
@RunWith(JUnit4::class)
class AiHttpTransportOfflineMatrixTest {
    private val fastTransport = AiHttpTransport(
        defaultMaxRetries = 3,
        initialRetryDelayMs = 15L,
        maxRetryDelayMs = 60L,
        includePlatformProxySettings = false,
    )

    // region Config x Dataset Offline Matrix

    private data class MatrixDataset(
        val id: String,
        val inputLine: String,
        val expectedOutput: String,
    )

    @Test
    fun offlineMatrix_protocolsTimesDatasets() {
        val protocols = listOf(AiProtocol.OPENAI, AiProtocol.ANTHROPIC, AiProtocol.GOOGLE, AiProtocol.OLLAMA)
        val datasets = listOf(
            MatrixDataset("plain", "greeting:0 \"Hello\"", "greeting:0 \"你好\""),
            MatrixDataset("rich-text", "tooltip:0 \"§YWarning§!: \$VALUE\$\"", "tooltip:0 \"§Y警告§!：\$VALUE\$\""),
        )

        for (protocol in protocols) {
            for (dataset in datasets) {
                verifyProtocolWithDataset(protocol, dataset)
            }
        }
    }

    private fun verifyProtocolWithDataset(protocol: AiProtocol, dataset: MatrixDataset) {
        val capturedBodies = CopyOnWriteArrayList<String>()
        val capturedPaths = CopyOnWriteArrayList<String>()

        withServer({ exchange ->
            val pathWithQuery = buildString {
                append(exchange.requestURI.path)
                exchange.requestURI.rawQuery?.let { append('?').append(it) }
            }
            capturedPaths += pathWithQuery
            val reqBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()

            when {
                exchange.requestMethod == "GET" -> respondJson(exchange, 200, modelsPayloadFor(protocol))
                pathWithQuery.endsWith("/api/show") -> respondJson(exchange, 200, """{"capabilities":["completion"]}""")
                else -> {
                    if (reqBody.isNotEmpty()) capturedBodies += reqBody
                    respondStream(exchange, protocol, dataset.expectedOutput)
                }
            }
        }) { baseUrl ->
            val provider = AiProviderRegistry.get(protocol)
            val providerOptions = AiProviderOptions(
                id = "matrix-${protocol.name.lowercase()}",
                protocol = protocol,
                baseUrl = baseUrl,
                apiKey = "sk-matrix-${dataset.id}",
            )

            runBlocking {
                val models = provider.listModels(providerOptions, fastTransport)
                Assert.assertTrue(models.isNotEmpty())

                val modelOptions = AiModelOptions(id = models.first().id)
                val request = AiChatRequest(
                    systemPrompt = "Translate Paradox localisation faithfully.",
                    messages = listOf(AiMessage(AiRole.USER, dataset.inputLine)),
                )
                val chunks = provider.streamChat(providerOptions, modelOptions, request, fastTransport).toList()

                val text = chunks.filterIsInstance<AiStreamChunk.TextDelta>().joinToString("") { it.text }
                Assert.assertEquals("Matrix failed for $protocol x ${dataset.id}", dataset.expectedOutput, text)
                Assert.assertTrue(
                    "Expected Finish(STOP) for $protocol x ${dataset.id}, got $chunks",
                    chunks.any { it is AiStreamChunk.Finish && it.reason == AiFinishReason.STOP },
                )
            }

            Assert.assertTrue(capturedPaths.isNotEmpty())
            Assert.assertEquals(1, capturedBodies.size)
            Assert.assertTrue(capturedBodies[0].contains(escapeJson(dataset.inputLine)))
        }
    }

    // endregion

    // region Error Parsing & Retry Boundaries

    @Test
    fun nonRetryableAuthErrors_401And403DoNotRetry() {
        for (status in listOf(401, 403)) {
            val attempts = AtomicInteger(0)
            withServer({ exchange ->
                attempts.incrementAndGet()
                respondJson(exchange, status, """{"error":{"message":"Invalid API key","code":"invalid_api_key"}}""")
            }) { baseUrl ->
                val prepared = AiHttpRequest(uri = URI.create("$baseUrl/chat/completions"), method = "POST", body = "{}")
                val ex = runCatching {
                    runBlocking {
                        AiProviderRegistry.get(AiProtocol.OPENAI).streamChat(
                            providerOptions = AiProviderOptions(id = "test", protocol = AiProtocol.OPENAI, baseUrl = baseUrl, apiKey = "bad"),
                            modelOptions = AiModelOptions(id = "gpt-4o-mini"),
                            request = AiChatRequest(messages = listOf(AiMessage(AiRole.USER, "hi"))),
                            transport = fastTransport,
                        ).toList()
                    }
                }.exceptionOrNull()

                Assert.assertTrue("Expected AiHttpException for $status on $prepared", ex is AiHttpException)
                val httpEx = ex as AiHttpException
                Assert.assertEquals(status, httpEx.statusCode)
                Assert.assertFalse(httpEx.isRetryable)
                Assert.assertTrue(httpEx.error is AiError.Authentication)
                Assert.assertEquals("Invalid API key", httpEx.error.message)
                Assert.assertEquals(1, attempts.get())
            }
        }
    }

    @Test
    fun errorParser_classifiesClientAndQuotaErrorsWithoutRetrying() {
        val cases = listOf(
            402 to """{"error":{"message":"Insufficient balance"}}""" to AiError.QuotaExceeded::class.java,
            400 to """{"error":{"message":"This model's maximum context length is 8192 tokens"}}""" to AiError.InvalidRequest::class.java,
            400 to """{"detail":[{"msg":"Blocked by content_policy check"}]}""" to AiError.ContentPolicy::class.java,
        )
        for ((statusAndBody, expectedClass) in cases) {
            val (status, body) = statusAndBody
            val attempts = AtomicInteger(0)
            withServer({ exchange ->
                attempts.incrementAndGet()
                respondJson(exchange, status, body)
            }) { baseUrl ->
                val req = AiHttpRequest(uri = URI.create("$baseUrl/test"), method = "GET")
                val ex = runCatching { runBlocking { fastTransport.executeText(req) } }.exceptionOrNull()
                Assert.assertTrue(ex is AiHttpException)
                val httpEx = ex as AiHttpException
                Assert.assertTrue(expectedClass.isInstance(httpEx.error))
                Assert.assertFalse(httpEx.isRetryable)
                Assert.assertEquals(1, attempts.get())
            }
        }
    }

    @Test
    fun retryableErrors_429And5xxRetryUpToLimitAndRecover() {
        val attempts = AtomicInteger(0)
        withServer({ exchange ->
            val count = attempts.incrementAndGet()
            when (count) {
                1 -> {
                    exchange.responseHeaders.add("Retry-After", "0")
                    respondJson(exchange, 429, """{"error":{"message":"Too many requests"}}""")
                }
                2 -> respondJson(exchange, 503, """{"message":"Upstream overloaded"}""")
                else -> respondJson(exchange, 200, """{"data":[{"id":"gpt-4.1-mini"}]}""")
            }
        }) { baseUrl ->
            val provider = AiProviderRegistry.get(AiProtocol.OPENAI)
            val options = AiProviderOptions(id = "retry", protocol = AiProtocol.OPENAI, baseUrl = baseUrl, apiKey = "sk-ok")
            val models = runBlocking { provider.listModels(options, fastTransport) }
            Assert.assertEquals(3, attempts.get())
            Assert.assertEquals(listOf("gpt-4.1-mini"), models.map { it.id })
        }

        // 持续 500 时总计尝试 1 + 3 = 4 次后抛出 AiHttpException(ServerError)
        val exhaustedAttempts = AtomicInteger(0)
        withServer({ exchange ->
            exhaustedAttempts.incrementAndGet()
            respondJson(exchange, 500, """{"error":{"message":"Internal error"}}""")
        }) { baseUrl ->
            val req = AiHttpRequest(uri = URI.create("$baseUrl/models"), method = "GET")
            val ex = runCatching { runBlocking { fastTransport.executeText(req, maxRetries = 3) } }.exceptionOrNull()
            Assert.assertTrue(ex is AiHttpException)
            val httpEx = ex as AiHttpException
            Assert.assertTrue(httpEx.error is AiError.ServerError)
            Assert.assertTrue(httpEx.isRetryable)
            Assert.assertEquals(4, exhaustedAttempts.get())
        }
    }

    // endregion

    // region Coroutine Cancellation Propagation

    @Test
    fun streamCancellation_cancelsInFlightStreamAndPropagatesWithoutRetrying() {
        val attempts = AtomicInteger(0)
        val streamStarted = CountDownLatch(1)
        val serverClosedStream = CountDownLatch(1)

        withServer({ exchange ->
            attempts.incrementAndGet()
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            val out = exchange.responseBody
            try {
                out.write("data: {\"choices\":[{\"delta\":{\"content\":\"first\"}}]}\n\n".toByteArray(Charsets.UTF_8))
                out.flush()
                streamStarted.countDown()
                // 持续尝试推送心跳，直到客户端取消关闭连接后立即感知断开
                repeat(100) {
                    Thread.sleep(50)
                    out.write(": ping\n\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            } catch (_: Exception) {
                // 预期的连接断开
            } finally {
                runCatching { out.close() }
                serverClosedStream.countDown()
            }
        }) { baseUrl ->
            val provider = AiProviderRegistry.get(AiProtocol.OPENAI)
            val providerOptions = AiProviderOptions(id = "cancel", protocol = AiProtocol.OPENAI, baseUrl = baseUrl, apiKey = "sk-c")
            val modelOptions = AiModelOptions(id = "gpt-4o-mini")
            val request = AiChatRequest(messages = listOf(AiMessage(AiRole.USER, "stream")))

            val received = CopyOnWriteArrayList<AiStreamChunk>()
            val cancelledLatch = CountDownLatch(1)

            runBlocking {
                val job = launch(kotlinx.coroutines.Dispatchers.Default) {
                    try {
                        provider.streamChat(providerOptions, modelOptions, request, fastTransport).collect { chunk ->
                            received += chunk
                        }
                    } catch (e: CancellationException) {
                        cancelledLatch.countDown()
                        throw e
                    }
                }
                Assert.assertTrue("Stream should deliver initial chunk", streamStarted.await(3, TimeUnit.SECONDS))
                // 等待首个文本增量进入下游后取消协程
                val deadline = System.currentTimeMillis() + 3000
                while (received.isEmpty() && System.currentTimeMillis() < deadline) {
                    Thread.sleep(10)
                }
                Assert.assertTrue(received.any { it is AiStreamChunk.TextDelta && it.text == "first" })
                job.cancel("User aborted")
                job.join()
            }

            Assert.assertTrue("CancellationException must propagate", cancelledLatch.await(2, TimeUnit.SECONDS))
            Assert.assertTrue("Server stream should terminate quickly on cancel", serverClosedStream.await(3, TimeUnit.SECONDS))
            Assert.assertEquals(1, attempts.get())
        }
    }

    // endregion

    // region Local HttpServer Helpers

    private fun withServer(handler: (HttpExchange) -> Unit, block: (String) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val executor = Executors.newCachedThreadPool()
        server.executor = executor
        server.createContext("/") { exchange -> handler(exchange) }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}")
        } finally {
            server.stop(0)
            executor.shutdownNow()
        }
    }

    private fun respondJson(exchange: HttpExchange, status: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun respondStream(exchange: HttpExchange, protocol: AiProtocol, text: String) {
        val half = text.length / 2
        val part1 = escapeJson(text.substring(0, half))
        val part2 = escapeJson(text.substring(half))
        val payload = when (protocol) {
            AiProtocol.OPENAI -> buildString {
                append("data: {\"choices\":[{\"delta\":{\"content\":\"$part1\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"content\":\"$part2\"},\"finish_reason\":\"stop\"}]}\n\n")
                append("data: {\"choices\":[],\"usage\":{\"prompt_tokens\":8,\"completion_tokens\":4,\"total_tokens\":12}}\n\n")
                append("data: [DONE]\n\n")
            }
            AiProtocol.ANTHROPIC -> buildString {
                append("event: message_start\n")
                append("data: {\"type\":\"message_start\",\"message\":{\"usage\":{\"input_tokens\":8}}}\n\n")
                append("event: content_block_delta\n")
                append("data: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"$part1\"}}\n\n")
                append("event: content_block_delta\n")
                append("data: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"$part2\"}}\n\n")
                append("event: message_delta\n")
                append("data: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"end_turn\"},\"usage\":{\"output_tokens\":4}}\n\n")
                append("event: message_stop\n")
                append("data: {\"type\":\"message_stop\"}\n\n")
            }
            AiProtocol.GOOGLE -> buildString {
                append("data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$part1\"}]}}]}\n\n")
                append("data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$part2\"}]},\"finishReason\":\"STOP\"}],\"usageMetadata\":{\"promptTokenCount\":8,\"candidatesTokenCount\":4,\"totalTokenCount\":12}}\n\n")
            }
            AiProtocol.OLLAMA -> buildString {
                append("{\"message\":{\"role\":\"assistant\",\"content\":\"$part1\"},\"done\":false}\n")
                append("{\"message\":{\"role\":\"assistant\",\"content\":\"$part2\"},\"done\":false}\n")
                append("{\"message\":{\"role\":\"assistant\",\"content\":\"\"},\"done\":true,\"done_reason\":\"stop\",\"prompt_eval_count\":8,\"eval_count\":4}\n")
            }
        }
        val contentType = if (protocol == AiProtocol.OLLAMA) "application/x-ndjson" else "text/event-stream"
        val bytes = payload.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "$contentType; charset=utf-8")
        exchange.sendResponseHeaders(200, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun modelsPayloadFor(protocol: AiProtocol): String {
        return when (protocol) {
            AiProtocol.OPENAI -> """{"data":[{"id":"gpt-4o-mini"}]}"""
            AiProtocol.ANTHROPIC -> """{"data":[{"id":"claude-haiku-4-5","display_name":"Claude Haiku 4.5"}]}"""
            AiProtocol.GOOGLE -> """{"models":[{"name":"models/gemini-2.5-flash","displayName":"Gemini 2.5 Flash"}]}"""
            AiProtocol.OLLAMA -> """{"models":[{"name":"qwen2.5:7b"}]}"""
        }
    }

    private fun escapeJson(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }

    // endregion
}
