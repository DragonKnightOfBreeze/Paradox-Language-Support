package icu.windea.pls.ai.providers

import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.providers.AiProviderSupport.buildEndpointUri
import icu.windea.pls.ai.providers.AiProviderSupport.buildMergedJsonBody
import icu.windea.pls.ai.providers.AiProviderSupport.mergeHeaders
import icu.windea.pls.ai.providers.dialects.AiModelDialect
import icu.windea.pls.ai.providers.dialects.AiModelDialectSupport
import icu.windea.pls.ai.providers.dialects.DeepSeekModelDialect
import icu.windea.pls.ai.providers.dialects.OpenAiModelDialect
import icu.windea.pls.ai.providers.dialects.QwenModelDialect
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiHttpCallTelemetry
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.ai.transport.AiPreparedRequest
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.getArrayOrNull
import icu.windea.pls.core.data.getBooleanOrNull
import icu.windea.pls.core.data.getIntOrNull
import icu.windea.pls.core.data.getObjectOrNull
import icu.windea.pls.core.data.getStringListOrNull
import icu.windea.pls.core.data.getStringOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Ollama 本地原生接口协议的无状态实现。
 *
 * 默认无需 API Key，覆盖 `GET /api/tags` 模型列表、`POST /api/show` 能力与上下文窗口探测
 * 及 `POST /api/chat` NDJSON 流式对话，并根据模型是否声明 `thinking` 能力与思考等级下发布尔或字符串形态的 `think` 字段。
 *
 * 参考文档：
 * - [Ollama API Docs](https://ollama.com/docs)
 * - [Ollama Thinking Capability](https://ollama.com/docs/capabilities/thinking)
 */
class OllamaProvider(
    override val defaultTransport: AiHttpTransport = AiHttpTransport.DEFAULT,
    private val dialects: List<AiModelDialect> = defaultDialects,
) : AiProvider {
    override val protocol: AiProtocol get() = AiProtocol.OLLAMA

    override val framing: AiStreamFraming get() = AiStreamFraming.NDJSON

    override val requiresApiKeyByDefault: Boolean get() = false

    override fun withTransport(transport: AiHttpTransport): AiProvider {
        return if (transport === defaultTransport) this else OllamaProvider(transport, dialects)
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
            providerOptions.resolveApiKey()?.let { put("Authorization", "Bearer $it") }
        }
        return AiPreparedRequest(
            uri = buildEndpointUri(providerOptions.baseUrl, "api/tags"),
            method = "GET",
            headers = mergeHeaders(defaults, providerOptions.customHeaders),
        )
    }

    override fun parseListModelsResponse(body: String): List<AiModelDescriptor> {
        val root = JsonService.readObjectOrNull(body) ?: return emptyList()
        val models = root.getArrayOrNull("models") ?: return emptyList()
        return models.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = (obj.getStringOrNull("name") ?: obj.getStringOrNull("model"))?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val caps = obj.getStringListOrNull("capabilities")?.map { it.lowercase() }
            val explicitThinking = caps?.let { "thinking" in it }
            val modalities = caps?.let { AiModelDialectSupport.normalizeModalities(it) }.orEmpty()
            inferModelDescriptor(
                id = id,
                displayName = id,
                explicitSupportsThinking = explicitThinking,
                explicitContextLength = obj.getIntOrNull("context_length"),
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
        val root = JsonService.readObjectOrNull(raw) ?: return null
        return parseShowMetadata(descriptor, root)
    }

    private fun parseShowMetadata(descriptor: AiModelDescriptor, root: JsonObject): AiModelDescriptor {
        val caps = root.getStringListOrNull("capabilities")?.map { it.lowercase() }
        val explicitThinking = caps?.let { "thinking" in it }
        val inputModalities = caps?.let { AiModelDialectSupport.normalizeModalities(it) } ?: descriptor.inputModalities
        val contextLength = root.getObjectOrNull("model_info")?.entries?.firstNotNullOfOrNull { (key, value) ->
            if (key.endsWith(".context_length")) (value as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 } else null
        } ?: descriptor.contextLength
        val thinkingLevels = root.getObjectOrNull("thinking")?.getStringListOrNull("values")
            ?.mapNotNullTo(linkedSetOf()) { rawLevel ->
                when (rawLevel.lowercase()) {
                    "low" -> AiThinkingLevel.LOW
                    "medium" -> AiThinkingLevel.MEDIUM
                    "high" -> AiThinkingLevel.HIGH
                    else -> null
                }
            }
            .orEmpty()
        return inferModelDescriptor(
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
        val thinkValue = resolveThinkValue(modelOptions)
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

    private fun resolveThinkValue(modelOptions: AiModelOptions): JsonElement? {
        val normalizedId = AiModelDialectSupport.normalizeModelId(modelOptions.id)
        val capability = AiModelDialectSupport.resolveThinkingCapability(modelOptions, dialects)
        if (!capability.supportsThinking) return null

        val isStringLevelModel = normalizedId.startsWith("gpt-oss") ||
            (AiThinkingLevel.NONE !in modelOptions.supportedThinkingLevels &&
                AiThinkingLevel.MEDIUM in modelOptions.supportedThinkingLevels &&
                AiThinkingLevel.LOW in modelOptions.supportedThinkingLevels)

        if (isStringLevelModel) {
            val chosen = when (modelOptions.thinkingLevel) {
                AiThinkingLevel.AUTO, AiThinkingLevel.NONE, AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> "low"
                AiThinkingLevel.MEDIUM -> "medium"
                AiThinkingLevel.HIGH -> "high"
            }
            return JsonPrimitive(chosen)
        }

        val enabled = when (modelOptions.thinkingLevel) {
            AiThinkingLevel.AUTO, AiThinkingLevel.NONE -> false
            AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH -> true
        }
        return JsonPrimitive(enabled)
    }

    override fun createStreamDecoder(): AiStreamDecoder = OllamaStreamDecoder()

    companion object {
        private val defaultDialects: List<AiModelDialect> = listOf(
            DeepSeekModelDialect.DEFAULT,
            QwenModelDialect.DEFAULT,
            OpenAiModelDialect.DEFAULT,
        )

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
