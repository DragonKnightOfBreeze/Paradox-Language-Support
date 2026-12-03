package icu.windea.pls.ai.providers

import kotlinx.serialization.json.JsonObject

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
