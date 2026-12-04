package icu.windea.pls.ai.transport.decoders

import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.getArrayOrNull
import icu.windea.pls.core.data.getIntOrNull
import icu.windea.pls.core.data.getObjectOrNull
import icu.windea.pls.core.data.getStringOrNull
import kotlinx.serialization.json.JsonObject

/**
 * OpenAI Chat Completions SSE 有状态流解码器。
 */
class OpenAiStreamDecoder : AiStreamDecoder {
    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    private var completed = false
    private var pendingFinishReason: AiFinishReason? = null
    private var lastUsage: AiUsage? = null
    private var hasContent = false

    override fun decode(data: String, eventType: String?): List<AiStreamChunk> {
        val trimmed = data.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed == "[DONE]") {
            return completeIfNeeded(defaultReason = AiFinishReason.STOP)
        }

        val root = JsonService.readObjectOrNull(trimmed) ?: return emptyList()
        root["error"]?.let { errorElement ->
            completed = true
            return listOf(AiStreamChunk.Error(AiErrorParser.parseStreamError(errorElement)))
        }

        val chunks = mutableListOf<AiStreamChunk>()
        val choices = root.getArrayOrNull("choices")
        val firstChoice = choices?.firstOrNull() as? JsonObject
        if (firstChoice != null) {
            val delta = firstChoice.getObjectOrNull("delta") ?: firstChoice.getObjectOrNull("message")
            if (delta != null) {
                val thinking = delta.getStringOrNull("reasoning_content")
                    ?: delta.getStringOrNull("reasoning")
                    ?: delta.getStringOrNull("reasoning_text")
                if (!thinking.isNullOrEmpty()) {
                    hasContent = true
                    chunks += AiStreamChunk.ThinkingDelta(thinking)
                }
                val content = delta.getStringOrNull("content")
                if (!content.isNullOrEmpty()) {
                    hasContent = true
                    chunks += AiStreamChunk.TextDelta(content)
                }
            }
            firstChoice.getStringOrNull("finish_reason")?.let { rawReason ->
                pendingFinishReason = mapFinishReason(rawReason)
            }
        }

        root.getObjectOrNull("usage")?.let { usageObj ->
            val usage = parseUsage(usageObj)
            lastUsage = usage
            chunks += AiStreamChunk.Usage(usage)
        }
        return chunks
    }

    override fun onClosed(): List<AiStreamChunk> {
        if (completed) return emptyList()
        if (pendingFinishReason == null && !hasContent && lastUsage == null) return emptyList()
        return completeIfNeeded(defaultReason = AiFinishReason.STOP)
    }

    @Suppress("SameParameterValue")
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

    private fun parseUsage(obj: JsonObject): AiUsage {
        val input = obj.getIntOrNull("prompt_tokens") ?: obj.getIntOrNull("input_tokens") ?: 0
        val output = obj.getIntOrNull("completion_tokens") ?: obj.getIntOrNull("output_tokens") ?: 0
        val total = obj.getIntOrNull("total_tokens") ?: (input + output)
        val cached = obj.getObjectOrNull("prompt_tokens_details")?.getIntOrNull("cached_tokens") ?: 0
        val reasoning = obj.getObjectOrNull("completion_tokens_details")?.getIntOrNull("reasoning_tokens") ?: 0
        return AiUsage(
            inputTokens = input,
            outputTokens = output,
            totalTokens = total,
            cachedInputTokens = cached,
            reasoningTokens = reasoning,
        )
    }

    private fun mapFinishReason(raw: String): AiFinishReason {
        return when (raw.lowercase()) {
            "stop" -> AiFinishReason.STOP
            "length", "max_tokens" -> AiFinishReason.LENGTH
            "content_filter" -> AiFinishReason.CONTENT_FILTER
            else -> AiFinishReason.UNKNOWN
        }
    }
}
