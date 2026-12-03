package icu.windea.pls.ai.providers

import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import icu.windea.pls.ai.transport.AiHttpTransport

/**
 * [AiProvider] 注册与协议分派入口。
 */
object AiProviders {
    private val logger = logger<AiProviders>()

    val defaultProviders: Map<AiProtocol, AiProvider> = mapOf(
        AiProtocol.OPENAI to OpenAiProvider.DEFAULT,
        AiProtocol.ANTHROPIC to AnthropicProvider.DEFAULT,
        AiProtocol.GOOGLE to GoogleProvider.DEFAULT,
        AiProtocol.OLLAMA to OllamaProvider.DEFAULT,
    )

    /** 根据底层 [protocol] 获取对应的无状态 [AiProvider] 实例，支持传入自定义 [providers] 映射覆盖。 */
    fun get(
        protocol: AiProtocol,
        providers: Map<AiProtocol, AiProvider> = defaultProviders,
    ): AiProvider {
        val provider = providers[protocol] ?: defaultProviders.getValue(protocol)
        logger.debug { "[AI PROVIDERS] Dispatched protocol=${protocol.name} -> ${provider::class.java.simpleName}" }
        return provider
    }

    /** 根据底层 [protocol] 与指定 [transport] 构造或获取无状态 [AiProvider] 实例。 */
    fun get(
        protocol: AiProtocol,
        transport: AiHttpTransport,
    ): AiProvider {
        if (transport === AiHttpTransport.DEFAULT) return get(protocol)
        val provider = when (protocol) {
            AiProtocol.OPENAI -> OpenAiProvider(transport)
            AiProtocol.ANTHROPIC -> AnthropicProvider(transport)
            AiProtocol.GOOGLE -> GoogleProvider(transport)
            AiProtocol.OLLAMA -> OllamaProvider(transport)
        }
        logger.debug { "[AI PROVIDERS] Created custom-transport provider for protocol=${protocol.name} -> ${provider::class.java.simpleName}" }
        return provider
    }
}
