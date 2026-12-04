package icu.windea.pls.ai.providers

import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.transport.AiHttpCallTelemetry
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.ai.transport.AiPreparedRequest
import icu.windea.pls.ai.transport.AiStreamDecoder
import icu.windea.pls.ai.transport.AiStreamFraming
import icu.windea.pls.core.data.JsonOptions
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.deepMerge
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import java.net.URI

/**
 * 无状态 AI 协议适配器契约。
 *
 * 实现类自身不保存配置或可变状态，所有认证、端点、参数与请求上下文均由调用方按次传入；
 * 同一协议家族内共享端点规则、请求头构造、响应解析与流解码器工厂，并通过可注入方言处理特定模型的微调差异。
 *
 * @see AiProtocol
 * @see AiProviders
 * @see AiModelDialect
 */
interface AiProvider {
    val protocol: AiProtocol

    val framing: AiStreamFraming

    val defaultTransport: AiHttpTransport get() = AiHttpTransport.DEFAULT

    /** 该协议在未指定预设时默认是否必须提供 API Key。 */
    val requiresApiKeyByDefault: Boolean get() = true

    /** 返回使用指定 [transport] 的协议适配器实例；若与 [defaultTransport] 相同则返回自身。 */
    fun withTransport(transport: AiHttpTransport): AiProvider

    /** 构造拉取模型列表的 HTTP 请求描述。 */
    fun buildListModelsRequest(providerOptions: AiProviderOptions): AiPreparedRequest

    /** 解析模型列表接口返回的响应文本。 */
    fun parseListModelsResponse(body: String): List<AiModelDescriptor>

    /** 按协议默认方言或规则推断给定模型 ID 的能力描述符。 */
    fun inferModelDescriptor(
        id: String,
        displayName: String = id,
        explicitSupportsThinking: Boolean? = null,
        explicitSupportedLevels: Set<AiThinkingLevel> = emptySet(),
        explicitContextLength: Int? = null,
        explicitInputModalities: Set<AiModality> = emptySet(),
        explicitOutputModalities: Set<AiModality> = emptySet(),
    ): AiModelDescriptor

    /** 构造流式对话请求的 HTTP 请求描述。 */
    fun buildChatRequest(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
        request: AiChatRequest,
    ): AiPreparedRequest

    /** 创建与当前协议匹配的全新有状态流解码器实例。 */
    fun createStreamDecoder(): AiStreamDecoder

    /** 异步拉取可用模型列表。 */
    suspend fun listModels(
        providerOptions: AiProviderOptions,
        transport: AiHttpTransport = defaultTransport,
        onTelemetry: ((AiHttpCallTelemetry) -> Unit)? = null,
    ): List<AiModelDescriptor> {
        providerLogger.debug {
            "[AI PROVIDER] listModels protocol=${protocol.name}, provider=${providerOptions.id}"
        }
        val prepared = buildListModelsRequest(providerOptions)
        val body = transport.executeText(
            request = prepared,
            connectTimeoutMs = providerOptions.connectTimeoutMs,
            requestTimeoutMs = providerOptions.requestTimeoutMs,
            maxRetries = providerOptions.maxRetries,
            onTelemetry = onTelemetry,
        )
        return parseListModelsResponse(body)
    }

    /** 发起流式对话并返回协议中立的 [AiStreamChunk] 流。 */
    fun streamChat(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
        request: AiChatRequest,
        transport: AiHttpTransport = defaultTransport,
        onTelemetry: ((AiHttpCallTelemetry) -> Unit)? = null,
    ): Flow<AiStreamChunk> {
        providerLogger.debug {
            "[AI PROVIDER] streamChat protocol=${protocol.name}, provider=${providerOptions.id}, model=${modelOptions.id}"
        }
        val prepared = buildChatRequest(providerOptions, modelOptions, request)
        return transport.stream(
            request = prepared,
            framing = framing,
            decoderFactory = ::createStreamDecoder,
            connectTimeoutMs = providerOptions.connectTimeoutMs,
            requestTimeoutMs = providerOptions.requestTimeoutMs,
            maxRetries = providerOptions.maxRetries,
            onTelemetry = onTelemetry,
        )
    }
}

private val providerLogger = logger<AiProvider>()

internal object AiProviderSupport {
    private val compactJsonOptions = JsonOptions(
        prettyPrint = false,
        prettyPrintIndent = "    ",
        encodeDefaults = true,
        explicitNulls = false,
    )

    fun buildEndpointUri(baseUrl: String, relativePath: String): URI {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanPath = relativePath.trimStart('/')
        return URI.create("$cleanBase/$cleanPath")
    }

    fun mergeHeaders(
        defaults: Map<String, String>,
        vararg overrides: Map<String, String>,
    ): Map<String, String> {
        val result = linkedMapOf<String, String>()
        putHeaders(result, defaults)
        for (override in overrides) {
            putHeaders(result, override)
        }
        return result
    }

    private fun putHeaders(target: MutableMap<String, String>, source: Map<String, String>) {
        for ((k, v) in source) {
            val key = k.trim()
            if (key.isEmpty()) continue
            // 按大小写无关替换同名 header，避免重复发送冲突请求头
            val existingKey = target.keys.firstOrNull { it.equals(key, ignoreCase = true) }
            if (existingKey != null && existingKey != key) {
                target.remove(existingKey)
            }
            target[key] = v
        }
    }

    fun buildMergedJsonBody(
        providerExtra: JsonObject?,
        modelExtra: JsonObject?,
        requestExtra: JsonObject?,
        builderAction: JsonObjectBuilder.() -> Unit,
    ): String {
        var merged = buildJsonObject(builderAction)
        for (extra in listOf(providerExtra, modelExtra, requestExtra)) {
            if (!extra.isNullOrEmpty()) {
                merged = merged.deepMerge(extra)
            }
        }
        return JsonService.write(merged, compactJsonOptions)
    }

    fun collectSystemPrompt(request: AiChatRequest): String? {
        val parts = buildList {
            request.systemPrompt?.takeIf { it.isNotBlank() }?.let { add(it) }
            for (msg in request.messages) {
                if (msg.role == AiRole.SYSTEM && msg.content.isNotBlank()) {
                    add(msg.content)
                }
            }
        }
        return if (parts.isEmpty()) null else parts.joinToString("\n\n")
    }
}
