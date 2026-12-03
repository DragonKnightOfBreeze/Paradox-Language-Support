package icu.windea.pls.ai.providers

import kotlinx.serialization.Serializable

/**
 * 在线拉取或手动登记的 AI 模型描述符。
 *
 * @property id 传给服务端接口的模型标识符。
 * @property displayName 面向用户展示的名称，默认回退为 [id]。
 * @property supportsThinking 模型是否支持推理/思考输出。
 * @property supportedThinkingLevels 模型允许或推断支持的思考等级集合。
 * @property contextLength 模型上下文窗口长度（若服务端有上报）。
 * @property inputModalities 模型支持的输入模态集合，默认仅包含 [AiModality.TEXT]。
 * @property outputModalities 模型支持的输出模态集合，默认仅包含 [AiModality.TEXT]。
 */
@Serializable
data class AiModelDescriptor(
    val id: String,
    val displayName: String = id,
    val supportsThinking: Boolean = false,
    val supportedThinkingLevels: Set<AiThinkingLevel> = emptySet(),
    val contextLength: Int? = null,
    val inputModalities: Set<AiModality> = DEFAULT_MODALITIES,
    val outputModalities: Set<AiModality> = DEFAULT_MODALITIES,
) {
    /** 投影为默认不可变 [AiModelOptions]。 */
    fun toOptions(
        temperature: Double? = null,
        maxTokens: Int? = null,
        thinkingLevel: AiThinkingLevel = AiThinkingLevel.AUTO,
    ): AiModelOptions {
        return AiModelOptions(
            id = id,
            displayName = displayName,
            temperature = temperature,
            maxTokens = maxTokens,
            supportsThinking = supportsThinking,
            supportedThinkingLevels = supportedThinkingLevels,
            thinkingLevel = thinkingLevel,
            contextLength = contextLength,
            inputModalities = inputModalities.ifEmpty { DEFAULT_MODALITIES },
            outputModalities = outputModalities.ifEmpty { DEFAULT_MODALITIES },
        )
    }

    companion object {
        @JvmField
        val DEFAULT_MODALITIES: Set<AiModality> = setOf(AiModality.TEXT)
    }
}
