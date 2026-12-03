package icu.windea.pls.ai.providers

import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.providers.AiProviderSupport.arrayOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.booleanOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.buildEndpointUri
import icu.windea.pls.ai.providers.AiProviderSupport.buildMergedJsonBody
import icu.windea.pls.ai.providers.AiProviderSupport.decodeJsonObjectOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.intOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.mergeHeaders
import icu.windea.pls.ai.providers.AiProviderSupport.objectOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.stringOrNull
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.ai.transport.AiPreparedRequest
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Ollama 本地原生接口协议的无状态实现。
 */
class OllamaProvider(
    override val defaultTransport: AiHttpTransport = AiHttpTransport.DEFAULT,
) : AiProvider {
    override val protocol: AiProtocol get() = AiProtocol.OLLAMA

    override val framing: AiStreamFraming get() = AiStreamFraming.NDJSON

    override fun buildListModelsRequest(providerOptions: AiProviderOptions): AiPreparedRequest {
        val defaults = buildMap {
            put("Accept", "application/json")
            providerOptions.resolveApiKey()?.let { put("Authorization", "Bearer $it") }
        }
        return AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "api/tags"),
            method = "GET",
            headers = mergeHeaders(defaults, providerOptions.customHeaders),
        )
    }

    override fun parseListModelsResponse(body: String): List<AiModelDescriptor> {
        val root = decodeJsonObjectOrNull(body) ?: return emptyList()
        val models = root.arrayOrNull("models") ?: return emptyList()
        return models.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = (obj.stringOrNull("name") ?: obj.stringOrNull("model"))?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            AiModelDescriptor(id = id, displayName = id)
        }
    }

    override fun buildChatRequest(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
        request: AiChatRequest,
    ): AiPreparedRequest {
        val defaults = buildMap {
            put("Content-Type", "application/json")
            put("Accept", "application/x-ndjson")
            providerOptions.resolveApiKey()?.let { put("Authorization", "Bearer $it") }
        }
        val headers = mergeHeaders(
            defaults,
            providerOptions.customHeaders,
            modelOptions.customHeaders,
            request.customHeaders,
        )
        val temperature = request.temperature ?: modelOptions.temperature
        val maxTokens = request.maxTokens ?: modelOptions.maxTokens
        val body = buildMergedJsonBody(providerOptions.extraBody, modelOptions.extraBody, request.extraBody) {
            put("model", modelOptions.id)
            putJsonArray("messages") {
                request.systemPrompt?.takeIf { it.isNotBlank() }?.let { sys ->
                    addJsonObject {
                        put("role", AiRole.SYSTEM.wireName)
                        put("content", sys)
                    }
                }
                for (message in request.messages) {
                    addJsonObject {
                        put("role", message.role.wireName)
                        put("content", message.content)
                    }
                }
            }
            put("stream", true)
            if (temperature != null || maxTokens != null) {
                put("options", buildJsonObject {
                    if (temperature != null) put("temperature", temperature)
                    if (maxTokens != null) put("num_predict", maxTokens)
                })
            }
        }
        return AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "api/chat"),
            method = "POST",
            headers = headers,
            body = body,
        )
    }

    override fun createStreamDecoder(): AiStreamDecoder = OllamaStreamDecoder()

    companion object {
        @JvmField
        val DEFAULT: OllamaProvider = OllamaProvider()
    }
}

/**
 * Ollama NDJSON 有状态流解码器。
 */
internal class OllamaStreamDecoder : AiStreamDecoder {
    override val framing: AiStreamFraming get() = AiStreamFraming.NDJSON

    private var completed = false
    private var lastUsage: AiUsage? = null
    private var hasContent = false

    override fun decode(data: String, eventType: String?): List<AiStreamChunk> {
        val trimmed = data.trim()
        if (trimmed.isEmpty()) return emptyList()

        val root = decodeJsonObjectOrNull(trimmed) ?: return emptyList()
        root["error"]?.let { errorElement ->
            completed = true
            return listOf(AiStreamChunk.Error(AiErrorParser.parseStreamError(errorElement)))
        }

        val chunks = mutableListOf<AiStreamChunk>()
        root.objectOrNull("message")?.let { messageObj ->
            val thinking = messageObj.stringOrNull("thinking")
            if (!thinking.isNullOrEmpty()) {
                hasContent = true
                chunks += AiStreamChunk.ThinkingDelta(thinking)
            }
            val content = messageObj.stringOrNull("content")
            if (!content.isNullOrEmpty()) {
                hasContent = true
                chunks += AiStreamChunk.TextDelta(content)
            }
        }

        if (root.booleanOrNull("done") == true && !completed) {
            val input = root.intOrNull("prompt_eval_count")
            val output = root.intOrNull("eval_count")
            if (input != null || output != null) {
                val usage = AiUsage(
                    inputTokens = input ?: 0,
                    outputTokens = output ?: 0,
                    totalTokens = (input ?: 0) + (output ?: 0),
                )
                lastUsage = usage
                chunks += AiStreamChunk.Usage(usage)
            }
            val reason = mapDoneReason(root.stringOrNull("done_reason"))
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
