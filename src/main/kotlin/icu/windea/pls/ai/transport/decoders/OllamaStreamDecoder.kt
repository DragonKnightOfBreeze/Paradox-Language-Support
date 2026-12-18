package icu.windea.pls.ai.transport.decoders

import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.getBooleanOrNull
import icu.windea.pls.core.data.getIntOrNull
import icu.windea.pls.core.data.getObjectOrNull
import icu.windea.pls.core.data.getStringOrNull

/**
 * Ollama NDJSON 有状态流解码器。
 */
class OllamaStreamDecoder : AiStreamDecoder {
    override val framing: AiStreamFraming get() = AiStreamFraming.NDJSON

    private var completed = false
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
        root.getObjectOrNull("message")?.let { messageObj ->
            val thinking = messageObj.getStringOrNull("thinking")
            if (!thinking.isNullOrEmpty()) {
                hasContent = true
                chunks += AiStreamChunk.ThinkingDelta(thinking)
            }
            val content = messageObj.getStringOrNull("content")
            if (!content.isNullOrEmpty()) {
                hasContent = true
                chunks += AiStreamChunk.TextDelta(content)
            }
        }

        if (root.getBooleanOrNull("done") == true && !completed) {
            val input = root.getIntOrNull("prompt_eval_count")
            val output = root.getIntOrNull("eval_count")
            if (input != null || output != null) {
                val usage = AiUsage(
                    inputTokens = input ?: 0,
                    outputTokens = output ?: 0,
                    totalTokens = (input ?: 0) + (output ?: 0),
                )
                lastUsage = usage
                chunks += AiStreamChunk.Usage(usage)
            }
            val reason = mapDoneReason(root.getStringOrNull("done_reason"))
            completed = true
            chunks += AiStreamChunk.Finish(reason = reason, usage = lastUsage)
        }
        return chunks
    }

    override fun onClosed(): List<AiStreamChunk> {
        if (completed || !hasContent) return emptyList()
        completed = true
        return listOf(AiStreamChunk.Finish(reason = AiFinishReason.UNKNOWN, usage = lastUsage))
    }

    private fun mapDoneReason(raw: String?): AiFinishReason {
        return when (raw?.lowercase()) {
            null, "", "stop" -> AiFinishReason.STOP
            "length" -> AiFinishReason.LENGTH
            else -> AiFinishReason.UNKNOWN
        }
    }
}
