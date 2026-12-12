package icu.windea.pls.ai.provider

import com.sun.net.httpserver.HttpServer
import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.provider.dialects.ClaudeModelDialect
import icu.windea.pls.ai.provider.dialects.DeepSeekModelDialect
import icu.windea.pls.ai.provider.dialects.GeminiModelDialect
import icu.windea.pls.ai.provider.dialects.OpenAiModelDialect
import icu.windea.pls.ai.provider.dialects.QwenModelDialect
import icu.windea.pls.ai.provider.presets.AiProviderPresets
import icu.windea.pls.ai.provider.providers.AnthropicProvider
import icu.windea.pls.ai.provider.providers.GoogleProvider
import icu.windea.pls.ai.provider.providers.OllamaProvider
import icu.windea.pls.ai.provider.providers.OpenAiProvider
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.core.data.JsonService
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/**
 * 验证四套协议请求构造、模型列表解析、预设与 [AiModelSelector] 启发式选择逻辑。
 *
 * @see AiProviderRegistry
 * @see AiProviderPresetRegistry
 * @see AiModelSelector
 * @see AiProviderSupport
 * @see AiModelDialectSupport
 * @see OpenAiProvider
 * @see AnthropicProvider
 * @see GoogleProvider
 * @see OllamaProvider
 * @see OpenAiModelDialect
 * @see ClaudeModelDialect
 * @see DeepSeekModelDialect
 * @see GeminiModelDialect
 * @see QwenModelDialect
 */
@RunWith(Enclosed::class)
class AiProviderRequestsAndModelsTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        // region Presets & API Key Resolution

        @Test
        fun presets_coverMajorProtocolsAndMetadata() {
            val ids = AiProviderPresetRegistry.entries.map { it.id }.toSet()
            Assert.assertTrue("openai" in ids)
            Assert.assertTrue("anthropic" in ids)
            Assert.assertTrue("google" in ids)
            Assert.assertTrue("deepseek" in ids)
            Assert.assertTrue("kimi" in ids)
            Assert.assertTrue("glm" in ids)
            Assert.assertTrue("qwen" in ids)
            Assert.assertTrue("openrouter" in ids)
            Assert.assertTrue("aihubmix" in ids)
            Assert.assertTrue("ollama" in ids)

            Assert.assertEquals(AiProtocol.OPENAI, AiProviderPresets.DEEPSEEK.protocol)
            Assert.assertEquals(AiProtocol.ANTHROPIC, AiProviderPresets.ANTHROPIC.protocol)
            Assert.assertEquals(AiProtocol.GOOGLE, AiProviderPresets.GOOGLE.protocol)
            Assert.assertEquals(AiProtocol.OLLAMA, AiProviderPresets.OLLAMA.protocol)
            Assert.assertFalse(AiProviderPresets.OLLAMA.requiresApiKey)
            Assert.assertNotNull(AiProviderPresets.DEEPSEEK.consoleUrl)
            Assert.assertNotNull(AiProviderPresets.DEEPSEEK.billingUrl)
        }

        @Test
        fun resolveApiKey_prefersExplicitThenCandidateEnvsInOrder() {
            val env = mapOf(
                "DEEPSEEK_KEY" to "env-secondary",
                "DEEPSEEK_API_KEY" to "env-primary",
            )
            val explicit = AiProviderPresets.DEEPSEEK.toOptions(apiKey = "  sk-explicit  ")
            Assert.assertEquals("sk-explicit", explicit.resolveApiKey(env))

            val fromPrimaryEnv = AiProviderPresets.DEEPSEEK.toOptions(apiKey = "   ")
            Assert.assertEquals("env-primary", fromPrimaryEnv.resolveApiKey(env))

            val fromFallbackEnv = AiProviderPresets.DEEPSEEK.toOptions(apiKey = null)
            Assert.assertEquals("env-secondary", fromFallbackEnv.resolveApiKey(mapOf("DEEPSEEK_KEY" to "env-secondary")))

            Assert.assertNull(fromFallbackEnv.resolveApiKey(emptyMap()))
        }

        // endregion

        // region Request Building & List Models Parsing

        @Test
        fun openAi_buildChatRequestAndParseModels() {
            val provider = AiProviderRegistry.get(AiProtocol.OPENAI)
            val providerOptions = AiProviderOptions(
                id = "openai-custom",
                protocol = AiProtocol.OPENAI,
                baseUrl = "https://example.invalid/v1/",
                apiKey = "sk-test",
                customHeaders = mapOf("X-Provider" to "p1", "Authorization" to "Bearer overridden"),
                extraBody = buildJsonObject { put("seed", 42) },
            )
            val modelOptions = AiModelOptions(
                id = "gpt-4o-mini",
                temperature = 0.2,
                customHeaders = mapOf("Authorization" to "Bearer sk-model", "X-Model" to "m1"),
                extraBody = buildJsonObject { put("seed", 99) },
            )
            val request = AiChatRequest(
                systemPrompt = "You are a translator.",
                messages = listOf(AiMessage(AiRole.USER, "Hello")),
                maxTokens = 512,
                customHeaders = mapOf("X-Model" to "m2"),
            )

            val prepared = provider.buildChatRequest(providerOptions, modelOptions, request)
            Assert.assertEquals("POST", prepared.method)
            Assert.assertEquals("https://example.invalid/v1/chat/completions", prepared.uri.toString())
            Assert.assertEquals("Bearer sk-model", prepared.headers["Authorization"])
            Assert.assertEquals("p1", prepared.headers["X-Provider"])
            Assert.assertEquals("m2", prepared.headers["X-Model"])

            val bodyJson = JsonService.read<JsonObject>(prepared.body!!)
            Assert.assertEquals("gpt-4o-mini", bodyJson["model"]?.jsonPrimitive?.contentOrNull)
            Assert.assertEquals(99, bodyJson["seed"]?.jsonPrimitive?.contentOrNull?.toInt())
            Assert.assertEquals(512, bodyJson["max_tokens"]?.jsonPrimitive?.contentOrNull?.toInt())
            val messages = bodyJson["messages"]?.jsonArray ?: JsonArray(emptyList())
            Assert.assertEquals(2, messages.size)
            Assert.assertEquals("system", messages[0].jsonObject["role"]?.jsonPrimitive?.contentOrNull)
            Assert.assertEquals("user", messages[1].jsonObject["role"]?.jsonPrimitive?.contentOrNull)

            val modelsReq = provider.buildListModelsRequest(providerOptions)
            Assert.assertEquals("GET", modelsReq.method)
            Assert.assertEquals("https://example.invalid/v1/models", modelsReq.uri.toString())

            val parsed = provider.parseListModelsResponse("""{"data":[{"id":"gpt-4o-mini"},{"id":"gpt-4.1","context_length":1047576}]}""")
            Assert.assertEquals(listOf("gpt-4o-mini", "gpt-4.1"), parsed.map { it.id })
            Assert.assertEquals(1047576, parsed[1].contextLength)
        }

        @Test
        fun anthropic_buildChatRequestAndParseModels() {
            val provider = AiProviderRegistry.get(AiProtocol.ANTHROPIC)
            val providerOptions = AiProviderPresets.ANTHROPIC.toOptions(
                baseUrl = "https://anthropic.invalid/v1",
                apiKey = "ant-key",
            )
            val modelOptions = AiModelOptions(id = "claude-haiku-4-5")
            val request = AiChatRequest(
                systemPrompt = "System rules.",
                messages = listOf(
                    AiMessage(AiRole.SYSTEM, "Extra system."),
                    AiMessage(AiRole.USER, "Translate this"),
                ),
            )

            val prepared = provider.buildChatRequest(providerOptions, modelOptions, request)
            Assert.assertEquals("https://anthropic.invalid/v1/messages", prepared.uri.toString())
            Assert.assertEquals("ant-key", prepared.headers["x-api-key"])
            Assert.assertEquals("2023-06-01", prepared.headers["anthropic-version"])

            val bodyJson = JsonService.read<JsonObject>(prepared.body!!)
            Assert.assertEquals("System rules.\n\nExtra system.", bodyJson["system"]?.jsonPrimitive?.contentOrNull)
            val messages = bodyJson["messages"]!!.jsonArray
            Assert.assertEquals(1, messages.size)
            Assert.assertEquals("user", messages[0].jsonObject["role"]?.jsonPrimitive?.contentOrNull)
            Assert.assertEquals(4096, bodyJson["max_tokens"]?.jsonPrimitive?.contentOrNull?.toInt())

            val parsed = provider.parseListModelsResponse("""{"data":[{"id":"claude-haiku-4-5","display_name":"Claude Haiku 4.5"}]}""")
            Assert.assertEquals(1, parsed.size)
            Assert.assertEquals("Claude Haiku 4.5", parsed[0].displayName)
        }

        @Test
        fun google_buildChatRequestAndParseModels() {
            val provider = AiProviderRegistry.get(AiProtocol.GOOGLE)
            val providerOptions = AiProviderPresets.GOOGLE.toOptions(
                baseUrl = "https://generativelanguage.invalid/v1beta",
                apiKey = "gem-key",
            )
            val modelOptions = AiModelOptions(id = "models/gemini-2.5-flash", temperature = 0.1, maxTokens = 2048)
            val request = AiChatRequest(
                systemPrompt = "System rules.",
                messages = listOf(
                    AiMessage(AiRole.USER, "Hi"),
                    AiMessage(AiRole.ASSISTANT, "Hello"),
                ),
            )

            val prepared = provider.buildChatRequest(providerOptions, modelOptions, request)
            Assert.assertEquals(
                "https://generativelanguage.invalid/v1beta/models/gemini-2.5-flash:streamGenerateContent?alt=sse",
                prepared.uri.toString(),
            )
            Assert.assertEquals("gem-key", prepared.headers["x-goog-api-key"])

            val bodyJson = JsonService.read<JsonObject>(prepared.body!!)
            val sysText = bodyJson["systemInstruction"]!!.jsonObject["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
            Assert.assertEquals("System rules.", sysText)
            val contents = bodyJson["contents"]!!.jsonArray
            Assert.assertEquals(listOf("user", "model"), contents.map { it.jsonObject["role"]!!.jsonPrimitive.content })

            val parsed = provider.parseListModelsResponse(
                """{"models":[{"name":"models/gemini-2.5-flash","displayName":"Gemini 2.5 Flash","inputTokenLimit":1048576}]}""",
            )
            Assert.assertEquals("gemini-2.5-flash", parsed.single().id)
            Assert.assertEquals("Gemini 2.5 Flash", parsed.single().displayName)
            Assert.assertEquals(1048576, parsed.single().contextLength)
        }

        @Test
        fun ollama_buildChatRequestAndParseModels() {
            val provider = AiProviderRegistry.get(AiProtocol.OLLAMA)
            val providerOptions = AiProviderOptions(
                id = "ollama",
                protocol = AiProtocol.OLLAMA,
                baseUrl = "http://localhost:11434",
            )
            val modelOptions = AiModelOptions(id = "qwen2.5:7b", temperature = 0.3, maxTokens = 1024)
            val request = AiChatRequest(messages = listOf(AiMessage(AiRole.USER, "Test")))

            val prepared = provider.buildChatRequest(providerOptions, modelOptions, request)
            Assert.assertEquals("http://localhost:11434/api/chat", prepared.uri.toString())
            Assert.assertFalse(prepared.headers.containsKey("Authorization"))

            val bodyJson = JsonService.read<JsonObject>(prepared.body!!)
            Assert.assertEquals("qwen2.5:7b", bodyJson["model"]?.jsonPrimitive?.contentOrNull)
            val options = bodyJson["options"]!!.jsonObject
            Assert.assertEquals("0.3", options["temperature"]?.jsonPrimitive?.contentOrNull)
            Assert.assertEquals(1024, options["num_predict"]?.jsonPrimitive?.contentOrNull?.toInt())

            val modelsReq = provider.buildListModelsRequest(providerOptions)
            Assert.assertEquals("http://localhost:11434/api/tags", modelsReq.uri.toString())

            val parsed = provider.parseListModelsResponse("""{"models":[{"name":"qwen2.5:7b"},{"name":"llama3.2:3b"}]}""")
            Assert.assertEquals(listOf("qwen2.5:7b", "llama3.2:3b"), parsed.map { it.id })
        }

        // endregion

        // region AiModelSelector Heuristics

        @Test
        fun modelSelector_prefersFastKeywordsAndLatestVersion() {
            val selector = AiModelSelector()
            Assert.assertEquals(
                "gemini-2.5-flash",
                selector.selectFastModelId(listOf("gemini-2.5-pro", "gemini-1.5-flash", "gemini-2.0-flash", "gemini-2.5-flash")),
            )
            Assert.assertEquals(
                "gpt-4.1-mini",
                selector.selectFastModelId(listOf("gpt-4o", "gpt-4o-mini", "gpt-4.1", "gpt-4.1-mini", "text-embedding-3-small")),
            )
            Assert.assertEquals(
                "claude-haiku-4-5-20251001",
                selector.selectFastModelId(listOf("claude-3-5-haiku-20241022", "claude-3-7-sonnet-20250219", "claude-haiku-4-5-20251001")),
            )
            Assert.assertEquals("deepseek-chat", selector.selectFastModelId(listOf("deepseek-reasoner", "deepseek-chat")))
            Assert.assertEquals(
                "gemini-2.0-flash-lite",
                selector.selectFastModelId(listOf("text-embedding-004", "gemini-2.0-flash-lite-preview", "gemini-2.0-flash-lite")),
            )
            Assert.assertEquals(
                "gpt-4.1-mini",
                AiModelSelector.DEFAULT.selectFastModelId(listOf("Doubao-lite-32k", "o1-mini-2024-09-12", "qwen2.5-7b-instruct", "gpt-4.1-mini", "gemini-2.5-flash-image")),
            )
            Assert.assertTrue(selector.isFastModelId("gemini-2.5-luna"))
            Assert.assertEquals("vendor-luna", selector.selectFastModelId(listOf("vendor-pro", "vendor-luna")))
            Assert.assertNull(AiModelSelector.DEFAULT.selectFastModel(emptyList()))
        }

        @Test
        fun modelSelector_aggregatorModePrefersFamilyRankBeforeFastKeyword() {
            val selector = AiModelSelector()
            val aggregatorMixed = listOf("claude-haiku-4-5", "gpt-4o-mini", "gemini-2.5-flash", "deepseek-reasoner", "deepseek-chat")
            Assert.assertEquals("deepseek-chat", selector.selectFastModelId(aggregatorMixed, isAggregator = true))
            Assert.assertEquals(
                "gpt-4o-mini",
                selector.selectFastModelId(listOf("claude-haiku-4-5", "gpt-4o-mini", "gemini-2.5-flash"), isAggregator = true),
            )
            Assert.assertEquals("claude-haiku-4-5", selector.selectFastModelId(aggregatorMixed, isAggregator = false))

            Assert.assertTrue(AiProviderPresets.OPENROUTER.isAggregator)
            Assert.assertTrue(AiProviderPresets.AIHUBMIX.isAggregator)
            Assert.assertFalse(AiProviderPresets.DEEPSEEK.isAggregator)
            Assert.assertTrue(AiProviderPresets.AIHUBMIX.toOptions().isAggregator)
        }

        @Test
        fun modelSelectionOptions_allowsCustomFastKeywordsAndFamilyRanks() {
            val customSelector = AiModelSelector(
                AiModelSelectionOptions(
                    fastKeywords = setOf("swift"),
                    aggregatorFamilyRanks = mapOf("acme" to 0),
                ),
            )
            val candidates = listOf(
                AiModelDescriptor(id = "gpt-5-mini"),
                AiModelDescriptor(id = "acme-1-swift"),
            )
            Assert.assertEquals("acme-1-swift", customSelector.selectFastModel(candidates, isAggregator = true)?.id)
            Assert.assertTrue(customSelector.isFastModelId("acme-1-swift"))
            Assert.assertFalse(customSelector.isFastModelId("gpt-5-mini"))
        }

        // endregion

        // region Provider Registry & Model Metadata Parsing

        @Test
        fun providers_supportNonSingletonConstructorInjection() {
            val customTransport = AiHttpTransport(defaultMaxRetries = 0)
            val openAi = OpenAiProvider(customTransport)
            Assert.assertSame(customTransport, openAi.defaultTransport)

            val resolved = AiProviderRegistry.get(AiProtocol.GOOGLE, customTransport)
            Assert.assertTrue(resolved is GoogleProvider)
            Assert.assertSame(customTransport, resolved.defaultTransport)
            Assert.assertNotSame(AiProviderRegistry.get(AiProtocol.GOOGLE), resolved)
        }

        @Test
        fun parseListModels_openAiAndOpenRouter_extractsContextAndCapabilities() {
            val openRouterJson = """
                {
                  "data": [
                    {
                      "id": "openai/o3-mini",
                      "name": "OpenAI o3-mini",
                      "context_length": 200000,
                      "supported_parameters": ["reasoning", "max_tokens"],
                      "architecture": { "input_modalities": ["text"], "output_modalities": ["text"] }
                    },
                    {
                      "id": "google/gemini-2.5-flash",
                      "name": "Gemini 2.5 Flash",
                      "top_provider": { "context_length": 1000000 },
                      "architecture": { "input_modalities": ["text", "image", "audio"], "output_modalities": ["text"] }
                    },
                    {
                      "id": "deepseek-v4.1-flash",
                      "name": "DeepSeek V4.1 Flash",
                      "supported_parameters": ["temperature", "max_tokens"]
                    }
                  ]
                }
            """.trimIndent()
            val models = OpenAiProvider.DEFAULT.parseListModelsResponse(openRouterJson)

            Assert.assertEquals(3, models.size)
            Assert.assertEquals(200_000, models[0].contextLength)
            Assert.assertTrue(models[0].supportsThinking)
            Assert.assertEquals(1_000_000, models[1].contextLength)
            Assert.assertTrue(models[1].supportsThinking)
            Assert.assertEquals(setOf(AiModality.TEXT, AiModality.IMAGE, AiModality.AUDIO), models[1].inputModalities)
            Assert.assertTrue(models[2].supportsThinking)
            Assert.assertEquals(setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH), models[2].supportedThinkingLevels)
        }

        @Test
        fun parseListModels_google_extractsThinkingSupport() {
            val googleJson = """
                {
                  "models": [
                    {"name": "models/gemini-3.8-flash", "displayName": "Gemini 3.8 Flash", "inputTokenLimit": 1048576, "thinking": true},
                    {"name": "models/gemini-2.0-flash", "displayName": "Gemini 2.0 Flash", "inputTokenLimit": 1048576, "thinking": false}
                  ]
                }
            """.trimIndent()
            val models = GoogleProvider.DEFAULT.parseListModelsResponse(googleJson)

            Assert.assertEquals(2, models.size)
            Assert.assertTrue(models[0].supportsThinking)
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), models[0].supportedThinkingLevels)
            Assert.assertFalse(models[1].supportsThinking)
        }

        @Test
        fun parseListModels_anthropic_extractsTokensAndThinking() {
            val anthropicJson = """
                {
                  "data": [
                    {"id": "claude-sonnet-4-6", "display_name": "Claude Sonnet 4.6", "max_input_tokens": 200000, "capabilities": {"thinking": {"supported": true}}},
                    {"id": "claude-3-haiku-20240307", "display_name": "Claude 3 Haiku"}
                  ]
                }
            """.trimIndent()
            val models = AnthropicProvider.DEFAULT.parseListModelsResponse(anthropicJson)

            Assert.assertEquals(2, models.size)
            Assert.assertTrue(models[0].supportsThinking)
            Assert.assertEquals(200_000, models[0].contextLength)
            Assert.assertFalse(models[1].supportsThinking)
        }

        @Test
        fun ollamaListModels_probesApiShowAndFallsBackGracefully() {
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
                val reqBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
                when {
                    exchange.requestMethod == "GET" && exchange.requestURI.path.endsWith("/api/tags") -> {
                        val payload = """{"models":[{"name":"qwen3:8b"},{"name":"broken-show:1b"}]}""".toByteArray(Charsets.UTF_8)
                        exchange.responseHeaders.add("Content-Type", "application/json")
                        exchange.sendResponseHeaders(200, payload.size.toLong())
                        exchange.responseBody.use { it.write(payload) }
                    }
                    exchange.requestURI.path.endsWith("/api/show") && reqBody.contains("qwen3:8b") -> {
                        val payload = """{"capabilities":["completion","thinking","vision"],"model_info":{"qwen3.context_length":40960}}""".toByteArray(Charsets.UTF_8)
                        exchange.responseHeaders.add("Content-Type", "application/json")
                        exchange.sendResponseHeaders(200, payload.size.toLong())
                        exchange.responseBody.use { it.write(payload) }
                    }
                    else -> {
                        val payload = """not-json-error""".toByteArray(Charsets.UTF_8)
                        exchange.sendResponseHeaders(404, payload.size.toLong())
                        exchange.responseBody.use { it.write(payload) }
                    }
                }
            }
            server.start()
            try {
                val models = runBlocking {
                    OllamaProvider.DEFAULT.listModels(
                        providerOptions = AiProviderOptions(
                            id = "ollama",
                            protocol = AiProtocol.OLLAMA,
                            baseUrl = "http://127.0.0.1:${server.address.port}",
                        ),
                        transport = fastTransport,
                    )
                }
                Assert.assertEquals(2, models.size)
                val qwen = models[0]
                Assert.assertEquals("qwen3:8b", qwen.id)
                Assert.assertTrue(qwen.supportsThinking)
                Assert.assertEquals(40_960, qwen.contextLength)
                Assert.assertEquals(setOf(AiModality.TEXT, AiModality.IMAGE), qwen.inputModalities)

                val fallback = models[1]
                Assert.assertEquals("broken-show:1b", fallback.id)
                Assert.assertFalse(fallback.supportsThinking)
                Assert.assertNull(fallback.contextLength)
            } finally {
                server.stop(0)
                executor.shutdownNow()
            }
        }

        @Test
        fun providerRegistry_dispatchesCustomTransportAndDefaultApiKeyRequirement() {
            val customTransport = AiHttpTransport(defaultMaxRetries = 0)
            for (protocol in AiProtocol.entries) {
                val defaultProvider = AiProviderRegistry.get(protocol)
                val customProvider = AiProviderRegistry.get(protocol, customTransport)
                Assert.assertEquals(protocol, customProvider.protocol)
                Assert.assertSame(customTransport, customProvider.defaultTransport)
                Assert.assertSame(defaultProvider, AiProviderRegistry.get(protocol, AiHttpTransport.DEFAULT))
                Assert.assertEquals(protocol != AiProtocol.OLLAMA, defaultProvider.requiresApiKeyByDefault)
            }
        }

        @Test
        fun dialects_inferExpectedCapabilitiesViaProviders() {
            val dsFlash = AiProviderRegistry.get(AiProtocol.OPENAI).inferModelDescriptor("deepseek-flash")
            Assert.assertTrue(dsFlash.supportsThinking)
            Assert.assertEquals(setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH), dsFlash.supportedThinkingLevels)

            val claudeSonnet = AiProviderRegistry.get(AiProtocol.ANTHROPIC).inferModelDescriptor("claude-sonnet-4-6")
            Assert.assertTrue(claudeSonnet.supportsThinking)
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), claudeSonnet.supportedThinkingLevels)

            val gemini = AiProviderRegistry.get(AiProtocol.GOOGLE).inferModelDescriptor("gemini-3.8-flash")
            Assert.assertTrue(gemini.supportsThinking)
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), gemini.supportedThinkingLevels)
        }

        // endregion
    }

    @RunWith(Parameterized::class)
    class ThinkingRequestMatrixTests(
        @Suppress("unused") private val label: String,
        private val providerOptions: AiProviderOptions,
        private val modelId: String,
        private val thinkingLevel: AiThinkingLevel,
        private val verifier: (JsonObject) -> Unit,
    ) {
        @Test
        fun buildChatRequest_appliesConservativeThinking() {
            val chatReq = AiChatRequest(messages = listOf(AiMessage(AiRole.USER, "hi")))
            val provider = AiProviderRegistry.get(providerOptions.protocol)
            val modelOptions = AiModelOptions(id = modelId, thinkingLevel = thinkingLevel)
            val bodyJson = JsonService.read<JsonObject>(provider.buildChatRequest(providerOptions, modelOptions, chatReq).body!!)
            verifier(bodyJson)
        }

        companion object {
            private val gProvider = AiProviderPresets.GOOGLE.toOptions(apiKey = "AIza-test")
            private val openAiProvider = AiProviderPresets.OPENAI.toOptions(apiKey = "sk-test")
            private val deepSeekProvider = AiProviderPresets.DEEPSEEK.toOptions(apiKey = "sk-ds")
            private val aihubmixProvider = AiProviderPresets.AIHUBMIX.toOptions(apiKey = "sk-hub")
            private val relayProvider = AiProviderOptions(id = "relay", protocol = AiProtocol.OPENAI, baseUrl = "https://example.invalid/v1", apiKey = "sk-x")
            private val antProvider = AiProviderPresets.ANTHROPIC.toOptions(apiKey = "sk-ant")
            private val ollamaProvider = AiProviderPresets.OLLAMA.toOptions()

            private fun case(
                label: String,
                provider: AiProviderOptions,
                modelId: String,
                thinkingLevel: AiThinkingLevel = AiThinkingLevel.AUTO,
                verifier: (JsonObject) -> Unit,
            ): Array<Any?> = arrayOf(label, provider, modelId, thinkingLevel, verifier)

            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): Collection<Array<Any?>> = listOf(
                case("google_gemini-2.5-flash_default", gProvider, "gemini-2.5-flash") { json ->
                    Assert.assertEquals(0, json["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject["thinkingBudget"]!!.jsonPrimitive.intOrNull)
                },
                case("google_gemini-2.5-pro_default", gProvider, "gemini-2.5-pro") { json ->
                    Assert.assertEquals(128, json["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject["thinkingBudget"]!!.jsonPrimitive.intOrNull)
                },
                case("google_gemini-3.0-flash_default", gProvider, "gemini-3.0-flash") { json ->
                    val tc = json["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject
                    Assert.assertEquals("minimal", tc["thinkingLevel"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertFalse(tc.containsKey("thinkingBudget"))
                },
                case("google_gemini-3.8-flash_auto", gProvider, "gemini-3.8-flash") { json ->
                    val tc = json["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject
                    Assert.assertEquals("low", tc["thinkingLevel"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertFalse(tc.containsKey("thinkingBudget"))
                },
                case("google_gemini-3.8-flash_none", gProvider, "gemini-3.8-flash", AiThinkingLevel.NONE) { json ->
                    Assert.assertEquals("low", json["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject["thinkingLevel"]!!.jsonPrimitive.contentOrNull)
                },
                case("google_gemini-2.0-flash_none", gProvider, "gemini-2.0-flash") { json ->
                    Assert.assertNull(json["generationConfig"])
                },
                case("openai_gpt-5-mini_default", openAiProvider, "gpt-5-mini") { json ->
                    Assert.assertEquals("low", json["reasoning_effort"]?.jsonPrimitive?.contentOrNull)
                },
                case("deepseek_reasoner_auto", deepSeekProvider, "deepseek-reasoner") { json ->
                    Assert.assertEquals("enabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertEquals("low", json["reasoning_effort"]!!.jsonPrimitive.contentOrNull)
                },
                case("deepseek_reasoner_none", deepSeekProvider, "deepseek-reasoner", AiThinkingLevel.NONE) { json ->
                    Assert.assertEquals("enabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertEquals("low", json["reasoning_effort"]!!.jsonPrimitive.contentOrNull)
                },
                case("deepseek_reasoner_high", deepSeekProvider, "deepseek-reasoner", AiThinkingLevel.HIGH) { json ->
                    Assert.assertEquals("enabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertEquals("high", json["reasoning_effort"]!!.jsonPrimitive.contentOrNull)
                },
                case("deepseek_flash_auto", deepSeekProvider, "deepseek-flash") { json ->
                    Assert.assertEquals("disabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertFalse(json.containsKey("reasoning_effort"))
                },
                case("deepseek_flash_low", deepSeekProvider, "deepseek-flash", AiThinkingLevel.LOW) { json ->
                    Assert.assertEquals("enabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertEquals("low", json["reasoning_effort"]!!.jsonPrimitive.contentOrNull)
                },
                case("deepseek_flash_high", deepSeekProvider, "deepseek-flash", AiThinkingLevel.HIGH) { json ->
                    Assert.assertEquals("enabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertEquals("high", json["reasoning_effort"]!!.jsonPrimitive.contentOrNull)
                },
                case("aihubmix_deepseek-v4.1-flash_auto", aihubmixProvider, "deepseek-v4.1-flash") { json ->
                    Assert.assertEquals("disabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertFalse(json.containsKey("reasoning_effort"))
                },
                case("aihubmix_deepseek-v4.1-flash_none", aihubmixProvider, "deepseek-v4.1-flash", AiThinkingLevel.NONE) { json ->
                    Assert.assertEquals("disabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertFalse(json.containsKey("reasoning_effort"))
                },
                case("aihubmix_deepseek-v4.1-flash_high", aihubmixProvider, "deepseek-v4.1-flash", AiThinkingLevel.HIGH) { json ->
                    Assert.assertEquals("enabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertEquals("high", json["reasoning_effort"]!!.jsonPrimitive.contentOrNull)
                },
                case("relay_o3-mini_auto", relayProvider, "o3-mini") { json ->
                    Assert.assertFalse(json.containsKey("reasoning_effort"))
                },
                case("relay_o3-mini_high", relayProvider, "o3-mini", AiThinkingLevel.HIGH) { json ->
                    Assert.assertEquals("high", json["reasoning_effort"]?.jsonPrimitive?.contentOrNull)
                },
                case("anthropic_claude-haiku-4-5_auto", antProvider, "claude-haiku-4-5") { json ->
                    Assert.assertEquals("disabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                },
                case("anthropic_claude-sonnet-4-6_adaptive", antProvider, "claude-sonnet-4-6") { json ->
                    Assert.assertEquals("adaptive", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertEquals("low", json["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.contentOrNull)
                },
                case("anthropic_claude-haiku-4-5_high", antProvider, "claude-haiku-4-5", AiThinkingLevel.HIGH) { json ->
                    Assert.assertEquals("enabled", json["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
                    Assert.assertEquals(8192, json["thinking"]!!.jsonObject["budget_tokens"]!!.jsonPrimitive.intOrNull)
                },
                case("ollama_qwen3_auto", ollamaProvider, "qwen3:8b") { json ->
                    Assert.assertEquals(false, json["think"]!!.jsonPrimitive.booleanOrNull)
                },
                case("ollama_qwen3_high", ollamaProvider, "qwen3:8b", AiThinkingLevel.HIGH) { json ->
                    Assert.assertEquals(true, json["think"]!!.jsonPrimitive.booleanOrNull)
                },
                case("ollama_gpt-oss_auto", ollamaProvider, "gpt-oss:20b") { json ->
                    Assert.assertEquals("low", json["think"]!!.jsonPrimitive.contentOrNull)
                },
                case("ollama_qwen2.5_plain", ollamaProvider, "qwen2.5:7b") { json ->
                    Assert.assertFalse(json.containsKey("think"))
                },
            )
        }
    }
}
