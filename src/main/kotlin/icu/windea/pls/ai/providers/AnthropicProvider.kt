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
import icu.windea.pls.ai.providers.dialects.AiModelDialect
import icu.windea.pls.ai.providers.dialects.AiModelDialectSupport
import icu.windea.pls.ai.providers.dialects.ClaudeModelDialect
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
 * Anthropic Messages 协议的无状态实现。
 */
class AnthropicProvider(
    override val defaultTransport: AiHttpTransport = AiHttpTransport.DEFAULT,
    private val dialects: List<AiModelDialect> = defaultDialects,
) : AiProvider {
    override val protocol: AiProtocol get() = AiProtocol.ANTHROPIC

    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    override fun withTransport(transport: AiHttpTransport): AiProvider {
        return if (transport === defaultTransport) this else AnthropicProvider(transport, dialects)
    }

    override fun inferModelDescriptor(
        id: String,
        displayName: String,
        explicitSupportsThinking: Boolean?,
        explicitSupportedLevels: Set<AiThinkingLevel>,
        explicitContextLength: Int?,
        explicitInputModalities: Set<AiModality>,
        explicitOutputModalities: Set<AiModality>,
    ): AiModelDescriptor {
        return AiModelDialectSupport.inferDescriptor(
            id = id,
            displayName = displayName,
            dialects = dialects,
            explicitSupportsThinking = explicitSupportsThinking,
            explicitSupportedLevels = explicitSupportedLevels,
            explicitContextLength = explicitContextLength,
            explicitInputModalities = explicitInputModalities,
            explicitOutputModalities = explicitOutputModalities,
        )
    }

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
            inferModelDescriptor(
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
        val thinkingParams = resolveThinkingParams(modelOptions, baseMaxTokens)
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

    private fun resolveThinkingParams(modelOptions: AiModelOptions, maxTokens: Int): AnthropicThinkingParams {
        val normalizedId = AiModelDialectSupport.normalizeModelId(modelOptions.id)
        val capability = AiModelDialectSupport.resolveThinkingCapability(modelOptions, dialects)
        if (!capability.supportsThinking) {
            return AnthropicThinkingParams(adjustedMaxTokens = maxTokens)
        }

        if (ClaudeModelDialect.DEFAULT.isAdaptive(normalizedId)) {
            val effort = when (modelOptions.thinkingLevel) {
                AiThinkingLevel.AUTO, AiThinkingLevel.NONE, AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> "low"
                AiThinkingLevel.MEDIUM -> "medium"
                AiThinkingLevel.HIGH -> "high"
            }
            return AnthropicThinkingParams(
                thinking = buildJsonObject { put("type", "adaptive") },
                outputConfig = buildJsonObject { put("effort", effort) },
                adjustedMaxTokens = maxTokens,
            )
        }

        return when (modelOptions.thinkingLevel) {
            AiThinkingLevel.AUTO, AiThinkingLevel.NONE -> AnthropicThinkingParams(
                thinking = buildJsonObject { put("type", "disabled") },
                adjustedMaxTokens = maxTokens,
            )
            AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> {
                val budget = 1024
                AnthropicThinkingParams(
                    thinking = buildJsonObject {
                        put("type", "enabled")
                        put("budget_tokens", budget)
                    },
                    adjustedMaxTokens = maxOf(maxTokens, budget + 1024),
                )
            }
            AiThinkingLevel.MEDIUM -> {
                val budget = 4096
                AnthropicThinkingParams(
                    thinking = buildJsonObject {
                        put("type", "enabled")
                        put("budget_tokens", budget)
                    },
                    adjustedMaxTokens = maxOf(maxTokens, budget + 2048),
                )
            }
            AiThinkingLevel.HIGH -> {
                val budget = 8192
                AnthropicThinkingParams(
                    thinking = buildJsonObject {
                        put("type", "enabled")
                        put("budget_tokens", budget)
                    },
                    adjustedMaxTokens = maxOf(maxTokens, budget + 2048),
                )
            }
        }
    }

    override fun createStreamDecoder(): AiStreamDecoder = AnthropicStreamDecoder()

    private data class AnthropicThinkingParams(
        val thinking: JsonObject? = null,
        val outputConfig: JsonObject? = null,
        val adjustedMaxTokens: Int,
    )

    companion object {
        private const val ANTHROPIC_VERSION = "2023-06-01"
        private const val DEFAULT_MAX_TOKENS = 4096
        private val defaultDialects: List<AiModelDialect> = listOf(ClaudeModelDialect.DEFAULT)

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
