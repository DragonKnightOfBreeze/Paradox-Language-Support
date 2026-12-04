package icu.windea.pls.ai.model

/**
 * 协议中立的 AI 对话消息。
 *
 * @property role 消息角色。
 * @property content 消息文本内容。
 */
data class AiMessage(
    val role: AiRole,
    val content: String,
)
