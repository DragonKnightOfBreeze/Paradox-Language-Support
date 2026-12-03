package icu.windea.pls.ai.prompts

import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole

/**
 * 拼装完成并可直接下发至传输层的通用系统/用户提示词对。
 *
 * @property systemPrompt 系统提示词（静态前缀在前以利于提示词缓存，动态任务/全局指令在后）。
 * @property userPrompt 用户消息（包含上下文、按需语法规则与待处理负载）。
 */
data class AiPromptMessages(
    val systemPrompt: String,
    val userPrompt: String,
) {
    /** 转换为协议中立的 [AiChatRequest]。 */
    fun toChatRequest(): AiChatRequest {
        return AiChatRequest(
            messages = listOf(AiMessage(AiRole.USER, userPrompt)),
            systemPrompt = systemPrompt,
        )
    }
}
