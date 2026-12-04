package icu.windea.pls.ai.providers

import icu.windea.pls.ai.providers.presets.AiProviderPresets

/**
 * [AiProviderPreset] 注册入口。
 *
 * @see AiProviderPreset
 */
object AiProviderPresetRegistry {
    val entries: List<AiProviderPreset> = listOf(
        AiProviderPresets.OPENAI,
        AiProviderPresets.ANTHROPIC,
        AiProviderPresets.GOOGLE,
        AiProviderPresets.DEEPSEEK,
        AiProviderPresets.KIMI,
        AiProviderPresets.GLM,
        AiProviderPresets.QWEN,
        AiProviderPresets.OPENROUTER,
        AiProviderPresets.AIHUBMIX,
        AiProviderPresets.OLLAMA,
    )

    fun findById(id: String): AiProviderPreset? {
        return entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }

    @Suppress("unused")
    fun forProtocol(protocol: AiProtocol): List<AiProviderPreset> {
        return entries.filter { it.protocol == protocol }
    }
}
