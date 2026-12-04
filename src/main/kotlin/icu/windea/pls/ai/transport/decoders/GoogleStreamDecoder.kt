package icu.windea.pls.ai.transport.decoders

import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.getArrayOrNull
import icu.windea.pls.core.data.getBooleanOrNull
import icu.windea.pls.core.data.getIntOrNull
import icu.windea.pls.core.data.getObjectOrNull
import icu.windea.pls.core.data.getStringOrNull
import kotlinx.serialization.json.JsonObject

/**
 * Google Gemini SSE 有状态流解码器。
 */
class GoogleStreamDecoder : AiStreamDecoder {
    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    private var completed = false
    private var pendingFinishReason: AiFinishReason? = null
    private var lastUsage: AiUsage? = null
    private var hasContent = false

    override fun decode(data: String, eventType: String?): List<AiStreamChunk> {
        val trimmed = data.trim()
        if (trimmed.isEmpty()) return emptyList()

        val root = JsonService.readObjectOrNull(trimmed) ?: return emptyList()
        root["error"]?.let { errorElement ->
            completed = true
            return listOf(AiStreamChunk.Error(AiErrorParser.parseStreamError(errorElement)))
        }

        val chunks = mutableListOf<AiStreamChunk>()
        val firstCandidate = root.getArrayOrNull("candidates")?.firstOrNull() as? JsonObject
        if (firstCandidate != null) {
            val parts = firstCandidate.getObjectOrNull("content")?.getArrayOrNull("parts")
            if (parts != null) {
                for (partElement in parts) {
                    val part = partElement as? JsonObject ?: continue
                    val text = part.getStringOrNull("text")
                    if (text.isNullOrEmpty()) continue
                    hasContent = true
                    if (part.getBooleanOrNull("thought") == true) {
                        chunks += AiStreamChunk.ThinkingDelta(text)
                    } else {
                        chunks += AiStreamChunk.TextDelta(text)
                    }
                }
            }
            firstCandidate.getStringOrNull("finishReason")?.let { reason ->
                pendingFinishReason = mapFinishReason(reason)
            }
        }

        root.getObjectOrNull("usageMetadata")?.let { usageObj ->
            val input = usageObj.getIntOrNull("promptTokenCount") ?: 0
            val output = usageObj.getIntOrNull("candidatesTokenCount") ?: 0
            val total = usageObj.getIntOrNull("totalTokenCount") ?: (input + output)
            val cached = usageObj.getIntOrNull("cachedContentTokenCount") ?: 0
            val reasoning = usageObj.getIntOrNull("thoughtsTokenCount") ?: 0
            val usage = AiUsage(
                inputTokens = input,
                outputTokens = output,
                totalTokens = total,
                cachedInputTokens = cached,
                reasoningTokens = reasoning,
            )
            lastUsage = usage
            chunks += AiStreamChunk.Usage(usage)
        }
        return chunks
    }

    override fun onClosed(): List<AiStreamChunk> {
        if (completed) return emptyList()
        if (pendingFinishReason == null && !hasContent && lastUsage == null) return emptyList()
        completed = true
        return listOf(
            AiStreamChunk.Finish(
                reason = pendingFinishReason ?: AiFinishReason.STOP,
                usage = lastUsage,
            )
        )
    }

    private fun mapFinishReason(raw: String): AiFinishReason {
        return when (raw.uppercase()) {
            "STOP" -> AiFinishReason.STOP
            "MAX_TOKENS" -> AiFinishReason.LENGTH
            "SAFETY", "RECITATION", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII" -> AiFinishReason.CONTENT_FILTER
            else -> AiFinishReason.UNKNOWN
        }
    }
}
