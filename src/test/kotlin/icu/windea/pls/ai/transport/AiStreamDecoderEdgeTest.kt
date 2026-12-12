package icu.windea.pls.ai.transport

import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.transport.decoders.AnthropicStreamDecoder
import icu.windea.pls.ai.transport.decoders.GoogleStreamDecoder
import icu.windea.pls.ai.transport.decoders.OllamaStreamDecoder
import icu.windea.pls.ai.transport.decoders.OpenAiStreamDecoder
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see SseParser
 * @see OpenAiStreamDecoder
 * @see AnthropicStreamDecoder
 * @see GoogleStreamDecoder
 * @see OllamaStreamDecoder
 */
@RunWith(JUnit4::class)
class AiStreamDecoderEdgeTest {
    // region SseParser Edges

    @Test
    fun sseParser_handlesRetryNullIdAndCrLf() {
        val parser = SseParser()
        Assert.assertNull(parser.feedLine("id: valid-1\r"))
        Assert.assertNull(parser.feedLine("id: bad\u0000id\r"))
        Assert.assertNull(parser.feedLine("retry: 1500\r"))
        Assert.assertNull(parser.feedLine("retry: invalid\r"))
        Assert.assertNull(parser.feedLine("retry: -5\r"))
        Assert.assertNull(parser.feedLine("fieldOnlyNoColon\r"))
        Assert.assertNull(parser.feedLine("data: payload\r"))
        val event = parser.feedLine("\r")
        // 非负整数以外的 retry 按规范忽略，保留此前设置的 1500
        Assert.assertEquals(SseEvent(event = null, data = "payload", id = "valid-1", retry = 1500L), event)

        Assert.assertNull(parser.feedLine("retry: 2500"))
        Assert.assertNull(parser.feedLine("data: ok"))
        Assert.assertEquals(2500L, parser.flush()?.retry)
    }

    @Test
    fun sseParser_ignoresInvalidAndNegativeRetryKeepingPreviousValue() {
        val parser = SseParser()
        Assert.assertNull(parser.feedLine("retry: 3000"))
        Assert.assertNull(parser.feedLine("retry: abc"))
        Assert.assertNull(parser.feedLine("retry: -1"))
        Assert.assertNull(parser.feedLine("data: x"))
        Assert.assertEquals(3000L, parser.flush()?.retry)
    }

    // endregion

    // region OpenAiStreamDecoder

    @Test
    fun openAi_handlesAlternativeFieldsFinishReasonsAndUnclosedCompletion() {
        val decoder = OpenAiStreamDecoder()
        // Empty closed stream emits nothing
        Assert.assertTrue(OpenAiStreamDecoder().onClosed().isEmpty())

        // Malformed JSON is ignored
        Assert.assertTrue(decoder.decode("{broken-json", null).isEmpty())

        val msgChunks = decoder.decode(
            """{"choices":[{"message":{"reasoning":"ThinkA","content":"OutA"},"finish_reason":"max_tokens"}],"usage":{"input_tokens":3,"output_tokens":4}}""",
            null,
        )
        Assert.assertEquals(
            listOf(
                AiStreamChunk.ThinkingDelta("ThinkA"),
                AiStreamChunk.TextDelta("OutA"),
                AiStreamChunk.Usage(AiUsage(inputTokens = 3, outputTokens = 4, totalTokens = 7)),
            ),
            msgChunks,
        )

        // Closing without [DONE] flushes pending Finish with mapped reason
        val closed = decoder.onClosed()
        Assert.assertEquals(
            listOf(AiStreamChunk.Finish(AiFinishReason.LENGTH, AiUsage(inputTokens = 3, outputTokens = 4, totalTokens = 7))),
            closed,
        )

        // Closing after delta content with no [DONE] defaults to STOP
        val noDoneDecoder = OpenAiStreamDecoder()
        noDoneDecoder.decode("""{"choices":[{"delta":{"reasoning_text":"R"}}]}""", null)
        Assert.assertEquals(listOf(AiStreamChunk.Finish(AiFinishReason.STOP, null)), noDoneDecoder.onClosed())

        val filterDecoder = OpenAiStreamDecoder()
        filterDecoder.decode("""{"choices":[{"delta":{"content":"x"},"finish_reason":"content_filter"}]}""", null)
        Assert.assertEquals(AiFinishReason.CONTENT_FILTER, (filterDecoder.decode("[DONE]", null).single() as AiStreamChunk.Finish).reason)
    }

    // endregion

    // region AnthropicStreamDecoder

    @Test
    fun anthropic_handlesStopReasonsIgnoredEventsAndUnclosedStream() {
        Assert.assertTrue(AnthropicStreamDecoder().onClosed().isEmpty())

        val decoder = AnthropicStreamDecoder()
        Assert.assertTrue(decoder.decode("""{"type":"ping"}""", "ping").isEmpty())
        Assert.assertTrue(decoder.decode("{bad", null).isEmpty())

        Assert.assertEquals(
            listOf(AiStreamChunk.TextDelta("hi")),
            decoder.decode("""{"type":"content_block_delta","delta":{"type":"text_delta","text":"hi"}}""", null),
        )
        decoder.decode("""{"type":"message_delta","delta":{"stop_reason":"max_tokens"}}""", null)
        Assert.assertEquals(listOf(AiStreamChunk.Finish(AiFinishReason.LENGTH, null)), decoder.onClosed())

        // Unclosed stream without stop_reason closes with UNKNOWN
        val unclosed = AnthropicStreamDecoder()
        unclosed.decode("""{"type":"content_block_delta","delta":{"type":"text_delta","text":"partial"}}""", null)
        Assert.assertEquals(listOf(AiStreamChunk.Finish(AiFinishReason.UNKNOWN, null)), unclosed.onClosed())

        // refusal maps to CONTENT_FILTER and stop_sequence maps to STOP
        val refusal = AnthropicStreamDecoder()
        refusal.decode("""{"type":"message_delta","delta":{"stop_reason":"refusal"}}""", null)
        Assert.assertEquals(AiFinishReason.CONTENT_FILTER, (refusal.decode("""{"type":"message_stop"}""", null).single() as AiStreamChunk.Finish).reason)
    }

    // endregion

    // region GoogleStreamDecoder

    @Test
    fun google_handlesMultiPartsSafetyReasonsAndUsageOnly() {
        Assert.assertTrue(GoogleStreamDecoder().onClosed().isEmpty())

        val decoder = GoogleStreamDecoder()
        val multi = decoder.decode(
            """{"candidates":[{"content":{"parts":[{"thought":true,"text":"T1"},{"text":"A1"}]},"finishReason":"SAFETY"}]}""",
            null,
        )
        Assert.assertEquals(listOf(AiStreamChunk.ThinkingDelta("T1"), AiStreamChunk.TextDelta("A1")), multi)
        Assert.assertEquals(listOf(AiStreamChunk.Finish(AiFinishReason.CONTENT_FILTER, null)), decoder.onClosed())

        val maxTokens = GoogleStreamDecoder()
        maxTokens.decode("""{"usageMetadata":{"promptTokenCount":5,"candidatesTokenCount":2,"totalTokenCount":7}}""", null)
        maxTokens.decode("""{"candidates":[{"finishReason":"MAX_TOKENS"}]}""", null)
        val closed = maxTokens.onClosed().single() as AiStreamChunk.Finish
        Assert.assertEquals(AiFinishReason.LENGTH, closed.reason)
        Assert.assertEquals(7, closed.usage?.totalTokens)
    }

    // endregion

    // region OllamaStreamDecoder

    @Test
    fun ollama_handlesDoneReasonsWithoutUsageAndUnclosedStream() {
        Assert.assertTrue(OllamaStreamDecoder().onClosed().isEmpty())

        val decoder = OllamaStreamDecoder()
        val finishChunks = decoder.decode("""{"message":{"content":"ok"},"done":true,"done_reason":"length"}""", null)
        Assert.assertEquals(
            listOf(AiStreamChunk.TextDelta("ok"), AiStreamChunk.Finish(AiFinishReason.LENGTH, null)),
            finishChunks,
        )

        val unclosed = OllamaStreamDecoder()
        unclosed.decode("""{"message":{"thinking":"hmm"},"done":false}""", null)
        Assert.assertEquals(listOf(AiStreamChunk.Finish(AiFinishReason.UNKNOWN, null)), unclosed.onClosed())
    }

    // endregion
}
