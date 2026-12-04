package icu.windea.pls.ai.providers.providers

import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.providers.AiModality
import icu.windea.pls.ai.providers.AiModelDescriptor
import icu.windea.pls.ai.providers.AiModelDialect
import icu.windea.pls.ai.providers.AiModelDialectSupport
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiProtocol
import icu.windea.pls.ai.providers.AiProvider
import icu.windea.pls.ai.providers.AiProviderOptions
import icu.windea.pls.ai.providers.AiProviderSupport.buildEndpointUri
import icu.windea.pls.ai.providers.AiProviderSupport.buildMergedJsonBody
import icu.windea.pls.ai.providers.AiProviderSupport.collectSystemPrompt
import icu.windea.pls.ai.providers.AiProviderSupport.mergeHeaders
import icu.windea.pls.ai.providers.AiThinkingLevel
import icu.windea.pls.ai.providers.dialects.ClaudeModelDialect
import icu.windea.pls.ai.transport.AiHttpRequest
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import icu.windea.pls.ai.transport.decoders.AnthropicStreamDecoder
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.getArrayOrNull
import icu.windea.pls.core.data.getBooleanOrNull
import icu.windea.pls.core.data.getIntOrNull
import icu.windea.pls.core.data.getObjectOrNull
import icu.windea.pls.core.data.getStringOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Anthropic Messages 协议的无状态实现。
 *
 * 使用 `x-api-key` 与 `anthropic-version` 请求头，覆盖 `GET /models` 模型发现与 `POST /messages` SSE 流式对话，
 * 并按 Claude 3.7/4.x 预算思考（`thinking: { type: "enabled" | "disabled", budget_tokens }`）与
 * Claude 4.6+ 自适应思考（`thinking: { type: "adaptive" }` + `output_config.effort`）分别下发思考参数。
 *
 * 参考文档：
 * - [Anthropic Messages API](https://docs.anthropic.com/en/api/messages)
 * - [Anthropic Extended Thinking](https://docs.anthropic.com/en/docs/build-with-claude/extended-thinking)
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

    override fun buildListModelsRequest(providerOptions: AiProviderOptions): AiHttpRequest {
        val defaults = buildMap {
            put("Accept", "application/json")
            put("anthropic-version", ANTHROPIC_VERSION)
            providerOptions.resolveApiKey()?.let { put("x-api-key", it) }
        }
        return AiHttpRequest(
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
            val displayName = obj.getStringOrNull("display_name")?.takeIf { it.isNotBlank() } ?: id
            val contextLength = obj.getIntOrNull("max_input_tokens")
                ?: obj.getIntOrNull("context_length")
                ?: obj.getIntOrNull("max_tokens")
            val explicitThinking = obj.getObjectOrNull("capabilities")
                ?.getObjectOrNull("thinking")
                ?.getBooleanOrNull("supported")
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
    ): AiHttpRequest {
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
        return AiHttpRequest(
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
