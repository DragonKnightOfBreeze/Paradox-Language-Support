package icu.windea.pls.ai.providers

import kotlinx.serialization.Serializable
import icu.windea.pls.ai.providers.dialects.AiModelDialect

/**
 * 支持的底层 AI 传输协议枚举。
 *
 * 协议仅决定请求体组装、鉴权头格式、模型列表拉取接口与流式响应解码规则，不与具体厂商绑定；
 * 厂商或渠道的细粒度思考参数方言由 [AiModelDialect] 与预设选项配合处理。
 *
 * @property displayName 在设置与选择界面中展示的协议名称。
 *
 * @see AiProvider
 * @see AiProviders
 */
@Serializable
enum class AiProtocol(
    val displayName: String,
) {
    /**
     * OpenAI Chat Completions 兼容协议。
     *
     * 参考文档：
     * - [OpenAI Chat Completions API](https://platform.openai.com/docs/api-reference/chat)
     */
    OPENAI("OpenAI Compatible"),

    /**
     * Anthropic Messages 协议。
     *
     * 参考文档：
     * - [Anthropic Messages API](https://docs.anthropic.com/en/api/messages)
     */
    ANTHROPIC("Anthropic"),

    /**
     * Google Gemini 原生接口协议。
     *
     * 参考文档：
     * - [Google Gemini API](https://ai.google.dev/api/generate-content)
     */
    GOOGLE("Google Gemini"),

    /**
     * Ollama 本地原生协议。
     *
     * 参考文档：
     * - [Ollama API Docs](https://ollama.com/docs)
     */
    OLLAMA("Ollama"),
}
