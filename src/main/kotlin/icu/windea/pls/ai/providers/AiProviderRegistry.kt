package icu.windea.pls.ai.providers

import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import icu.windea.pls.ai.providers.providers.AnthropicProvider
import icu.windea.pls.ai.providers.providers.GoogleProvider
import icu.windea.pls.ai.providers.providers.OllamaProvider
import icu.windea.pls.ai.providers.providers.OpenAiProvider
import icu.windea.pls.ai.transport.AiHttpTransport

/**
 * [AiProvider] 注册与协议分派入口。
 *
 * @see AiProvider
 * @see AiProtocol
 */
object AiProviderRegistry {
    private val logger = logger<AiProviderRegistry>()

    val entries: Map<AiProtocol, AiProvider> = mapOf(
        AiProtocol.OPENAI to OpenAiProvider.DEFAULT,
        AiProtocol.ANTHROPIC to AnthropicProvider.DEFAULT,
        AiProtocol.GOOGLE to GoogleProvider.DEFAULT,
        AiProtocol.OLLAMA to OllamaProvider.DEFAULT,
    )

    /** 根据底层 [protocol] 获取对应的无状态 [AiProvider] 实例，支持传入自定义 [providers] 映射覆盖。 */
    fun get(
        protocol: AiProtocol,
        providers: Map<AiProtocol, AiProvider> = entries,
    ): AiProvider {
        val provider = providers[protocol] ?: entries.getValue(protocol)
        logger.debug { "[AI PROVIDERS] Dispatched protocol=${protocol.name} -> ${provider::class.java.simpleName}" }
        return provider
    }

    /** 根据底层 [protocol] 与指定 [transport] 构造或获取无状态 [AiProvider] 实例，支持传入自定义 [providers] 映射覆盖。 */
    fun get(
        protocol: AiProtocol,
        transport: AiHttpTransport,
        providers: Map<AiProtocol, AiProvider> = entries,
    ): AiProvider {
        val base = get(protocol, providers)
        if (transport === base.defaultTransport) return base
        val adapted = base.withTransport(transport)
        logger.debug { "[AI PROVIDERS] Created custom-transport provider for protocol=${protocol.name} -> ${adapted::class.java.simpleName}" }
        return adapted
    }
}
