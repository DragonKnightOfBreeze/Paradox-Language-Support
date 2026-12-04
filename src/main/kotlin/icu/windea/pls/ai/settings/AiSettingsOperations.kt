package icu.windea.pls.ai.settings

import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiException
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.providers.AiModelDescriptor
import icu.windea.pls.ai.providers.AiModelSelector
import icu.windea.pls.ai.providers.AiProtocol
import icu.windea.pls.ai.providers.AiProvider
import icu.windea.pls.ai.providers.AiProviderRegistry
import icu.windea.pls.ai.transport.AiHttpTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.takeWhile

/**
 * 提供商连接测试结果（已完成敏感信息脱敏）。
 *
 * @property success 是否握手成功。
 * @property modelId 实际用于测试的模型 ID（若有）。
 * @property message 脱敏后的状态描述。
 */
data class AiConnectionTestResult(
    val success: Boolean,
    val modelId: String? = null,
    val message: String,
)

/**
 * 面向设置页与弹窗草稿的异步非阻塞 AI 连接测试与模型拉取服务。
 *
 * - 连接测试采用短超时（连接 5s / 读取 15s）与单次请求（不重试）；
 * - 收到首个有效文本或结束事件后立即短路结束流收集，尽量减少 Token 消耗；
 * - 所有异常摘要均经过 [AiCredentialManager.redactSecrets] 脱敏处理。
 */
object AiSettingsOperations {
    private val logger = logger<AiSettingsOperations>()
    private const val TEST_CONNECT_TIMEOUT_MS = 5_000L
    private const val TEST_REQUEST_TIMEOUT_MS = 15_000L

    /**
     * 基于未保存的 [provider] 草稿与可选 [draftApiKey] 异步拉取远端可用模型列表。
     */
    suspend fun fetchModels(
        provider: AiProviderSettings,
        draftApiKey: String? = null,
        transport: AiHttpTransport = AiHttpTransport.DEFAULT,
        providers: Map<AiProtocol, AiProvider> = AiProviderRegistry.entries,
    ): List<AiModelDescriptor> {
        validateBaseUrl(provider.baseUrl)
        val resolvedKey = AiCredentialManager.resolveDraftApiKey(provider, draftApiKey)
        val providerOptions = provider.toOptions(resolvedKey).copy(
            connectTimeoutMs = TEST_CONNECT_TIMEOUT_MS,
            requestTimeoutMs = TEST_REQUEST_TIMEOUT_MS,
            maxRetries = 0,
        )
        return try {
            val models = AiProviderRegistry.get(provider.protocol, providers).listModels(providerOptions, transport)
            logger.debug { "[AI SETTINGS] Fetched ${models.size} model(s) for provider=${provider.id}, protocol=${provider.protocol.name}" }
            models
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val sanitized = sanitizeErrorMessage(e, listOf(resolvedKey, draftApiKey))
            logger.debug { "[AI SETTINGS] Fetch models failed for provider=${provider.id}: $sanitized" }
            throw IllegalStateException(sanitized, e)
        }
    }

    /**
     * 基于未保存的 [provider] 草稿异步执行轻量连接测试。
     *
     * 若未显式提供 [modelId]，先从 [provider] 已启用的模型中选取首个，
     * 若仍为空则尝试在线拉取模型列表并通过 [AiModelSelector] 自动挑选轻量模型；
     * 随后发起极简流式请求，在收到首个有效内容或正常结束标记时立即短路退出。
     */
    suspend fun testConnection(
        provider: AiProviderSettings,
        draftApiKey: String? = null,
        modelId: String? = null,
        transport: AiHttpTransport = AiHttpTransport.DEFAULT,
        providers: Map<AiProtocol, AiProvider> = AiProviderRegistry.entries,
        modelSelector: AiModelSelector = AiModelSelector.DEFAULT,
    ): AiConnectionTestResult {
        if (provider.baseUrl.isBlank()) {
            return AiConnectionTestResult(success = false, message = "Base URL is required")
        }
        val resolvedKey = AiCredentialManager.resolveDraftApiKey(provider, draftApiKey)
        val preset = provider.findPreset()
        val adapter = AiProviderRegistry.get(provider.protocol, providers)
        val requiresApiKey = preset?.requiresApiKey ?: adapter.requiresApiKeyByDefault
        if (requiresApiKey && resolvedKey.isNullOrBlank()) {
            return AiConnectionTestResult(success = false, message = "API key is required")
        }

        val providerOptions = provider.toOptions(resolvedKey).copy(
            connectTimeoutMs = TEST_CONNECT_TIMEOUT_MS,
            requestTimeoutMs = TEST_REQUEST_TIMEOUT_MS,
            maxRetries = 0,
        )

        return try {
            var targetModelId = modelId?.trim()?.takeIf { it.isNotEmpty() }
                ?: provider.models.firstOrNull { it.enabled && it.id.isNotBlank() }?.id
                ?: provider.models.firstOrNull { it.id.isNotBlank() }?.id

            if (targetModelId == null) {
                val remoteModels = adapter.listModels(providerOptions, transport)
                targetModelId = modelSelector.selectFastModel(remoteModels, isAggregator = providerOptions.isAggregator)?.id
                    ?: remoteModels.firstOrNull()?.id
                logger.debug {
                    "[AI SETTINGS] Auto-selected test model=$targetModelId from ${remoteModels.size} fetched model(s) for provider=${provider.id}"
                }
            } else {
                logger.debug { "[AI SETTINGS] Using configured test model=$targetModelId for provider=${provider.id}" }
            }

            if (targetModelId == null) {
                val result = AiConnectionTestResult(
                    success = true,
                    message = "Endpoint reachable, but no model was found or configured",
                )
                logger.debug { "[AI SETTINGS] Test connection outcome for provider=${provider.id}: ${result.message}" }
                return result
            }

            val modelOptions = provider.models.firstOrNull { it.id == targetModelId }?.toOptions()
                ?: AiModelSettings(id = targetModelId).toOptions()
            val chatRequest = AiChatRequest(
                messages = listOf(AiMessage(AiRole.USER, "Reply with OK.")),
                maxTokens = 8,
                temperature = 0.0,
            )

            var receivedValidPacket = false
            adapter.streamChat(providerOptions, modelOptions, chatRequest, transport)
                .takeWhile { chunk ->
                    when (chunk) {
                        is AiStreamChunk.Error -> throw AiException(chunk.error)
                        is AiStreamChunk.TextDelta -> {
                            if (chunk.text.isNotEmpty()) {
                                receivedValidPacket = true
                                false // 收到首个有效文本分片即短路取消流，节省 Token
                            } else {
                                true
                            }
                        }
                        is AiStreamChunk.ThinkingDelta -> {
                            if (chunk.text.isNotEmpty()) {
                                receivedValidPacket = true
                                false
                            } else {
                                true
                            }
                        }
                        is AiStreamChunk.Finish -> {
                            if (chunk.reason == AiFinishReason.ERROR) {
                                throw AiException(AiError.Unknown("Stream finished with ERROR"))
                            }
                            receivedValidPacket = true
                            false
                        }
                        is AiStreamChunk.Usage -> true
                    }
                }
                .collect { }

            val result = if (receivedValidPacket) {
                AiConnectionTestResult(
                    success = true,
                    modelId = targetModelId,
                    message = "Connected successfully ($targetModelId)",
                )
            } else {
                AiConnectionTestResult(
                    success = false,
                    modelId = targetModelId,
                    message = "Stream closed without receiving a valid response ($targetModelId)",
                )
            }
            logger.debug { "[AI SETTINGS] Test connection outcome for provider=${provider.id}: success=${result.success}, model=${result.modelId}, message=${result.message}" }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val sanitized = sanitizeErrorMessage(e, listOf(resolvedKey, draftApiKey))
            logger.debug { "[AI SETTINGS] Test connection failed for provider=${provider.id}, model=${modelId ?: "auto"}: $sanitized" }
            AiConnectionTestResult(
                success = false,
                modelId = modelId,
                message = sanitized,
            )
        }
    }

    private fun validateBaseUrl(baseUrl: String) {
        val trimmed = baseUrl.trim()
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "Base URL must start with http:// or https://"
        }
    }

    fun sanitizeErrorMessage(error: Throwable, secrets: Iterable<String?> = emptyList()): String {
        val raw = error.message?.trim()?.takeIf { it.isNotEmpty() } ?: error::class.java.simpleName
        return AiCredentialManager.redactSecrets(raw, secrets)
    }
}
