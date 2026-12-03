package icu.windea.pls.ai.providers

import kotlinx.serialization.Serializable

/**
 * AI 模型支持的输入或输出模态类型。
 *
 * 当前版本仅在模型元数据层面提取与持久化记录，运行期请求与响应仍默认仅使用 [TEXT]。
 */
@Serializable
enum class AiModality {
    TEXT,
    IMAGE,
    AUDIO,
    VIDEO,
}
