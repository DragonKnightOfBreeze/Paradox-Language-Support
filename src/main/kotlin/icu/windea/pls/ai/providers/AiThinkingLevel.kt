package icu.windea.pls.ai.providers

import kotlinx.serialization.Serializable

/**
 * 模型的思考/推理强度配置等级。
 *
 * - [AUTO] 表示由对应协议适配器按保守安全策略自动处理（默认优先关闭思考或降至模型允许的安全最低等级）。
 * - [NONE] 表示显式请求关闭思考（若模型不允许彻底关闭则保守裁剪为最低可用等级）。
 * - [MINIMAL]、[LOW]、[MEDIUM]、[HIGH] 表示显式请求的推理强度等级。
 */
@Serializable
enum class AiThinkingLevel(val displayName: String) {
    AUTO("Auto"),
    NONE("None"),
    MINIMAL("Minimal"),
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
}
