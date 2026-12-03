package icu.windea.pls.ai.providers

/**
 * 内置 AI 服务提供商预设描述。
 *
 * @property id 预设唯一标识符。
 * @property name 展示名称。
 * @property protocol 所使用的底层协议。
 * @property defaultBaseUrl 默认基础端点地址。
 * @property apiKeyEnvNames 候选环境变量名列表（按优先级排序）。
 * @property requiresApiKey 是否常规要求提供 API Key。
 * @property isAggregator 是否为多模型聚合中转服务商。
 * @property consoleUrl 可选 API Key / 控制台管理页面地址。
 * @property billingUrl 可选计费 / 充值页面地址。
 */
data class AiProviderPreset(
    val id: String,
    val name: String,
    val protocol: AiProtocol,
    val defaultBaseUrl: String,
    val apiKeyEnvNames: List<String> = emptyList(),
    val requiresApiKey: Boolean = true,
    val isAggregator: Boolean = false,
    val consoleUrl: String? = null,
    val billingUrl: String? = null,
) {
    /** 基于当前预设创建运行期 [AiProviderOptions]。 */
    fun toOptions(
        baseUrl: String = defaultBaseUrl,
        apiKey: String? = null,
        customHeaders: Map<String, String> = emptyMap(),
        maxRetries: Int = 3,
    ): AiProviderOptions {
        return AiProviderOptions(
            id = id,
            name = name,
            protocol = protocol,
            baseUrl = baseUrl,
            apiKey = apiKey,
            apiKeyEnvNames = apiKeyEnvNames,
            isAggregator = isAggregator,
            customHeaders = customHeaders,
            maxRetries = maxRetries,
        )
    }
}
