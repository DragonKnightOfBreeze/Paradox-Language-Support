package icu.windea.pls.ai.providers

/**
 * 轻量模型厂商方言契约，用于封装跨兼容渠道复用的模型能力推断与思考参数格式方言。
 *
 * @see AiProvider
 */
interface AiModelDialect {
    /** 判断当前方言是否适用于归一化后的模型 ID [normalizedModelId] 与可选端点主机 [providerHost]。 */
    fun matches(normalizedModelId: String, providerHost: String? = null): Boolean

    /** 根据归一化模型 ID 推断思考能力与支持的思考等级；不匹配时返回 `null`。 */
    fun inferThinking(normalizedModelId: String): AiModelThinkingCapability?

    /** 可选在 OpenAI 兼容请求下生成厂商专属思考控制参数；返回 `null` 时由协议适配器按默认策略处理。 */
    fun buildOpenAiThinkingParams(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
        effectiveSupportsThinking: Boolean,
        effectiveSupportedLevels: Set<AiThinkingLevel>,
    ): AiOpenAiThinkingRequestParams? = null
}
