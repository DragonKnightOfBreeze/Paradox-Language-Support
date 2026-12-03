package icu.windea.pls.ai.model

import kotlinx.serialization.json.JsonObject

/**
 * 协议中立的 AI 对话请求。
 *
 * @property messages 对话消息列表。
 * @property systemPrompt 可选系统提示词；若非空，各协议适配器会将其置入首条系统消息或协议顶层系统字段。
 * @property temperature 可选采样温度覆盖。
 * @property maxTokens 可选最大输出 Token 上限覆盖。
 * @property customHeaders 请求级自定义 HTTP 请求头。
 * @property extraBody 请求级额外 JSON 请求体参数。
 */
data class AiChatRequest(
    val messages: List<AiMessage>,
    val systemPrompt: String? = null,
    val temperature: Double? = null,
    val maxTokens: Int? = null,
    val customHeaders: Map<String, String> = emptyMap(),
    val extraBody: JsonObject? = null,
)
