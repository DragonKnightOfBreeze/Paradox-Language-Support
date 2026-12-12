package icu.windea.pls.ai.settings

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderPresetRegistry
import icu.windea.pls.ai.transport.AiHttpTransport
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/**
 * @see AiSettingsOperations
 * @see AiCredentialManager
 * @see AiSettings
 */
@RunWith(Enclosed::class)
class AiSettingsOperationsTest {
    // region AiSettings & AiCredentialManager Edge Tests

    @RunWith(JUnit4::class)
    class SettingsAndCredentialTests {
        @Test
        fun aiSettings_resolveSelectionAndEnabledProviders_handleDisabledAndBlank() {
            val disabledProvider = AiProviderSettings(id = "p-disabled", enabled = false, models = listOf(AiModelSettings(id = "m1", enabled = true)))
            val disabledModel = AiProviderSettings(id = "p-no-model", enabled = true, models = listOf(AiModelSettings(id = "m2", enabled = false)))
            val active = AiProviderSettings(id = "p-active", enabled = true, models = listOf(AiModelSettings(id = "m3", enabled = true)))
            val settings = AiSettings(
                enabled = true,
                defaultProviderId = "p-active",
                defaultModelId = "m3",
                providers = listOf(disabledProvider, disabledModel, active),
            )

            Assert.assertNull(settings.resolveEnabledProvider("p-disabled"))
            Assert.assertNull(settings.resolveEnabledProvider("   "))
            Assert.assertNull(settings.resolveSelection("p-no-model", "m2"))
            Assert.assertNull(settings.resolveSelection("p-active", "missing"))
            Assert.assertNotNull(settings.resolveSelection())
            Assert.assertEquals(listOf(active), settings.enabledProvidersWithModels())
        }

        @Test
        fun aiProviderSettings_presetExtraBodyAndClamping_behaveSafely() {
            val provider = AiProviderSettings(
                id = "openrouter",
                baseUrl = "  https://openrouter.ai/api/v1 ",
                extraBodyJson = "{broken-json",
                connectTimeoutMs = 1L,
                requestTimeoutMs = 10L,
                maxRetries = -5,
            )
            Assert.assertEquals(AiProviderPresetRegistry.findById("openrouter"), provider.findPreset())
            Assert.assertTrue(provider.effectiveIsAggregator())
            val opts = provider.toOptions("  sk-test  ")
            Assert.assertEquals("https://openrouter.ai/api/v1", opts.baseUrl)
            Assert.assertNull(opts.extraBody)
            Assert.assertEquals(100L, opts.connectTimeoutMs)
            Assert.assertEquals(500L, opts.requestTimeoutMs)
            Assert.assertEquals(0, opts.maxRetries)
        }

        @Test
        fun aiContextAndBehaviorSettings_clampNegativeOrTinyValues() {
            val contextOpts = AiContextSettings(
                maxContextChars = -10,
                maxEstimatedTokens = -1,
                maxMemoryAnchors = -3,
                maxResolvedReferences = -1,
                maxResolutionDepth = -2,
                referenceLocales = listOf(" l_english ", "   ", " l_japanese "),
            ).toOptions()
            Assert.assertEquals(0, contextOpts.maxContextChars)
            Assert.assertEquals(0, contextOpts.maxEstimatedTokens)
            Assert.assertEquals(0, contextOpts.maxMemoryAnchors)
            Assert.assertEquals(0, contextOpts.maxResolvedReferences)
            Assert.assertEquals(0, contextOpts.maxResolutionDepth)
            Assert.assertEquals(listOf("l_english", "l_japanese"), contextOpts.referenceLocales)

            val locOpts = AiBehaviorSettings(
                chunkMaxEntries = 0,
                chunkMaxChars = -5,
                chunkMaxEstimatedTokens = 0,
            ).toLocalisationAiOptions(contextOpts)
            Assert.assertEquals(1, locOpts.chunkMaxEntries)
            Assert.assertEquals(1, locOpts.chunkMaxChars)
            Assert.assertEquals(1, locOpts.chunkMaxEstimatedTokens)
        }

        @Test
        fun aiCredentialManager_redactSecrets_masksApiKeyHeadersAndSkipsShortSecrets() {
            val text = "x-api-key: ak-secret-99 x-goog-api-key=gk-secret-88 key=short"
            val redacted = AiCredentialManager.redactSecrets(text, listOf("abc", "custom-secret-val"))
            Assert.assertFalse("ak-secret-99" in redacted)
            Assert.assertFalse("gk-secret-88" in redacted)
            Assert.assertTrue("key=***" in redacted || "x-api-key: ***" in redacted)

            val headers = AiCredentialManager.sanitizeHeadersForLog(
                mapOf("x-api-key" to "ak", "X-Goog-Api-Key" to "gk", "Accept" to "*/*"),
            )
            Assert.assertEquals("***", headers["x-api-key"])
            Assert.assertEquals("***", headers["X-Goog-Api-Key"])
            Assert.assertEquals("*/*", headers["Accept"])
        }
    }

    // endregion

    // region AiSettingsOperations Failure & Short-Circuit Paths

    @RunWith(JUnit4::class)
    class OperationsTests {
        private val transport = AiHttpTransport(
            defaultMaxRetries = 0,
            initialRetryDelayMs = 10L,
            maxRetryDelayMs = 20L,
            includePlatformProxySettings = false,
        )

        @Test
        fun fetchModels_rejectsNonHttpBaseUrl() {
            val provider = AiProviderSettings(id = "bad", baseUrl = "ftp://example.com/v1")
            Assert.assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    AiSettingsOperations.fetchModels(provider, draftApiKey = "sk-x", transport = transport)
                }
            }
        }

        @Test
        fun fetchModels_redactsDraftSecretInWrappedException() {
            val secret = "sk-fetch-secret-xyz"
            withServer({ exchange ->
                exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                val body = """{"error":{"message":"Rejected key $secret"}}""".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(401, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }) { baseUrl ->
                val provider = AiProviderSettings(id = "openai", protocol = AiProtocol.OPENAI, baseUrl = baseUrl)
                val ex = Assert.assertThrows(IllegalStateException::class.java) {
                    runBlocking {
                        AiSettingsOperations.fetchModels(provider, draftApiKey = secret, transport = transport)
                    }
                }
                Assert.assertFalse(secret in (ex.message ?: ""))
            }
        }

        @Test
        fun testConnection_validatesBlankBaseUrlAndMissingApiKey() {
            val noUrl = runBlocking {
                AiSettingsOperations.testConnection(AiProviderSettings(id = "x", baseUrl = "   "), transport = transport)
            }
            Assert.assertFalse(noUrl.success)
            Assert.assertEquals("Base URL is required", noUrl.message)

            val missingKey = runBlocking {
                AiSettingsOperations.testConnection(
                    provider = AiProviderSettings(
                        id = "openai",
                        protocol = AiProtocol.OPENAI,
                        baseUrl = "http://127.0.0.1:1/v1",
                        apiKeyEnvNames = listOf("CHRONICLE_NONEXISTENT_KEY_ENV_VAR"),
                    ),
                    draftApiKey = null,
                    transport = transport,
                )
            }
            Assert.assertFalse(missingKey.success)
            Assert.assertEquals("API key is required", missingKey.message)
        }

        @Test
        fun testConnection_allowsOllamaWithoutApiKeyAndHandlesEmptyModelList() {
            withServer({ exchange ->
                exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                val body = """{"models":[]}""".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }) { baseUrl ->
                val provider = AiProviderSettings(id = "ollama", protocol = AiProtocol.OLLAMA, baseUrl = baseUrl)
                val result = runBlocking {
                    AiSettingsOperations.testConnection(provider, draftApiKey = null, transport = transport)
                }
                Assert.assertTrue(result.success)
                Assert.assertNull(result.modelId)
                Assert.assertEquals("Endpoint reachable, but no model was found or configured", result.message)
            }
        }

        @Test
        fun testConnection_succeedsOnThinkingDeltaAndFailsOnStreamErrorOrEmptyClose() {
            var mode = "thinking"
            val secret = "sk-conn-secret-999"
            withServer({ exchange ->
                exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                val sse = when (mode) {
                    "thinking" -> "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"ok\"}}]}\n\n"
                    "streamError" -> "data: {\"error\":{\"message\":\"Bad secret $secret\"}}\n\n"
                    "finishError" -> "data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"error\"}]}\n\n"
                    else -> "data: [DONE]\n\n"
                }
                if (mode == "emptyClose") {
                    exchange.responseHeaders.add("Content-Type", "text/event-stream")
                    exchange.sendResponseHeaders(200, 0L)
                    exchange.responseBody.close()
                } else {
                    val bytes = sse.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "text/event-stream")
                    exchange.sendResponseHeaders(200, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                }
            }) { baseUrl ->
                val provider = AiProviderSettings(
                    id = "custom-openai",
                    protocol = AiProtocol.OPENAI,
                    baseUrl = baseUrl,
                    models = listOf(AiModelSettings(id = "disabled-m", enabled = false), AiModelSettings(id = "enabled-m", enabled = true)),
                )

                val ok = runBlocking { AiSettingsOperations.testConnection(provider, draftApiKey = secret, transport = transport) }
                Assert.assertTrue(ok.success)
                Assert.assertEquals("enabled-m", ok.modelId)

                mode = "streamError"
                val streamErr = runBlocking { AiSettingsOperations.testConnection(provider, draftApiKey = secret, modelId = "explicit-m", transport = transport) }
                Assert.assertFalse(streamErr.success)
                Assert.assertEquals("explicit-m", streamErr.modelId)
                Assert.assertFalse(secret in streamErr.message)

                mode = "emptyClose"
                val emptyRes = runBlocking { AiSettingsOperations.testConnection(provider, draftApiKey = secret, transport = transport) }
                Assert.assertFalse(emptyRes.success)
                Assert.assertTrue("Stream closed without receiving a valid response" in emptyRes.message)
            }
        }
    }

    // endregion
}

private fun <T> withServer(handler: (HttpExchange) -> Unit, block: (String) -> T): T {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val executor = Executors.newCachedThreadPool()
    server.executor = executor
    server.createContext("/") { exchange -> handler(exchange) }
    server.start()
    return try {
        block("http://127.0.0.1:${server.address.port}")
    } finally {
        server.stop(0)
        executor.shutdownNow()
    }
}
