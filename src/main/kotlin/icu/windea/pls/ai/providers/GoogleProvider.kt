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
import icu.windea.pls.ai.providers.dialects.GeminiModelDialect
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
 * Google Gemini 原生协议的无状态实现。
 */
class GoogleProvider(
    override val defaultTransport: AiHttpTransport = AiHttpTransport.DEFAULT,
    private val dialects: List<AiModelDialect> = defaultDialects,
) : AiProvider {
    override val protocol: AiProtocol get() = AiProtocol.GOOGLE

    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    override fun withTransport(transport: AiHttpTransport): AiProvider {
        return if (transport === defaultTransport) this else GoogleProvider(transport, dialects)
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
            providerOptions.resolveApiKey()?.let { put("x-goog-api-key", it) }
        }
        return AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "models"),
            method = "GET",
            headers = mergeHeaders(defaults, providerOptions.customHeaders),
        )
    }

    override fun parseListModelsResponse(body: String): List<AiModelDescriptor> {
        val root = decodeJsonObjectOrNull(body) ?: return emptyList()
        val models = root.arrayOrNull("models") ?: return emptyList()
        return models.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val rawName = obj.stringOrNull("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val id = rawName.removePrefix("models/")
            val displayName = obj.stringOrNull("displayName")?.takeIf { it.isNotBlank() } ?: id
            inferModelDescriptor(
                id = id,
                displayName = displayName,
                explicitSupportsThinking = obj.booleanOrNull("thinking"),
                explicitContextLength = obj.intOrNull("inputTokenLimit"),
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
            providerOptions.resolveApiKey()?.let { put("x-goog-api-key", it) }
        }
        val headers = mergeHeaders(
            defaults,
            providerOptions.customHeaders,
            modelOptions.customHeaders,
            request.customHeaders,
        )
        val systemPrompt = collectSystemPrompt(request)
        val temperature = request.temperature ?: modelOptions.temperature
        val maxTokens = request.maxTokens ?: modelOptions.maxTokens
        val modelId = modelOptions.id.removePrefix("models/")
        val thinkingConfig = resolveThinkingConfig(modelOptions)
        val body = buildMergedJsonBody(providerOptions.extraBody, modelOptions.extraBody, request.extraBody) {
            if (systemPrompt != null) {
                put("systemInstruction", buildJsonObject {
                    putJsonArray("parts") {
                        addJsonObject { put("text", systemPrompt) }
                    }
                })
            }
            putJsonArray("contents") {
                for (message in request.messages) {
                    if (message.role == AiRole.SYSTEM) continue
                    val role = when (message.role) {
                        AiRole.ASSISTANT -> "model"
                        AiRole.USER -> "user"
                    }
                    addJsonObject {
                        put("role", role)
                        putJsonArray("parts") {
                            addJsonObject { put("text", message.content) }
                        }
                    }
                }
            }
            if (temperature != null || maxTokens != null || thinkingConfig != null) {
                put("generationConfig", buildJsonObject {
                    if (temperature != null) put("temperature", temperature)
                    if (maxTokens != null) put("maxOutputTokens", maxTokens)
                    if (thinkingConfig != null) put("thinkingConfig", thinkingConfig)
                })
            }
        }
        return AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "models/$modelId:streamGenerateContent?alt=sse"),
            method = "POST",
            headers = headers,
            body = body,
        )
    }

    private fun resolveThinkingConfig(modelOptions: AiModelOptions): JsonObject? {
        val normalizedId = AiModelDialectSupport.normalizeModelId(modelOptions.id)
        val generationMatch = GeminiModelDialect.DEFAULT.matchGeneration(normalizedId)
        if (generationMatch != null) {
            val major = generationMatch.groupValues[1].toIntOrNull() ?: 3
            val minor = generationMatch.groupValues[2].toIntOrNull() ?: 0
            val isPro = normalizedId.contains("pro")
            val requiresLowMinimum = major >= 4 || (major == 3 && minor >= 7) || isPro
            val supported = if (requiresLowMinimum) {
                setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            } else {
                setOf(AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            }
            val chosen = when (modelOptions.thinkingLevel) {
                AiThinkingLevel.AUTO, AiThinkingLevel.NONE, AiThinkingLevel.MINIMAL -> {
                    if (requiresLowMinimum) AiThinkingLevel.LOW else AiThinkingLevel.MINIMAL
                }
                else -> AiModelDialectSupport.clampThinkingLevel(modelOptions.thinkingLevel, supported)
            }
            return buildJsonObject {
                put("thinkingLevel", chosen.name.lowercase())
            }
        }

        if (normalizedId.startsWith("gemini-2.5")) {
            val isPro = normalizedId.contains("pro")
            val budget = when (modelOptions.thinkingLevel) {
                AiThinkingLevel.AUTO, AiThinkingLevel.NONE -> if (isPro) 128 else 0
                AiThinkingLevel.MINIMAL -> if (isPro) 128 else 256
                AiThinkingLevel.LOW -> 1024
                AiThinkingLevel.MEDIUM -> 4096
                AiThinkingLevel.HIGH -> 8192
            }
            return buildJsonObject {
                put("thinkingBudget", budget)
            }
        }

        val capability = AiModelDialectSupport.resolveThinkingCapability(modelOptions, dialects)
        if (!capability.supportsThinking) return null

        val chosen = if (modelOptions.thinkingLevel == AiThinkingLevel.AUTO) {
            AiModelDialectSupport.lowestNonAutoLevel(capability.supportedLevels, allowNone = false)
        } else {
            AiModelDialectSupport.clampThinkingLevel(
                modelOptions.thinkingLevel,
                capability.supportedLevels.ifEmpty { setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH) },
            )
        }
        val wireLevel = if (chosen == AiThinkingLevel.NONE) AiThinkingLevel.MINIMAL else chosen
        return buildJsonObject {
            put("thinkingLevel", wireLevel.name.lowercase())
        }
    }

    override fun createStreamDecoder(): AiStreamDecoder = GoogleStreamDecoder()

    companion object {
        private val defaultDialects: List<AiModelDialect> = listOf(GeminiModelDialect.DEFAULT)

        @JvmField
        val DEFAULT: GoogleProvider = GoogleProvider()
    }
}

/**
 * Google Gemini SSE 有状态流解码器。
 */
internal class GoogleStreamDecoder : AiStreamDecoder {
    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    private var completed = false
    private var pendingFinishReason: AiFinishReason? = null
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
        val firstCandidate = root.arrayOrNull("candidates")?.firstOrNull() as? JsonObject
        if (firstCandidate != null) {
            val parts = firstCandidate.objectOrNull("content")?.arrayOrNull("parts")
            if (parts != null) {
                for (partElement in parts) {
                    val part = partElement as? JsonObject ?: continue
                    val text = part.stringOrNull("text")
                    if (text.isNullOrEmpty()) continue
                    hasContent = true
                    if (part.booleanOrNull("thought") == true) {
                        chunks += AiStreamChunk.ThinkingDelta(text)
                    } else {
                        chunks += AiStreamChunk.TextDelta(text)
                    }
                }
            }
            firstCandidate.stringOrNull("finishReason")?.let { reason ->
                pendingFinishReason = mapFinishReason(reason)
            }
        }

        root.objectOrNull("usageMetadata")?.let { usageObj ->
            val input = usageObj.intOrNull("promptTokenCount") ?: 0
            val output = usageObj.intOrNull("candidatesTokenCount") ?: 0
            val total = usageObj.intOrNull("totalTokenCount") ?: (input + output)
            val cached = usageObj.intOrNull("cachedContentTokenCount") ?: 0
            val reasoning = usageObj.intOrNull("thoughtsTokenCount") ?: 0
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
