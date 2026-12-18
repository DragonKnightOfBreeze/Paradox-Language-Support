package icu.windea.pls.ai.settings

import com.sun.net.httpserver.HttpServer
import icu.windea.pls.ai.audit.AiAuditOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.provider.AiModality
import icu.windea.pls.ai.provider.AiModelDescriptor
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiThinkingLevel
import icu.windea.pls.ai.provider.presets.AiProviderPresets
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.core.data.JsonOptions
import icu.windea.pls.core.data.JsonService
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/**
 * [AiSettings] 状态模型序列化、选项投影、[AiCredentialManager] 脱敏/环境变量解析及 [AiSettingsOperations] 离线单测。
 *
 * @see AiSettings
 * @see AiCredentialManager
 * @see AiSettingsOperations
 */
@RunWith(JUnit4::class)
class AiSettingsTest {
    // region Defaults & Serialization

    @Test
    fun defaultState_disablesAiByDefaultAndEnablesContextOptions() {
        val state = AiSettings()
        Assert.assertFalse(state.enabled)
        Assert.assertNull(state.defaultProviderId)
        Assert.assertNull(state.defaultModelId)
        Assert.assertTrue(state.providers.isEmpty())
        Assert.assertNull(state.resolveSelection())

        Assert.assertTrue(state.features.enableLocalisationTranslation)
        Assert.assertTrue(state.features.enableLocalisationPolishing)
        Assert.assertEquals("", state.features.extraInstructions)

        Assert.assertTrue(state.context.enabled)
        Assert.assertTrue(state.context.includeMetadata)
        Assert.assertTrue(state.context.includeKeyNamespaceHints)
        Assert.assertTrue(state.context.includeNeighborEntries)
        Assert.assertTrue(state.context.includeOtherLocaleReferences)
        Assert.assertTrue(state.context.includeRichTextSyntaxNotes)
        Assert.assertTrue(state.context.includeSyntheticMemory)
        Assert.assertTrue(state.context.includeParameterResolutions)
        Assert.assertTrue(state.context.includeConceptResolutions)
        Assert.assertEquals(2, state.context.maxResolutionDepth)
        Assert.assertEquals(8, state.context.maxResolvedReferences)
        Assert.assertTrue(state.context.preferPreferredLocaleForReferences)
        Assert.assertEquals(LocalisationAiContextOptions.DEFAULT, state.context.toOptions())
        Assert.assertFalse(state.behavior.enableAudit)

        Assert.assertEquals(100, LocalisationAiOptions.DEFAULT_CHUNK_MAX_ENTRIES)
        Assert.assertEquals(24_000, LocalisationAiOptions.DEFAULT_CHUNK_MAX_CHARS)
        Assert.assertEquals(6_000, LocalisationAiOptions.DEFAULT_CHUNK_MAX_ESTIMATED_TOKENS)
        Assert.assertEquals(LocalisationAiOptions.DEFAULT, state.toLocalisationAiOptions())
    }

    @Test
    fun state_jsonRoundTripPreservesConfiguredFields() {
        val state = buildConfiguredState()
        val roundTripOptions = JsonOptions(encodeDefaults = true, ignoreUnknownKeys = true)

        val encoded = JsonService.write(state, roundTripOptions)
        val decoded = JsonService.read<AiSettings>(encoded, roundTripOptions)

        Assert.assertEquals(state, decoded)
    }

    @Test
    fun state_resolveSelectionAndProviderModelProjection() {
        val state = buildConfiguredState()
        val selection = state.resolveSelection()
        Assert.assertNotNull(selection)
        val (provider, model) = selection!!
        Assert.assertEquals("deepseek", provider.id)
        Assert.assertEquals(AiProtocol.OPENAI, provider.protocol)
        Assert.assertEquals(AiProviderPresets.DEEPSEEK, provider.findPreset())

        val providerOptions = provider.toOptions(resolvedApiKey = "sk-test", behavior = state.behavior)
        Assert.assertEquals("sk-test", providerOptions.apiKey)
        Assert.assertEquals(8_000L, providerOptions.connectTimeoutMs)
        Assert.assertEquals(60_000L, providerOptions.requestTimeoutMs)
        Assert.assertEquals(2, providerOptions.maxRetries)
        Assert.assertEquals(JsonPrimitive("low"), (providerOptions.extraBody!!["reasoning"] as JsonObject)["effort"])

        val modelOptions = model.toOptions()
        Assert.assertEquals("deepseek-chat", modelOptions.id)
        Assert.assertEquals("DeepSeek Chat", modelOptions.displayName)
        Assert.assertEquals(0.3, modelOptions.temperature!!, 1e-6)
        Assert.assertEquals(2048, modelOptions.maxTokens)
    }

    @Test
    fun state_toLocalisationAiOptions_projectsChunkContextAndAuditSettings() {
        val locOptions = buildConfiguredState().toLocalisationAiOptions()

        Assert.assertEquals(30, locOptions.chunkMaxEntries)
        Assert.assertEquals(4500, locOptions.chunkMaxChars)
        Assert.assertEquals(1200, locOptions.chunkMaxEstimatedTokens)
        Assert.assertEquals(listOf("l_english", "l_french"), locOptions.contextOptions.referenceLocales)
        Assert.assertEquals(5, locOptions.contextOptions.maxMemoryAnchors)
        Assert.assertFalse(locOptions.contextOptions.includeParameterResolutions)
        Assert.assertFalse(locOptions.contextOptions.includeConceptResolutions)
        Assert.assertEquals(4, locOptions.contextOptions.maxResolutionDepth)
        Assert.assertEquals(12, locOptions.contextOptions.maxResolvedReferences)
        Assert.assertFalse(locOptions.contextOptions.preferPreferredLocaleForReferences)
        Assert.assertEquals(AiAuditOptions(enabled = true), locOptions.auditOptions)
        Assert.assertEquals(AiHttpTransport.DEFAULT_CONNECT_TIMEOUT_MS, AiBehaviorSettings().connectTimeoutMs)
    }

    @Test
    fun modelSettings_fromDescriptorPreservesMetadataAndRoundTrips() {
        val descriptor = AiModelDescriptor(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            supportsThinking = true,
            supportedThinkingLevels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            contextLength = 1_048_576,
            inputModalities = setOf(AiModality.TEXT, AiModality.IMAGE, AiModality.AUDIO),
            outputModalities = setOf(AiModality.TEXT),
        )
        val settings = AiModelSettings.fromDescriptor(descriptor)
            .copy(thinkingLevel = AiThinkingLevel.MEDIUM)
        val decoded = JsonService.read<AiModelSettings>(JsonService.write(settings))
        Assert.assertEquals(settings, decoded)

        val options = decoded.toOptions()
        Assert.assertTrue(options.supportsThinking)
        Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), options.supportedThinkingLevels)
        Assert.assertEquals(AiThinkingLevel.MEDIUM, options.thinkingLevel)
        Assert.assertEquals(1_048_576, options.contextLength)
        Assert.assertEquals(setOf(AiModality.TEXT, AiModality.IMAGE, AiModality.AUDIO), options.inputModalities)
        Assert.assertEquals(setOf(AiModality.TEXT), options.outputModalities)
    }

    // endregion

    // region Credential Manager

    @Test
    fun credentialManager_resolveEnvAndDraftApiKey_prefersNonBlankEnvWhenConfigured() {
        val env = mapOf(
            "EMPTY_VAR" to "   ",
            "BACKUP_KEY" to "sk-secret-from-env-9999",
        )
        Assert.assertEquals(
            "sk-secret-from-env-9999",
            AiCredentialManager.resolveEnvApiKey(listOf("MISSING_VAR", "EMPTY_VAR", "BACKUP_KEY"), env),
        )

        val draftWithEnvPreferred = runBlocking {
            AiCredentialManager.resolveDraftApiKey(
                provider = AiProviderSettings(
                    id = "custom",
                    preferEnvApiKey = true,
                    apiKeyEnvNames = listOf("BACKUP_KEY"),
                ),
                draftApiKey = "sk-draft-1234",
                environment = env,
            )
        }
        Assert.assertEquals("sk-secret-from-env-9999", draftWithEnvPreferred)
    }

    @Test
    fun credentialManager_redactSecretsAndHeaders_masksCredentials() {
        val rawError = "HTTP 401 with Authorization: Bearer sk-secret-123456 and ?key=AIzaSySecretValue99"
        val sanitized = AiCredentialManager.redactSecrets(rawError, listOf("sk-secret-123456", "AIzaSySecretValue99"))
        Assert.assertFalse(sanitized.contains("sk-secret-123456"))
        Assert.assertFalse(sanitized.contains("AIzaSySecretValue99"))
        Assert.assertTrue(sanitized.contains("***"))

        val sanitizedHeaders = AiCredentialManager.sanitizeHeadersForLog(
            mapOf(
                "Authorization" to "Bearer secret",
                "x-api-key" to "secret-key",
                "Content-Type" to "application/json",
            ),
        )
        Assert.assertEquals("***", sanitizedHeaders["Authorization"])
        Assert.assertEquals("***", sanitizedHeaders["x-api-key"])
        Assert.assertEquals("application/json", sanitizedHeaders["Content-Type"])
    }

    // endregion

    // region Settings Operations

    @Test
    fun settingsOperations_fetchModels_parsesRemoteModelList() {
        withMockOpenAiServer { provider, transport ->
            runBlocking {
                val models = AiSettingsOperations.fetchModels(provider, draftApiKey = "sk-draft-secret", transport = transport)
                Assert.assertEquals(listOf("gpt-4o", "gpt-4o-mini"), models.map { it.id })
            }
        }
    }

    @Test
    fun settingsOperations_testConnection_shortCircuitsStreamProbe() {
        withMockOpenAiServer { provider, transport ->
            runBlocking {
                val result = AiSettingsOperations.testConnection(
                    provider = provider,
                    draftApiKey = "sk-draft-secret",
                    modelId = null,
                    transport = transport,
                )
                Assert.assertTrue(result.success)
                Assert.assertEquals("gpt-4o-mini", result.modelId)
                Assert.assertTrue(result.message.contains("gpt-4o-mini"))
            }
        }
    }

    // endregion

    private fun buildConfiguredState(): AiSettings {
        val presetProvider = AiProviderSettings.fromPreset(AiProviderPresets.DEEPSEEK).copy(
            extraBodyJson = """{"reasoning":{"effort":"low"}}""",
            models = listOf(
                AiModelSettings(
                    id = "deepseek-chat",
                    displayName = "DeepSeek Chat",
                    temperature = 0.3,
                    maxTokens = 2048,
                    supportsThinking = false,
                ),
            ),
        )
        return AiSettings(
            enabled = true,
            defaultProviderId = "deepseek",
            defaultModelId = "deepseek-chat",
            providers = listOf(presetProvider),
            features = AiFeatureSettings(
                enableLocalisationTranslation = true,
                enableLocalisationPolishing = false,
                extraInstructions = "Line 1\nLine 2",
            ),
            context = AiContextSettings(
                referenceLocales = listOf("l_english", " l_french "),
                maxMemoryAnchors = 5,
                includeParameterResolutions = false,
                includeConceptResolutions = false,
                maxResolutionDepth = 4,
                maxResolvedReferences = 12,
                preferPreferredLocaleForReferences = false,
            ),
            behavior = AiBehaviorSettings(
                chunkMaxEntries = 30,
                chunkMaxChars = 4500,
                chunkMaxEstimatedTokens = 1200,
                enableAudit = true,
                connectTimeoutMs = 8_000L,
                requestTimeoutMs = 60_000L,
                maxRetries = 2,
            ),
        )
    }

    private inline fun withMockOpenAiServer(block: (AiProviderSettings, AiHttpTransport) -> Unit) {
        val fastTransport = AiHttpTransport(
            defaultMaxRetries = 0,
            initialRetryDelayMs = 10L,
            maxRetryDelayMs = 10L,
            includePlatformProxySettings = false,
        )
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val executor = Executors.newCachedThreadPool()
        server.executor = executor
        server.createContext("/") { exchange ->
            when {
                exchange.requestMethod == "GET" && exchange.requestURI.path.endsWith("/models") -> {
                    val body = """{"data":[{"id":"gpt-4o"},{"id":"gpt-4o-mini"}]}""".toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                else -> {
                    val body = buildString {
                        append("data: {\"choices\":[{\"delta\":{\"content\":\"OK\"}}]}\n\n")
                        append("data: {\"choices\":[{\"delta\":{\"content\":\" extra ignored after short circuit\"}}]}\n\n")
                        append("data: [DONE]\n\n")
                    }.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }
        server.start()
        try {
            val provider = AiProviderSettings(
                id = "offline-openai",
                name = "Offline OpenAI",
                protocol = AiProtocol.OPENAI,
                baseUrl = "http://127.0.0.1:${server.address.port}/v1",
            )
            block(provider, fastTransport)
        } finally {
            server.stop(0)
            executor.shutdownNow()
        }
    }
}
