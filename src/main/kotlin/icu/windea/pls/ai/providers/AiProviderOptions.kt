package icu.windea.pls.ai.providers

import kotlinx.serialization.json.JsonObject

/**
 * 无状态 [AiProvider] 运行期使用的不可变提供商配置参数。
 *
 * @property id 渠道稳定标识符。
 * @property name 渠道展示名称。
 * @property protocol 底层使用的通信协议。
 * @property baseUrl API 基础端点地址。
 * @property apiKey 显式配置的密钥文本；为空时可回退至 [apiKeyEnvNames]。
 * @property apiKeyEnvNames 按优先级排列的候选环境变量名列表。
 * @property isAggregator 是否为多模型聚合中转服务商（影响自动快速模型选型策略）。
 * @property customHeaders 渠道级自定义 HTTP 请求头。
 * @property extraBody 渠道级额外 JSON 请求体参数。
 * @property connectTimeoutMs 连接超时毫秒数。
 * @property requestTimeoutMs 单次请求或流式读取超时毫秒数。
 * @property maxRetries 可重试故障的最大退避重试次数。
 */
data class AiProviderOptions(
    val id: String,
    val name: String = id,
    val protocol: AiProtocol,
    val baseUrl: String,
    val apiKey: String? = null,
    val apiKeyEnvNames: List<String> = emptyList(),
    val isAggregator: Boolean = false,
    val customHeaders: Map<String, String> = emptyMap(),
    val extraBody: JsonObject? = null,
    val connectTimeoutMs: Long = 15_000L,
    val requestTimeoutMs: Long = 120_000L,
    val maxRetries: Int = 3,
) {
    /** 解析最终生效的 API Key：优先使用显式非空值，其次按顺序查找 [apiKeyEnvNames]。 */
    fun resolveApiKey(environment: Map<String, String> = System.getenv()): String? {
        apiKey?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        for (envName in apiKeyEnvNames) {
            val trimmedName = envName.trim()
            if (trimmedName.isEmpty()) continue
            val envValue = environment[trimmedName]?.trim()
            if (!envValue.isNullOrEmpty()) return envValue
        }
        return null
    }
}

/**
 * 无状态 [AiProvider] 运行期使用的不可变模型配置参数。
 *
 * @property id 模型标识符。
 * @property displayName 模型展示名称。
 * @property temperature 可选默认采样温度。
 * @property maxTokens 可选默认最大输出 Token 上限。
 * @property supportsThinking 模型是否支持推理/思考输出。
 * @property customHeaders 模型级自定义 HTTP 请求头。
 * @property extraBody 模型级额外 JSON 请求体参数。
 */
data class AiModelOptions(
    val id: String,
    val displayName: String = id,
    val temperature: Double? = null,
    val maxTokens: Int? = null,
    val supportsThinking: Boolean = false,
    val customHeaders: Map<String, String> = emptyMap(),
    val extraBody: JsonObject? = null,
)
