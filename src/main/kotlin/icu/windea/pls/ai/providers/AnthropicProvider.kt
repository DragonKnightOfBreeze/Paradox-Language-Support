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
import icu.windea.pls.ai.providers.AiProviderSupport.collectSystemPrompt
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
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Anthropic Messages 协议的无状态实现。
 */
class AnthropicProvider(
    override val defaultTransport: AiHttpTransport = AiHttpTransport.DEFAULT,
) : AiProvider {
    override val protocol: AiProtocol get() = AiProtocol.ANTHROPIC

    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    override fun buildListModelsRequest(providerOptions: AiProviderOptions): AiPreparedRequest {
        val defaults = buildMap {
            put("Accept", "application/json")
            put("anthropic-version", ANTHROPIC_VERSION)
            providerOptions.resolveApiKey()?.let { put("x-api-key", it) }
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
            val displayName = obj.stringOrNull("display_name")?.takeIf { it.isNotBlank() } ?: id
            val contextLength = obj.intOrNull("max_input_tokens")
                ?: obj.intOrNull("context_length")
                ?: obj.intOrNull("max_tokens")
            val explicitThinking = obj.objectOrNull("capabilities")
                ?.objectOrNull("thinking")
                ?.booleanOrNull("supported")
            AiModelCapabilities.inferDescriptor(
                protocol = protocol,
                id = id,
                displayName = displayName,
                explicitSupportsThinking = explicitThinking,
                explicitContextLength = contextLength,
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
            put("anthropic-version", ANTHROPIC_VERSION)
            providerOptions.resolveApiKey()?.let { put("x-api-key", it) }
        }
        val headers = mergeHeaders(
            defaults,
            providerOptions.customHeaders,
            modelOptions.customHeaders,
            request.customHeaders,
        )
        val systemPrompt = collectSystemPrompt(request)
        val temperature = request.temperature ?: modelOptions.temperature
        val baseMaxTokens = request.maxTokens ?: modelOptions.maxTokens ?: DEFAULT_MAX_TOKENS
        val thinkingParams = AiModelCapabilities.resolveAnthropicThinking(modelOptions, baseMaxTokens)
        val body = buildMergedJsonBody(providerOptions.extraBody, modelOptions.extraBody, request.extraBody) {
            put("model", modelOptions.id)
            put("max_tokens", thinkingParams.adjustedMaxTokens)
            if (systemPrompt != null) put("system", systemPrompt)
            putJsonArray("messages") {
                for (message in request.messages) {
                    if (message.role == AiRole.SYSTEM) continue
                    addJsonObject {
                        put("role", message.role.wireName)
                        put("content", message.content)
                    }
                }
            }
            put("stream", true)
            if (temperature != null) put("temperature", temperature)
            thinkingParams.thinking?.let { put("thinking", it) }
            thinkingParams.outputConfig?.let { put("output_config", it) }
        }
        return AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "messages"),
            method = "POST",
            headers = headers,
            body = body,
        )
    }

    override fun createStreamDecoder(): AiStreamDecoder = AnthropicStreamDecoder()

    companion object {
        private const val ANTHROPIC_VERSION = "2023-06-01"
        private const val DEFAULT_MAX_TOKENS = 4096

        @JvmField
        val DEFAULT: AnthropicProvider = AnthropicProvider()
    }
}

/**
 * Anthropic Messages SSE 有状态流解码器。
 */
internal class AnthropicStreamDecoder : AiStreamDecoder {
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

        val root = decodeJsonObjectOrNull(trimmed) ?: return emptyList()
        val type = eventType ?: root.stringOrNull("type")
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
        val usageObj = root.objectOrNull("message")?.objectOrNull("usage") ?: return emptyList()
        inputTokens = usageObj.intOrNull("input_tokens") ?: inputTokens
        cachedInputTokens = usageObj.intOrNull("cache_read_input_tokens") ?: cachedInputTokens
        outputTokens = usageObj.intOrNull("output_tokens") ?: outputTokens
        return emptyList()
    }

    private fun handleContentDelta(root: JsonObject): List<AiStreamChunk> {
        val delta = root.objectOrNull("delta") ?: return emptyList()
        return when (delta.stringOrNull("type")) {
            "text_delta" -> {
                val text = delta.stringOrNull("text")
                if (text.isNullOrEmpty()) emptyList() else {
                    hasContent = true
                    listOf(AiStreamChunk.TextDelta(text))
                }
            }
            "thinking_delta" -> {
                val thinking = delta.stringOrNull("thinking")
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
        root.objectOrNull("delta")?.stringOrNull("stop_reason")?.let { stopReason ->
            pendingFinishReason = mapStopReason(stopReason)
        }
        root.objectOrNull("usage")?.let { usageObj ->
            val inTokens = usageObj.intOrNull("input_tokens") ?: inputTokens
            val outTokens = usageObj.intOrNull("output_tokens") ?: outputTokens
            val cached = usageObj.intOrNull("cache_read_input_tokens") ?: cachedInputTokens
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
