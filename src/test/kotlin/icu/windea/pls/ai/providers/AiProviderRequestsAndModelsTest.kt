package icu.windea.pls.ai.providers

import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.core.data.JsonService
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 验证四套协议请求构造、模型列表解析、预设与 [AiModelSelector] 启发式选择逻辑。
 *
 * @see AiProviders
 * @see AiProviderPresets
 * @see AiModelSelector
 */
@RunWith(JUnit4::class)
class AiProviderRequestsAndModelsTest {
    // region Presets & API Key Resolution

    @Test
    fun presets_coverMajorProtocolsAndMetadata() {
        val ids = AiProviderPresets.all.map { it.id }.toSet()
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
        val provider = AiProviders.get(AiProtocol.OPENAI)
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
        val provider = AiProviders.get(AiProtocol.ANTHROPIC)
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
        val provider = AiProviders.get(AiProtocol.GOOGLE)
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
        val provider = AiProviders.get(AiProtocol.OLLAMA)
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
    fun providers_supportNonSingletonConstructorInjection() {
        val customTransport = icu.windea.pls.ai.transport.AiHttpTransport(defaultMaxRetries = 0)
        val openAi = OpenAiProvider(customTransport)
        Assert.assertSame(customTransport, openAi.defaultTransport)

        val resolved = AiProviders.get(AiProtocol.GOOGLE, customTransport)
        Assert.assertTrue(resolved is GoogleProvider)
        Assert.assertSame(customTransport, resolved.defaultTransport)
        Assert.assertNotSame(AiProviders.get(AiProtocol.GOOGLE), resolved)
    }

    // endregion
}
