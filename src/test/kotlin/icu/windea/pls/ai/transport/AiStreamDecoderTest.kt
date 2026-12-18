package icu.windea.pls.ai.transport

import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderRegistry
import icu.windea.pls.ai.transport.decoders.AnthropicStreamDecoder
import icu.windea.pls.ai.transport.decoders.GoogleStreamDecoder
import icu.windea.pls.ai.transport.decoders.OllamaStreamDecoder
import icu.windea.pls.ai.transport.decoders.OpenAiStreamDecoder
import icu.windea.pls.core.data.JsonService
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 验证 [SseParser] 分帧边界及四套协议 [AiStreamDecoder] 的 `.jsonl` 轨迹回放解码。
 *
 * @see SseParser
 * @see AiStreamDecoder
 * @see OpenAiStreamDecoder
 * @see AnthropicStreamDecoder
 * @see GoogleStreamDecoder
 * @see OllamaStreamDecoder
 */
@RunWith(JUnit4::class)
class AiStreamDecoderTest {
    // region SseParser

    @Test
    fun sseParser_handlesBomCommentsMultilineAndFlush() {
        val parser = SseParser()
        val lines = listOf(
            "\uFEFF: keep-alive",
            "id: 1",
            "event: message",
            "data: line1",
            "data:line2",
            "",
            "data: trailing-without-blank-line",
        )
        val events = mutableListOf<SseEvent>()
        for (line in lines) {
            parser.feedLine(line)?.let { events += it }
        }
        parser.flush()?.let { events += it }

        Assert.assertEquals(2, events.size)
        Assert.assertEquals(SseEvent(event = "message", data = "line1\nline2", id = "1"), events[0])
        Assert.assertEquals(SseEvent(event = null, data = "trailing-without-blank-line", id = "1"), events[1])
    }

    @Test
    fun sseParser_ignoresEmptyPingWithoutData() {
        val parser = SseParser()
        Assert.assertNull(parser.feedLine("event: ping"))
        Assert.assertNull(parser.feedLine(""))
        Assert.assertNull(parser.flush())
    }

    // endregion

    // region JSONL Trace Replay

    @Test
    fun replayOpenAiTrace() {
        val chunks = replaySseTrace(AiProtocol.OPENAI, "/ai/stream_traces/openai_chat.jsonl")
        Assert.assertEquals(
            listOf(
                AiStreamChunk.ThinkingDelta("Thinking..."),
                AiStreamChunk.TextDelta("Hello"),
                AiStreamChunk.TextDelta(" world!"),
                AiStreamChunk.Usage(
                    AiUsage(
                        inputTokens = 12,
                        outputTokens = 5,
                        totalTokens = 17,
                        cachedInputTokens = 4,
                        reasoningTokens = 2,
                    )
                ),
                AiStreamChunk.Finish(
                    reason = AiFinishReason.STOP,
                    usage = AiUsage(
                        inputTokens = 12,
                        outputTokens = 5,
                        totalTokens = 17,
                        cachedInputTokens = 4,
                        reasoningTokens = 2,
                    ),
                ),
            ),
            chunks,
        )
    }

    @Test
    fun replayAnthropicTrace() {
        val chunks = replaySseTrace(AiProtocol.ANTHROPIC, "/ai/stream_traces/anthropic_messages.jsonl")
        val expectedUsage = AiUsage(
            inputTokens = 15,
            outputTokens = 8,
            totalTokens = 23,
            cachedInputTokens = 6,
        )
        Assert.assertEquals(
            listOf(
                AiStreamChunk.ThinkingDelta("Analyzing..."),
                AiStreamChunk.TextDelta("Hello"),
                AiStreamChunk.TextDelta(" Claude!"),
                AiStreamChunk.Usage(expectedUsage),
                AiStreamChunk.Finish(reason = AiFinishReason.STOP, usage = expectedUsage),
            ),
            chunks,
        )
    }

    @Test
    fun replayGoogleTrace() {
        val chunks = replaySseTrace(AiProtocol.GOOGLE, "/ai/stream_traces/google_gemini.jsonl")
        val expectedUsage = AiUsage(
            inputTokens = 20,
            outputTokens = 7,
            totalTokens = 29,
            cachedInputTokens = 5,
            reasoningTokens = 2,
        )
        Assert.assertEquals(
            listOf(
                AiStreamChunk.ThinkingDelta("Reasoning..."),
                AiStreamChunk.TextDelta("Hello"),
                AiStreamChunk.TextDelta(" Gemini!"),
                AiStreamChunk.Usage(expectedUsage),
                AiStreamChunk.Finish(reason = AiFinishReason.STOP, usage = expectedUsage),
            ),
            chunks,
        )
    }

    @Test
    fun replayOllamaNdjsonTrace() {
        val decoder = AiProviderRegistry.get(AiProtocol.OLLAMA).createStreamDecoder()
        val lines = readResourceLines("/ai/stream_traces/ollama_chat.jsonl")
        val chunks = mutableListOf<AiStreamChunk>()
        for (line in lines) {
            chunks += decoder.decode(line)
        }
        chunks += decoder.onClosed()

        val expectedUsage = AiUsage(inputTokens = 10, outputTokens = 4, totalTokens = 14)
        Assert.assertEquals(
            listOf(
                AiStreamChunk.ThinkingDelta("Local thinking..."),
                AiStreamChunk.TextDelta("Hello"),
                AiStreamChunk.TextDelta(" Ollama!"),
                AiStreamChunk.Usage(expectedUsage),
                AiStreamChunk.Finish(reason = AiFinishReason.STOP, usage = expectedUsage),
            ),
            chunks,
        )
        // 再次调用 onClosed 应保持幂等
        Assert.assertTrue(decoder.onClosed().isEmpty())
    }

    @Test
    fun decoders_mapInStreamErrorPayloads() {
        val openAiChunks = AiProviderRegistry.get(AiProtocol.OPENAI).createStreamDecoder()
            .decode("""{"error":{"message":"Rate limit reached","code":"rate_limit_exceeded"}}""")
        Assert.assertTrue((openAiChunks.single() as AiStreamChunk.Error).error is AiError.RateLimit)

        val anthropicChunks = AiProviderRegistry.get(AiProtocol.ANTHROPIC).createStreamDecoder()
            .decode("""{"type":"error","error":{"type":"authentication_error","message":"Invalid API key"}}""", "error")
        Assert.assertTrue((anthropicChunks.single() as AiStreamChunk.Error).error is AiError.Authentication)

        val googleChunks = AiProviderRegistry.get(AiProtocol.GOOGLE).createStreamDecoder()
            .decode("""{"error":{"code":429,"message":"Resource exhausted rate limit"}}""")
        Assert.assertTrue((googleChunks.single() as AiStreamChunk.Error).error is AiError.RateLimit)

        val ollamaChunks = AiProviderRegistry.get(AiProtocol.OLLAMA).createStreamDecoder()
            .decode("""{"error":"model 'missing' not found"}""")
        Assert.assertTrue((ollamaChunks.single() as AiStreamChunk.Error).error is AiError.Unknown)
    }

    // endregion

    private fun replaySseTrace(protocol: AiProtocol, resourcePath: String): List<AiStreamChunk> {
        val decoder = AiProviderRegistry.get(protocol).createStreamDecoder()
        val chunks = mutableListOf<AiStreamChunk>()
        for (line in readResourceLines(resourcePath)) {
            val obj = JsonService.read<JsonObject>(line)
            val event = (obj["event"] as? JsonPrimitive)?.contentOrNull
            val data = (obj["data"] as? JsonPrimitive)?.contentOrNull ?: continue
            chunks += decoder.decode(SseEvent(event = event, data = data))
        }
        chunks += decoder.onClosed()
        Assert.assertTrue(decoder.onClosed().isEmpty())
        return chunks
    }

    private fun readResourceLines(path: String): List<String> {
        val stream = javaClass.getResourceAsStream(path)
            ?: error("Missing test trace resource: $path")
        return stream.bufferedReader(Charsets.UTF_8).useLines { seq ->
            seq.filter { it.isNotBlank() }.toList()
        }
    }
}
