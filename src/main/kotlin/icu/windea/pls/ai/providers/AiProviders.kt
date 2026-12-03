package icu.windea.pls.ai.providers

/**
 * [AiProvider] 注册与协议分派入口。
 */
object AiProviders {
    /** 根据底层 [protocol] 获取对应的无状态 [AiProvider] 实例。 */
    fun get(protocol: AiProtocol): AiProvider {
        return when (protocol) {
            AiProtocol.OPENAI -> OpenAiProvider
            AiProtocol.ANTHROPIC -> AnthropicProvider
            AiProtocol.GOOGLE -> GoogleProvider
            AiProtocol.OLLAMA -> OllamaProvider
        }
    }
}
