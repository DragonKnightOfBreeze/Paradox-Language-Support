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
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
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
@RunWith(JUnit4::class)
class AiProviderRequestsAndModelsTest {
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
        val gemini = listOf("gemini-2.5-pro", "gemini-1.5-flash", "gemini-2.0-flash", "gemini-2.5-flash")
        Assert.assertEquals("gemini-2.5-flash", selector.selectFastModelId(gemini))

        val openAi = listOf("gpt-4o", "gpt-4o-mini", "gpt-4.1", "gpt-4.1-mini", "text-embedding-3-small")
        Assert.assertEquals("gpt-4.1-mini", selector.selectFastModelId(openAi))

        val claude = listOf("claude-3-5-haiku-20241022", "claude-3-7-sonnet-20250219", "claude-haiku-4-5-20251001")
        Assert.assertEquals("claude-haiku-4-5-20251001", selector.selectFastModelId(claude))

        val deepseek = listOf("deepseek-reasoner", "deepseek-chat")
        Assert.assertEquals("deepseek-chat", selector.selectFastModelId(deepseek))

        val withNonChatAndLite = listOf("text-embedding-004", "gemini-2.0-flash-lite-preview", "gemini-2.0-flash-lite")
        Assert.assertEquals("gemini-2.0-flash-lite", selector.selectFastModelId(withNonChatAndLite))

        val mixedAggregator = listOf("Doubao-lite-32k", "o1-mini-2024-09-12", "qwen2.5-7b-instruct", "gpt-4.1-mini", "gemini-2.5-flash-image")
        Assert.assertEquals("gpt-4.1-mini", AiModelSelector.DEFAULT.selectFastModelId(mixedAggregator))

        // luna 纳入轻量快速词元
        Assert.assertTrue(selector.isFastModelId("gemini-2.5-luna"))
        Assert.assertEquals("vendor-luna", selector.selectFastModelId(listOf("vendor-pro", "vendor-luna")))

        // 中转站模式优先：non-reasoning -> deepseek -> gpt -> claude -> gemini -> 其他 -> isFast -> 版本降序
        val aggregatorMixed = listOf("claude-haiku-4-5", "gpt-4o-mini", "gemini-2.5-flash", "deepseek-reasoner", "deepseek-chat")
        Assert.assertEquals("deepseek-chat", selector.selectFastModelId(aggregatorMixed, isAggregator = true))

        val gptOverClaude = listOf("claude-haiku-4-5", "gpt-4o-mini", "gemini-2.5-flash")
        Assert.assertEquals("gpt-4o-mini", selector.selectFastModelId(gptOverClaude, isAggregator = true))

        // 非中转站模式保持轻量关键字与版本号优先
        Assert.assertEquals("claude-haiku-4-5", selector.selectFastModelId(aggregatorMixed, isAggregator = false))

        // 预设标记透传
        Assert.assertTrue(AiProviderPresets.OPENROUTER.isAggregator)
        Assert.assertTrue(AiProviderPresets.AIHUBMIX.isAggregator)
        Assert.assertFalse(AiProviderPresets.DEEPSEEK.isAggregator)
        Assert.assertTrue(AiProviderPresets.AIHUBMIX.toOptions().isAggregator)

        Assert.assertNull(AiModelSelector.DEFAULT.selectFastModel(emptyList()))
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

    // region Provider Registry, Dialects & Thinking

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
    fun parseListModels_extractsMetadataAndFamilyCapabilities() {
        val openRouterJson = """
            {
              "data": [
                {
                  "id": "openai/o3-mini",
                  "name": "OpenAI o3-mini",
                  "context_length": 200000,
                  "supported_parameters": ["reasoning", "max_tokens"],
                  "architecture": {
                    "input_modalities": ["text"],
                    "output_modalities": ["text"]
                  }
                },
                {
                  "id": "google/gemini-2.5-flash",
                  "name": "Gemini 2.5 Flash",
                  "top_provider": { "context_length": 1000000 },
                  "architecture": {
                    "input_modalities": ["text", "image", "audio"],
                    "output_modalities": ["text"]
                  }
                },
                {
                  "id": "deepseek-v4.1-flash",
                  "name": "DeepSeek V4.1 Flash",
                  "supported_parameters": ["temperature", "max_tokens"]
                }
              ]
            }
        """.trimIndent()
        val openAiModels = OpenAiProvider.DEFAULT.parseListModelsResponse(openRouterJson)
        Assert.assertEquals(3, openAiModels.size)
        Assert.assertEquals(200_000, openAiModels[0].contextLength)
        Assert.assertTrue(openAiModels[0].supportsThinking)
        Assert.assertEquals(1_000_000, openAiModels[1].contextLength)
        Assert.assertTrue(openAiModels[1].supportsThinking)
        Assert.assertEquals(setOf(AiModality.TEXT, AiModality.IMAGE, AiModality.AUDIO), openAiModels[1].inputModalities)
        Assert.assertTrue(openAiModels[2].supportsThinking)
        Assert.assertEquals(setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH), openAiModels[2].supportedThinkingLevels)

        val googleJson = """
            {
              "models": [
                {"name": "models/gemini-3.8-flash", "displayName": "Gemini 3.8 Flash", "inputTokenLimit": 1048576, "thinking": true},
                {"name": "models/gemini-2.0-flash", "displayName": "Gemini 2.0 Flash", "inputTokenLimit": 1048576, "thinking": false}
              ]
            }
        """.trimIndent()
        val googleModels = GoogleProvider.DEFAULT.parseListModelsResponse(googleJson)
        Assert.assertEquals(2, googleModels.size)
        Assert.assertTrue(googleModels[0].supportsThinking)
        Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), googleModels[0].supportedThinkingLevels)
        Assert.assertFalse(googleModels[1].supportsThinking)

        val anthropicJson = """
            {
              "data": [
                {"id": "claude-sonnet-4-6", "display_name": "Claude Sonnet 4.6", "max_input_tokens": 200000, "capabilities": {"thinking": {"supported": true}}},
                {"id": "claude-3-haiku-20240307", "display_name": "Claude 3 Haiku"}
              ]
            }
        """.trimIndent()
        val anthropicModels = AnthropicProvider.DEFAULT.parseListModelsResponse(anthropicJson)
        Assert.assertEquals(2, anthropicModels.size)
        Assert.assertTrue(anthropicModels[0].supportsThinking)
        Assert.assertEquals(200_000, anthropicModels[0].contextLength)
        Assert.assertFalse(anthropicModels[1].supportsThinking)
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
    fun buildChatRequest_appliesConservativeThinkingAcrossProtocols() {
        val chatReq = AiChatRequest(messages = listOf(AiMessage(AiRole.USER, "hi")))

        // 1. Google Gemini
        val gProvider = AiProviderPresets.GOOGLE.toOptions(apiKey = "AIza-test")
        val g25Flash = JsonService.read<JsonObject>(GoogleProvider.DEFAULT.buildChatRequest(gProvider, AiModelOptions(id = "gemini-2.5-flash"), chatReq).body!!)
        Assert.assertEquals(0, g25Flash["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject["thinkingBudget"]!!.jsonPrimitive.intOrNull)

        val g25Pro = JsonService.read<JsonObject>(GoogleProvider.DEFAULT.buildChatRequest(gProvider, AiModelOptions(id = "gemini-2.5-pro"), chatReq).body!!)
        Assert.assertEquals(128, g25Pro["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject["thinkingBudget"]!!.jsonPrimitive.intOrNull)

        val g30Flash = JsonService.read<JsonObject>(GoogleProvider.DEFAULT.buildChatRequest(gProvider, AiModelOptions(id = "gemini-3.0-flash"), chatReq).body!!)
        val g30Thinking = g30Flash["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject
        Assert.assertEquals("minimal", g30Thinking["thinkingLevel"]!!.jsonPrimitive.contentOrNull)
        Assert.assertFalse(g30Thinking.containsKey("thinkingBudget"))

        val g38FlashAuto = JsonService.read<JsonObject>(GoogleProvider.DEFAULT.buildChatRequest(gProvider, AiModelOptions(id = "gemini-3.8-flash"), chatReq).body!!)
        val g38AutoThinking = g38FlashAuto["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject
        Assert.assertEquals("low", g38AutoThinking["thinkingLevel"]!!.jsonPrimitive.contentOrNull)
        Assert.assertFalse(g38AutoThinking.containsKey("thinkingBudget"))

        val g38FlashNone = JsonService.read<JsonObject>(GoogleProvider.DEFAULT.buildChatRequest(gProvider, AiModelOptions(id = "gemini-3.8-flash", thinkingLevel = AiThinkingLevel.NONE), chatReq).body!!)
        Assert.assertEquals("low", g38FlashNone["generationConfig"]!!.jsonObject["thinkingConfig"]!!.jsonObject["thinkingLevel"]!!.jsonPrimitive.contentOrNull)

        val g20Flash = JsonService.read<JsonObject>(GoogleProvider.DEFAULT.buildChatRequest(gProvider, AiModelOptions(id = "gemini-2.0-flash"), chatReq).body!!)
        Assert.assertNull(g20Flash["generationConfig"])

        // 2. OpenAI & compatible channels
        val officialOpenAi = AiProviderPresets.OPENAI.toOptions(apiKey = "sk-test")
        val oaiGpt5 = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(officialOpenAi, AiModelOptions(id = "gpt-5-mini"), chatReq).body!!)
        Assert.assertEquals("low", oaiGpt5["reasoning_effort"]?.jsonPrimitive?.contentOrNull)

        val deepSeekProvider = AiProviderPresets.DEEPSEEK.toOptions(apiKey = "sk-ds")
        val dsReasonerAuto = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(deepSeekProvider, AiModelOptions(id = "deepseek-reasoner"), chatReq).body!!)
        Assert.assertEquals("enabled", dsReasonerAuto["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertEquals("low", dsReasonerAuto["reasoning_effort"]!!.jsonPrimitive.contentOrNull)

        val dsReasonerNone = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(deepSeekProvider, AiModelOptions(id = "deepseek-reasoner", thinkingLevel = AiThinkingLevel.NONE), chatReq).body!!)
        Assert.assertEquals("enabled", dsReasonerNone["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertEquals("low", dsReasonerNone["reasoning_effort"]!!.jsonPrimitive.contentOrNull)

        val dsReasonerHigh = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(deepSeekProvider, AiModelOptions(id = "deepseek-reasoner", thinkingLevel = AiThinkingLevel.HIGH), chatReq).body!!)
        Assert.assertEquals("enabled", dsReasonerHigh["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertEquals("high", dsReasonerHigh["reasoning_effort"]!!.jsonPrimitive.contentOrNull)

        val dsFlashAuto = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(deepSeekProvider, AiModelOptions(id = "deepseek-flash"), chatReq).body!!)
        Assert.assertEquals("disabled", dsFlashAuto["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertFalse(dsFlashAuto.containsKey("reasoning_effort"))

        val dsFlashLow = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(deepSeekProvider, AiModelOptions(id = "deepseek-flash", thinkingLevel = AiThinkingLevel.LOW), chatReq).body!!)
        Assert.assertEquals("enabled", dsFlashLow["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertEquals("low", dsFlashLow["reasoning_effort"]!!.jsonPrimitive.contentOrNull)

        val dsFlashHigh = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(deepSeekProvider, AiModelOptions(id = "deepseek-flash", thinkingLevel = AiThinkingLevel.HIGH), chatReq).body!!)
        Assert.assertEquals("enabled", dsFlashHigh["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertEquals("high", dsFlashHigh["reasoning_effort"]!!.jsonPrimitive.contentOrNull)

        val aihubmixProvider = AiProviderPresets.AIHUBMIX.toOptions(apiKey = "sk-hub")
        val hubDeepSeekAuto = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(aihubmixProvider, AiModelOptions(id = "deepseek-v4.1-flash"), chatReq).body!!)
        Assert.assertEquals("disabled", hubDeepSeekAuto["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertFalse(hubDeepSeekAuto.containsKey("reasoning_effort"))

        val hubDeepSeekNone = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(aihubmixProvider, AiModelOptions(id = "deepseek-v4.1-flash", thinkingLevel = AiThinkingLevel.NONE), chatReq).body!!)
        Assert.assertEquals("disabled", hubDeepSeekNone["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertFalse(hubDeepSeekNone.containsKey("reasoning_effort"))

        val hubDeepSeekHigh = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(aihubmixProvider, AiModelOptions(id = "deepseek-v4.1-flash", thinkingLevel = AiThinkingLevel.HIGH), chatReq).body!!)
        Assert.assertEquals("enabled", hubDeepSeekHigh["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertEquals("high", hubDeepSeekHigh["reasoning_effort"]!!.jsonPrimitive.contentOrNull)

        val unknownRelay = AiProviderOptions(id = "relay", protocol = AiProtocol.OPENAI, baseUrl = "https://example.invalid/v1", apiKey = "sk-x")
        val relayAuto = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(unknownRelay, AiModelOptions(id = "o3-mini"), chatReq).body!!)
        Assert.assertFalse(relayAuto.containsKey("reasoning_effort"))
        val relayHigh = JsonService.read<JsonObject>(OpenAiProvider.DEFAULT.buildChatRequest(unknownRelay, AiModelOptions(id = "o3-mini", thinkingLevel = AiThinkingLevel.HIGH), chatReq).body!!)
        Assert.assertEquals("high", relayHigh["reasoning_effort"]?.jsonPrimitive?.contentOrNull)

        // 3. Anthropic
        val antProvider = AiProviderPresets.ANTHROPIC.toOptions(apiKey = "sk-ant")
        val antHaiku = JsonService.read<JsonObject>(AnthropicProvider.DEFAULT.buildChatRequest(antProvider, AiModelOptions(id = "claude-haiku-4-5"), chatReq).body!!)
        Assert.assertEquals("disabled", antHaiku["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)

        val antAdaptive = JsonService.read<JsonObject>(AnthropicProvider.DEFAULT.buildChatRequest(antProvider, AiModelOptions(id = "claude-sonnet-4-6"), chatReq).body!!)
        Assert.assertEquals("adaptive", antAdaptive["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertEquals("low", antAdaptive["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.contentOrNull)

        val antHigh = JsonService.read<JsonObject>(AnthropicProvider.DEFAULT.buildChatRequest(antProvider, AiModelOptions(id = "claude-haiku-4-5", thinkingLevel = AiThinkingLevel.HIGH), chatReq).body!!)
        Assert.assertEquals("enabled", antHigh["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.contentOrNull)
        Assert.assertEquals(8192, antHigh["thinking"]!!.jsonObject["budget_tokens"]!!.jsonPrimitive.intOrNull)

        // 4. Ollama
        val ollamaProvider = AiProviderPresets.OLLAMA.toOptions()
        val ollamaQwenAuto = JsonService.read<JsonObject>(OllamaProvider.DEFAULT.buildChatRequest(ollamaProvider, AiModelOptions(id = "qwen3:8b"), chatReq).body!!)
        Assert.assertEquals(false, ollamaQwenAuto["think"]!!.jsonPrimitive.booleanOrNull)

        val ollamaQwenHigh = JsonService.read<JsonObject>(OllamaProvider.DEFAULT.buildChatRequest(ollamaProvider, AiModelOptions(id = "qwen3:8b", thinkingLevel = AiThinkingLevel.HIGH), chatReq).body!!)
        Assert.assertEquals(true, ollamaQwenHigh["think"]!!.jsonPrimitive.booleanOrNull)

        val ollamaGptOssAuto = JsonService.read<JsonObject>(OllamaProvider.DEFAULT.buildChatRequest(ollamaProvider, AiModelOptions(id = "gpt-oss:20b"), chatReq).body!!)
        Assert.assertEquals("low", ollamaGptOssAuto["think"]!!.jsonPrimitive.contentOrNull)

        val ollamaPlain = JsonService.read<JsonObject>(OllamaProvider.DEFAULT.buildChatRequest(ollamaProvider, AiModelOptions(id = "qwen2.5:7b"), chatReq).body!!)
        Assert.assertFalse(ollamaPlain.containsKey("think"))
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
