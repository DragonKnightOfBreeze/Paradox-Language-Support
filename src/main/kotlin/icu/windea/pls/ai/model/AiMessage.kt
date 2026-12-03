package icu.windea.pls.ai.model

/**
 * AI 对话消息角色。
 */
enum class AiRole(val wireName: String) {
    SYSTEM("system"),
    USER("user"),
    ASSISTANT("assistant"),
}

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
