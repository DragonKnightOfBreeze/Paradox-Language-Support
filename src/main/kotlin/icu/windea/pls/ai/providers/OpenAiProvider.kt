package icu.windea.pls.ai.providers

import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.providers.AiProviderSupport.arrayOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.buildEndpointUri
import icu.windea.pls.ai.providers.AiProviderSupport.buildMergedJsonBody
import icu.windea.pls.ai.providers.AiProviderSupport.decodeJsonObjectOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.intOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.mergeHeaders
import icu.windea.pls.ai.providers.AiProviderSupport.objectOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.stringListOrNull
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
 * OpenAI Chat Completions 兼容协议的无状态实现。
 */
class OpenAiProvider(
    override val defaultTransport: AiHttpTransport = AiHttpTransport.DEFAULT,
) : AiProvider {
    override val protocol: AiProtocol get() = AiProtocol.OPENAI

    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    override fun buildListModelsRequest(providerOptions: AiProviderOptions): AiPreparedRequest {
        val defaults = buildMap {
            put("Accept", "application/json")
            providerOptions.resolveApiKey()?.let { put("Authorization", "Bearer $it") }
        }
        return AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "models"),
            method = "GET",
            headers = mergeHeaders(defaults, providerOptions.customHeaders),
        )
    }

    override fun parseListModelsResponse(body: String): List<AiModelDescriptor> {
        val root = decodeJsonObjectOrNull(body) ?: return emptyList()
        val data = root.arrayOrNull("data") ?: return emptyList()
        return data.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val displayName = obj.stringOrNull("name")?.takeIf { it.isNotBlank() } ?: id
            val contextLength = obj.intOrNull("context_length")
                ?: obj.intOrNull("max_context_length")
                ?: obj.objectOrNull("top_provider")?.intOrNull("context_length")
            val supportedParams = obj.stringListOrNull("supported_parameters")?.map { it.lowercase() }
            val explicitSupportsThinking = supportedParams?.any {
                it == "reasoning" || it == "reasoning_effort" || it == "include_reasoning"
            }
            val archObj = obj.objectOrNull("architecture")
            val rawInputMods = archObj?.stringListOrNull("input_modalities") ?: obj.stringListOrNull("input_modalities")
            val rawOutputMods = archObj?.stringListOrNull("output_modalities") ?: obj.stringListOrNull("output_modalities")
            AiModelCapabilities.inferDescriptor(
                protocol = protocol,
                id = id,
                displayName = displayName,
                explicitSupportsThinking = explicitSupportsThinking,
                explicitContextLength = contextLength,
                explicitInputModalities = rawInputMods?.let { AiModelCapabilities.normalizeModalities(it) }.orEmpty(),
                explicitOutputModalities = rawOutputMods?.let { AiModelCapabilities.normalizeModalities(it) }.orEmpty(),
            )
        }
    }

    override fun buildChatRequest(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
        request: AiChatRequest,
    ): AiPreparedRequest {
        val defaults = buildMap {
            put("Content-Type", "application/json")
            put("Accept", "text/event-stream")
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
        val thinkingParams = AiModelCapabilities.resolveOpenAiThinking(providerOptions, modelOptions)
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
            put("stream_options", buildJsonObject { put("include_usage", true) })
            if (temperature != null) put("temperature", temperature)
            if (maxTokens != null) put("max_tokens", maxTokens)
            thinkingParams.thinking?.let { put("thinking", it) }
            thinkingParams.reasoningEffort?.let { put("reasoning_effort", it) }
        }
        return AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "chat/completions"),
            method = "POST",
            headers = headers,
            body = body,
        )
    }

    override fun createStreamDecoder(): AiStreamDecoder = OpenAiStreamDecoder()

    companion object {
        @JvmField
        val DEFAULT: OpenAiProvider = OpenAiProvider()
    }
}

/**
 * OpenAI Chat Completions SSE 有状态流解码器。
 */
internal class OpenAiStreamDecoder : AiStreamDecoder {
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

        val root = decodeJsonObjectOrNull(trimmed) ?: return emptyList()
        root["error"]?.let { errorElement ->
            completed = true
            return listOf(AiStreamChunk.Error(AiErrorParser.parseStreamError(errorElement)))
        }

        val chunks = mutableListOf<AiStreamChunk>()
        val choices = root.arrayOrNull("choices")
        val firstChoice = choices?.firstOrNull() as? JsonObject
        if (firstChoice != null) {
            val delta = firstChoice.objectOrNull("delta") ?: firstChoice.objectOrNull("message")
            if (delta != null) {
                val thinking = delta.stringOrNull("reasoning_content")
                    ?: delta.stringOrNull("reasoning")
                    ?: delta.stringOrNull("reasoning_text")
                if (!thinking.isNullOrEmpty()) {
                    hasContent = true
                    chunks += AiStreamChunk.ThinkingDelta(thinking)
                }
                val content = delta.stringOrNull("content")
                if (!content.isNullOrEmpty()) {
                    hasContent = true
                    chunks += AiStreamChunk.TextDelta(content)
                }
            }
            firstChoice.stringOrNull("finish_reason")?.let { rawReason ->
                pendingFinishReason = mapFinishReason(rawReason)
            }
        }

        root.objectOrNull("usage")?.let { usageObj ->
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
        val input = obj.intOrNull("prompt_tokens") ?: obj.intOrNull("input_tokens") ?: 0
        val output = obj.intOrNull("completion_tokens") ?: obj.intOrNull("output_tokens") ?: 0
        val total = obj.intOrNull("total_tokens") ?: (input + output)
        val cached = obj.objectOrNull("prompt_tokens_details")?.intOrNull("cached_tokens") ?: 0
        val reasoning = obj.objectOrNull("completion_tokens_details")?.intOrNull("reasoning_tokens") ?: 0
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
