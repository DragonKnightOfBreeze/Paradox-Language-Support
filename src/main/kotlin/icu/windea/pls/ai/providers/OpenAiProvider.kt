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
import icu.windea.pls.ai.providers.dialects.AiOpenAiThinkingRequestParams
import icu.windea.pls.ai.providers.dialects.ClaudeModelDialect
import icu.windea.pls.ai.providers.dialects.DeepSeekModelDialect
import icu.windea.pls.ai.providers.dialects.GeminiModelDialect
import icu.windea.pls.ai.providers.dialects.OpenAiModelDialect
import icu.windea.pls.ai.providers.dialects.QwenModelDialect
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.ai.transport.AiPreparedRequest
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.getArrayOrNull
import icu.windea.pls.core.data.getIntOrNull
import icu.windea.pls.core.data.getObjectOrNull
import icu.windea.pls.core.data.getStringListOrNull
import icu.windea.pls.core.data.getStringOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * OpenAI Chat Completions 兼容协议的无状态实现。
 *
 * 覆盖 `GET /models` 模型发现、`POST /chat/completions` 流式 SSE 对话、鉴权头组装与多厂商方言思考参数映射
 * （如 OpenAI `reasoning_effort`、DeepSeek 混合/纯推理 `thinking`、OpenRouter `reasoning` 等）。
 *
 * 参考文档：
 * - [OpenAI Chat Completions API](https://platform.openai.com/docs/api-reference/chat)
 * - [OpenAI Reasoning Models](https://platform.openai.com/docs/guides/reasoning)
 * - [DeepSeek API Docs](https://api-docs.deepseek.com/)
 * - [OpenRouter Reasoning Docs](https://openrouter.ai/docs/features/reasoning)
 */
class OpenAiProvider(
    override val defaultTransport: AiHttpTransport = AiHttpTransport.DEFAULT,
    private val dialects: List<AiModelDialect> = defaultDialects,
) : AiProvider {
    override val protocol: AiProtocol get() = AiProtocol.OPENAI

    override val framing: AiStreamFraming get() = AiStreamFraming.SSE

    override fun withTransport(transport: AiHttpTransport): AiProvider {
        return if (transport === defaultTransport) this else OpenAiProvider(transport, dialects)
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
            uri = buildEndpointUri(providerOptions.baseUrl, "models"),
            method = "GET",
            headers = mergeHeaders(defaults, providerOptions.customHeaders),
        )
    }

    override fun parseListModelsResponse(body: String): List<AiModelDescriptor> {
        val root = JsonService.readObjectOrNull(body) ?: return emptyList()
        val data = root.getArrayOrNull("data") ?: return emptyList()
        return data.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.getStringOrNull("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val displayName = obj.getStringOrNull("name")?.takeIf { it.isNotBlank() } ?: id
            val contextLength = obj.getIntOrNull("context_length")
                ?: obj.getIntOrNull("max_context_length")
                ?: obj.getObjectOrNull("top_provider")?.getIntOrNull("context_length")
            val supportedParams = obj.getStringListOrNull("supported_parameters")?.map { it.lowercase() }
            val explicitSupportsThinking = supportedParams?.any {
                it == "reasoning" || it == "reasoning_effort" || it == "include_reasoning"
            }
            val archObj = obj.getObjectOrNull("architecture")
            val rawInputMods = archObj?.getStringListOrNull("input_modalities") ?: obj.getStringListOrNull("input_modalities")
            val rawOutputMods = archObj?.getStringListOrNull("output_modalities") ?: obj.getStringListOrNull("output_modalities")
            inferModelDescriptor(
                id = id,
                displayName = displayName,
                explicitSupportsThinking = explicitSupportsThinking,
                explicitContextLength = contextLength,
                explicitInputModalities = rawInputMods?.let { AiModelDialectSupport.normalizeModalities(it) }.orEmpty(),
                explicitOutputModalities = rawOutputMods?.let { AiModelDialectSupport.normalizeModalities(it) }.orEmpty(),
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
        val thinkingParams = resolveThinkingParams(providerOptions, modelOptions)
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

    private fun resolveThinkingParams(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
    ): AiOpenAiThinkingRequestParams {
        val host = AiModelDialectSupport.extractHost(providerOptions.baseUrl)
        val normalizedId = AiModelDialectSupport.normalizeModelId(modelOptions.id)
        val capability = AiModelDialectSupport.resolveThinkingCapability(modelOptions, dialects)
        val matchedDialect = dialects.firstOrNull { it.matches(normalizedId, host) }
        matchedDialect?.buildOpenAiThinkingParams(
            providerOptions = providerOptions,
            modelOptions = modelOptions,
            effectiveSupportsThinking = capability.supportsThinking,
            effectiveSupportedLevels = capability.supportedLevels,
        )?.let { return it }

        val isOfficialOpenAi = host == "openai.com" || host.endsWith(".openai.com")
        val isOpenRouter = host == "openrouter.ai" || host.endsWith(".openrouter.ai")
        if (modelOptions.thinkingLevel == AiThinkingLevel.AUTO) {
            // 仅对明确接受 OpenAI `reasoning_effort` 的渠道与模型下发保守最低等级，绝不对未知兼容端点猜测注入
            if (!(isOfficialOpenAi || isOpenRouter)) return AiOpenAiThinkingRequestParams()
            if (!capability.supportsThinking) return AiOpenAiThinkingRequestParams()
            val chosen = if (AiThinkingLevel.NONE in capability.supportedLevels) {
                AiThinkingLevel.NONE
            } else if (AiThinkingLevel.MEDIUM in capability.supportedLevels && AiThinkingLevel.LOW !in capability.supportedLevels) {
                AiThinkingLevel.MEDIUM
            } else {
                AiThinkingLevel.LOW
            }
            return AiOpenAiThinkingRequestParams(reasoningEffort = chosen.name.lowercase())
        }

        if (!capability.supportsThinking) return AiOpenAiThinkingRequestParams()

        val chosen = AiModelDialectSupport.clampThinkingLevel(
            modelOptions.thinkingLevel,
            capability.supportedLevels.ifEmpty { setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH) },
        )
        return AiOpenAiThinkingRequestParams(reasoningEffort = chosen.name.lowercase())
    }

    override fun createStreamDecoder(): AiStreamDecoder = OpenAiStreamDecoder()

    companion object {
        private val defaultDialects: List<AiModelDialect> = listOf(
            DeepSeekModelDialect.DEFAULT,
            OpenAiModelDialect.DEFAULT,
            ClaudeModelDialect.DEFAULT,
            GeminiModelDialect.DEFAULT,
            QwenModelDialect.DEFAULT,
        )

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
