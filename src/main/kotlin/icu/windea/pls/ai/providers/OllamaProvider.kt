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
import icu.windea.pls.ai.providers.AiProviderSupport.stringListOrNull
import icu.windea.pls.ai.providers.AiProviderSupport.stringOrNull
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiHttpCallTelemetry
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.ai.transport.AiPreparedRequest
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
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
            val caps = obj.stringListOrNull("capabilities")?.map { it.lowercase() }
            val explicitThinking = caps?.let { "thinking" in it }
            val modalities = caps?.let { AiModelCapabilities.normalizeModalities(it) }.orEmpty()
            AiModelCapabilities.inferDescriptor(
                protocol = protocol,
                id = id,
                displayName = id,
                explicitSupportsThinking = explicitThinking,
                explicitContextLength = obj.intOrNull("context_length"),
                explicitInputModalities = modalities,
            )
        }
    }

    override suspend fun listModels(
        providerOptions: AiProviderOptions,
        transport: AiHttpTransport,
        onTelemetry: ((AiHttpCallTelemetry) -> Unit)?,
    ): List<AiModelDescriptor> {
        val baseDescriptors = super.listModels(providerOptions, transport, onTelemetry)
        if (baseDescriptors.isEmpty()) return emptyList()
        return baseDescriptors.map { descriptor ->
            probeModelDetails(descriptor, providerOptions, transport) ?: descriptor
        }
    }

    private suspend fun probeModelDetails(
        descriptor: AiModelDescriptor,
        providerOptions: AiProviderOptions,
        transport: AiHttpTransport,
    ): AiModelDescriptor? {
        val defaults = buildMap {
            put("Content-Type", "application/json")
            put("Accept", "application/json")
            providerOptions.resolveApiKey()?.let { put("Authorization", "Bearer $it") }
        }
        val showBody = buildMergedJsonBody(null, null, null) {
            put("model", descriptor.id)
        }
        val showRequest = AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "api/show"),
            method = "POST",
            headers = mergeHeaders(defaults, providerOptions.customHeaders),
            body = showBody,
        )
        val raw = try {
            transport.executeText(
                request = showRequest,
                connectTimeoutMs = providerOptions.connectTimeoutMs,
                requestTimeoutMs = providerOptions.requestTimeoutMs,
                maxRetries = 0,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return null
        }
        val root = decodeJsonObjectOrNull(raw) ?: return null
        return parseShowMetadata(descriptor, root)
    }

    private fun parseShowMetadata(descriptor: AiModelDescriptor, root: JsonObject): AiModelDescriptor {
        val caps = root.stringListOrNull("capabilities")?.map { it.lowercase() }
        val explicitThinking = caps?.let { "thinking" in it }
        val inputModalities = caps?.let { AiModelCapabilities.normalizeModalities(it) } ?: descriptor.inputModalities
        val contextLength = root.objectOrNull("model_info")?.entries?.firstNotNullOfOrNull { (key, value) ->
            if (key.endsWith(".context_length")) (value as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 } else null
        } ?: descriptor.contextLength
        val thinkingLevels = root.objectOrNull("thinking")?.stringListOrNull("values")
            ?.mapNotNullTo(linkedSetOf()) { rawLevel ->
                when (rawLevel.lowercase()) {
                    "low" -> AiThinkingLevel.LOW
                    "medium" -> AiThinkingLevel.MEDIUM
                    "high" -> AiThinkingLevel.HIGH
                    else -> null
                }
            }
            .orEmpty()
        return AiModelCapabilities.inferDescriptor(
            protocol = protocol,
            id = descriptor.id,
            displayName = descriptor.displayName,
            explicitSupportsThinking = explicitThinking,
            explicitSupportedLevels = thinkingLevels,
            explicitContextLength = contextLength,
            explicitInputModalities = inputModalities,
            explicitOutputModalities = descriptor.outputModalities,
        )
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
        val thinkValue = AiModelCapabilities.resolveOllamaThinkValue(modelOptions)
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
            if (thinkValue != null) put("think", thinkValue)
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
