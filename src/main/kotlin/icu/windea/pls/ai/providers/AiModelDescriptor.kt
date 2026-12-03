package icu.windea.pls.ai.providers

import kotlinx.serialization.Serializable

/**
 * 在线拉取或手动登记的 AI 模型描述符。
 *
 * @property id 传给服务端接口的模型标识符。
 * @property displayName 面向用户展示的名称，默认回退为 [id]。
 * @property supportsThinking 模型是否显式支持推理/思考输出。
 * @property contextLength 模型上下文窗口长度（若服务端有上报）。
 */
@Serializable
data class AiModelDescriptor(
    val id: String,
    val displayName: String = id,
    val supportsThinking: Boolean = false,
    val contextLength: Int? = null,
)
