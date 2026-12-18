package icu.windea.pls.ai.model

/**
 * AI 对话消息角色。
 */
enum class AiRole(val wireName: String) {
    SYSTEM("system"),
    USER("user"),
    ASSISTANT("assistant"),
}
