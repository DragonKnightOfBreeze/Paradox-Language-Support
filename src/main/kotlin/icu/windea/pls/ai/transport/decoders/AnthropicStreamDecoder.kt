package icu.windea.pls.ai.transport.decoders

import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.getIntOrNull
import icu.windea.pls.core.data.getObjectOrNull
import icu.windea.pls.core.data.getStringOrNull
import kotlinx.serialization.json.JsonObject

/**
 * Anthropic Messages SSE 有状态流解码器。
 */
class AnthropicStreamDecoder : AiStreamDecoder {
    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    private var completed = false
    private var inputTokens = 0
    private var cachedInputTokens = 0
    private var outputTokens = 0
    private var pendingFinishReason: AiFinishReason? = null
    private var lastUsage: AiUsage? = null
    private var hasContent = false

    override fun decode(data: String, eventType: String?): List<AiStreamChunk> {
        val trimmed = data.trim()
        if (trimmed.isEmpty()) return emptyList()

        val root = JsonService.readObjectOrNull(trimmed) ?: return emptyList()
        val type = eventType ?: root.getStringOrNull("type")
        if (type == "error" || root.containsKey("error")) {
            completed = true
            return listOf(AiStreamChunk.Error(AiErrorParser.parseStreamError(root)))
        }

        return when (type) {
            "message_start" -> handleMessageStart(root)
            "content_block_delta" -> handleContentDelta(root)
            "message_delta" -> handleMessageDelta(root)
            "message_stop" -> completeIfNeeded(defaultReason = AiFinishReason.STOP)
            else -> emptyList()
        }
    }

    override fun onClosed(): List<AiStreamChunk> {
        if (completed) return emptyList()
        if (pendingFinishReason == null && !hasContent && lastUsage == null) return emptyList()
        return completeIfNeeded(defaultReason = AiFinishReason.UNKNOWN)
    }

    private fun handleMessageStart(root: JsonObject): List<AiStreamChunk> {
        val usageObj = root.getObjectOrNull("message")?.getObjectOrNull("usage") ?: return emptyList()
        inputTokens = usageObj.getIntOrNull("input_tokens") ?: inputTokens
        cachedInputTokens = usageObj.getIntOrNull("cache_read_input_tokens") ?: cachedInputTokens
        outputTokens = usageObj.getIntOrNull("output_tokens") ?: outputTokens
        return emptyList()
    }

    private fun handleContentDelta(root: JsonObject): List<AiStreamChunk> {
        val delta = root.getObjectOrNull("delta") ?: return emptyList()
        return when (delta.getStringOrNull("type")) {
            "text_delta" -> {
                val text = delta.getStringOrNull("text")
                if (text.isNullOrEmpty()) emptyList() else {
                    hasContent = true
                    listOf(AiStreamChunk.TextDelta(text))
                }
            }
            "thinking_delta" -> {
                val thinking = delta.getStringOrNull("thinking")
                if (thinking.isNullOrEmpty()) emptyList() else {
                    hasContent = true
                    listOf(AiStreamChunk.ThinkingDelta(thinking))
                }
            }
            else -> emptyList()
        }
    }

    private fun handleMessageDelta(root: JsonObject): List<AiStreamChunk> {
        val chunks = mutableListOf<AiStreamChunk>()
        root.getObjectOrNull("delta")?.getStringOrNull("stop_reason")?.let { stopReason ->
            pendingFinishReason = mapStopReason(stopReason)
        }
        root.getObjectOrNull("usage")?.let { usageObj ->
            val inTokens = usageObj.getIntOrNull("input_tokens") ?: inputTokens
            val outTokens = usageObj.getIntOrNull("output_tokens") ?: outputTokens
            val cached = usageObj.getIntOrNull("cache_read_input_tokens") ?: cachedInputTokens
            inputTokens = inTokens
            outputTokens = outTokens
            cachedInputTokens = cached
            val usage = AiUsage(
                inputTokens = inTokens,
                outputTokens = outTokens,
                totalTokens = inTokens + outTokens,
                cachedInputTokens = cached,
            )
            lastUsage = usage
            chunks += AiStreamChunk.Usage(usage)
        }
        return chunks
    }

    private fun completeIfNeeded(defaultReason: AiFinishReason): List<AiStreamChunk> {
        if (completed) return emptyList()
        completed = true
        return listOf(
            AiStreamChunk.Finish(
                reason = pendingFinishReason ?: defaultReason,
                usage = lastUsage,
            )
        )
    }

    private fun mapStopReason(raw: String): AiFinishReason {
        return when (raw.lowercase()) {
            "end_turn", "stop_sequence" -> AiFinishReason.STOP
            "max_tokens" -> AiFinishReason.LENGTH
            "refusal" -> AiFinishReason.CONTENT_FILTER
            else -> AiFinishReason.UNKNOWN
        }
    }
}
