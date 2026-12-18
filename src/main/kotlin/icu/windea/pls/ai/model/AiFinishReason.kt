package icu.windea.pls.ai.model

/**
 * 协议中立的流式结束原因。
 */
enum class AiFinishReason {
    STOP,
    LENGTH,
    CONTENT_FILTER,
    ERROR,
    UNKNOWN,
}
