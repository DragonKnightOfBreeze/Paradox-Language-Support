package icu.windea.pls.ai.providers

/**
 * 集中声明的内置 AI 提供商预设目录。
 *
 * 覆盖主流国外官方、国内官方、聚合中转与本地 Ollama，不硬编码默认模型名；
 * 每个预设附带协议类型、默认端点、API Key 环境变量候选名，以及控制台/计费/官方文档链接。
 *
 * @see AiProviderPreset
 * @see AiProtocol
 */
object AiProviderPresets {
    /** OpenAI 官方渠道预设（[API 文档](https://platform.openai.com/docs/api-reference/chat)）。 */
    val OPENAI = AiProviderPreset(
        id = "openai",
        name = "OpenAI",
        protocol = AiProtocol.OPENAI,
        defaultBaseUrl = "https://api.openai.com/v1",
        apiKeyEnvNames = listOf("OPENAI_API_KEY"),
        consoleUrl = "https://platform.openai.com/api-keys",
        billingUrl = "https://platform.openai.com/settings/organization/billing/overview",
        docsUrl = "https://platform.openai.com/docs/api-reference/chat",
    )

    /** Anthropic 官方渠道预设（[API 文档](https://docs.anthropic.com/en/api/messages)）。 */
    val ANTHROPIC = AiProviderPreset(
        id = "anthropic",
        name = "Anthropic",
        protocol = AiProtocol.ANTHROPIC,
        defaultBaseUrl = "https://api.anthropic.com/v1",
        apiKeyEnvNames = listOf("ANTHROPIC_API_KEY"),
        consoleUrl = "https://console.anthropic.com/settings/keys",
        billingUrl = "https://console.anthropic.com/settings/billing",
        docsUrl = "https://docs.anthropic.com/en/api/messages",
    )

    /** Google Gemini 官方渠道预设（[API 文档](https://ai.google.dev/api/generate-content)）。 */
    val GOOGLE = AiProviderPreset(
        id = "google",
        name = "Google Gemini",
        protocol = AiProtocol.GOOGLE,
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        apiKeyEnvNames = listOf("GEMINI_API_KEY", "GOOGLE_API_KEY"),
        consoleUrl = "https://aistudio.google.com/apikey",
        billingUrl = "https://aistudio.google.com/usage",
        docsUrl = "https://ai.google.dev/api/generate-content",
    )

    /** DeepSeek 官方渠道预设（[API 文档](https://api-docs.deepseek.com/)）。 */
    val DEEPSEEK = AiProviderPreset(
        id = "deepseek",
        name = "DeepSeek",
        protocol = AiProtocol.OPENAI,
        defaultBaseUrl = "https://api.deepseek.com/v1",
        apiKeyEnvNames = listOf("DEEPSEEK_API_KEY", "DEEPSEEK_KEY"),
        consoleUrl = "https://platform.deepseek.com/api_keys",
        billingUrl = "https://platform.deepseek.com/top_up",
        docsUrl = "https://api-docs.deepseek.com/",
    )

    /** Kimi（Moonshot AI）官方渠道预设（[API 文档](https://platform.moonshot.cn/docs)）。 */
    val KIMI = AiProviderPreset(
        id = "kimi",
        name = "Kimi (Moonshot)",
        protocol = AiProtocol.OPENAI,
        defaultBaseUrl = "https://api.moonshot.cn/v1",
        apiKeyEnvNames = listOf("MOONSHOT_API_KEY", "KIMI_API_KEY"),
        consoleUrl = "https://platform.moonshot.cn/console/api-keys",
        billingUrl = "https://platform.moonshot.cn/console/pay",
        docsUrl = "https://platform.moonshot.cn/docs",
    )

    /** GLM（智谱 AI / BigModel）官方渠道预设（[API 文档](https://open.bigmodel.cn/dev/api)）。 */
    val GLM = AiProviderPreset(
        id = "glm",
        name = "GLM (Zhipu)",
        protocol = AiProtocol.OPENAI,
        defaultBaseUrl = "https://open.bigmodel.cn/api/paas/v4",
        apiKeyEnvNames = listOf("ZHIPU_API_KEY", "GLM_API_KEY"),
        consoleUrl = "https://open.bigmodel.cn/usercenter/apikeys",
        billingUrl = "https://open.bigmodel.cn/finance/overview",
        docsUrl = "https://open.bigmodel.cn/dev/api",
    )

    /** Qwen（阿里云百炼 / DashScope OpenAI 兼容端点）官方渠道预设（[API 文档](https://www.alibabacloud.com/help/en/model-studio/)）。 */
    val QWEN = AiProviderPreset(
        id = "qwen",
        name = "Qwen (DashScope)",
        protocol = AiProtocol.OPENAI,
        defaultBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
        apiKeyEnvNames = listOf("DASHSCOPE_API_KEY", "QWEN_API_KEY"),
        consoleUrl = "https://bailian.console.aliyun.com/",
        billingUrl = "https://billing-cost.console.aliyun.com/",
        docsUrl = "https://www.alibabacloud.com/help/en/model-studio/",
    )

    /** OpenRouter 多模型聚合平台预设（[API 文档](https://openrouter.ai/docs)）。 */
    val OPENROUTER = AiProviderPreset(
        id = "openrouter",
        name = "OpenRouter",
        protocol = AiProtocol.OPENAI,
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        apiKeyEnvNames = listOf("OPENROUTER_API_KEY"),
        isAggregator = true,
        consoleUrl = "https://openrouter.ai/keys",
        billingUrl = "https://openrouter.ai/credits",
        docsUrl = "https://openrouter.ai/docs",
    )

    /** AIHubMix 多模型聚合平台预设（[平台文档](https://aihubmix.com)）。 */
    val AIHUBMIX = AiProviderPreset(
        id = "aihubmix",
        name = "AIHubMix",
        protocol = AiProtocol.OPENAI,
        defaultBaseUrl = "https://aihubmix.com/v1",
        apiKeyEnvNames = listOf("AIHUBMIX_API_KEY"),
        isAggregator = true,
        consoleUrl = "https://aihubmix.com/token",
        billingUrl = "https://aihubmix.com/topup",
        docsUrl = "https://aihubmix.com",
    )

    /** Ollama 本地模型服务预设，默认不需要 API Key（[API 文档](https://ollama.com/docs)）。 */
    val OLLAMA = AiProviderPreset(
        id = "ollama",
        name = "Ollama",
        protocol = AiProtocol.OLLAMA,
        defaultBaseUrl = "http://localhost:11434",
        apiKeyEnvNames = listOf("OLLAMA_API_KEY"),
        requiresApiKey = false,
        docsUrl = "https://ollama.com/docs",
    )

    val all: List<AiProviderPreset> = listOf(
        OPENAI,
        ANTHROPIC,
        GOOGLE,
        DEEPSEEK,
        KIMI,
        GLM,
        QWEN,
        OPENROUTER,
        AIHUBMIX,
        OLLAMA,
    )

    fun findById(id: String): AiProviderPreset? {
        return all.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }

    @Suppress("unused")
    fun forProtocol(protocol: AiProtocol): List<AiProviderPreset> {
        return all.filter { it.protocol == protocol }
    }
}
