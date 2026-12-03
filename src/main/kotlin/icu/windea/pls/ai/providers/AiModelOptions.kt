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
 * @property supportedThinkingLevels 模型允许或推断支持的思考等级集合。
 * @property thinkingLevel 当前配置的思考等级，默认 [AiThinkingLevel.AUTO] 按安全最低/关闭策略处理。
 * @property contextLength 模型上下文窗口长度（若已知）。
 * @property inputModalities 模型支持的输入模态集合。
 * @property outputModalities 模型支持的输出模态集合。
 * @property customHeaders 模型级自定义 HTTP 请求头。
 * @property extraBody 模型级额外 JSON 请求体参数。
 */
data class AiModelOptions(
    val id: String,
    val displayName: String = id,
    val temperature: Double? = null,
    val maxTokens: Int? = null,
    val supportsThinking: Boolean = false,
    val supportedThinkingLevels: Set<AiThinkingLevel> = emptySet(),
    val thinkingLevel: AiThinkingLevel = AiThinkingLevel.AUTO,
    val contextLength: Int? = null,
    val inputModalities: Set<AiModality> = AiModelDescriptor.DEFAULT_MODALITIES,
    val outputModalities: Set<AiModality> = AiModelDescriptor.DEFAULT_MODALITIES,
    val customHeaders: Map<String, String> = emptyMap(),
    val extraBody: JsonObject? = null,
)
