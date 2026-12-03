package icu.windea.pls.ai.providers

import kotlinx.serialization.Serializable

/**
 * 支持的底层 AI 传输协议枚举。
 *
 * 协议仅决定请求体组装、鉴权头格式、模型列表拉取接口与流式响应解码规则，不与具体厂商绑定。
 */
@Serializable
enum class AiProtocol(
    val displayName: String,
) {
    /** OpenAI Chat Completions 兼容协议。 */
    OPENAI("OpenAI Compatible"),

    /** Anthropic Messages 协议。 */
    ANTHROPIC("Anthropic"),

    /** Google Gemini 原生接口协议。 */
    GOOGLE("Google Gemini"),

    /** Ollama 本地原生协议。 */
    OLLAMA("Ollama"),
}
