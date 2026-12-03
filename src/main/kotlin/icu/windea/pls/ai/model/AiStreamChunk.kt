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

/**
 * 协议中立的统一流式响应事件。
 */
sealed interface AiStreamChunk {
    /** 文本增量内容。 */
    data class TextDelta(val text: String) : AiStreamChunk

    /** 推理/思考过程增量内容。 */
    data class ThinkingDelta(val text: String) : AiStreamChunk

    /** Token 用量上报。 */
    data class Usage(val usage: AiUsage) : AiStreamChunk

    /** 响应流结束事件。 */
    data class Finish(
        val reason: AiFinishReason = AiFinishReason.STOP,
        val usage: AiUsage? = null,
    ) : AiStreamChunk

    /** 流内错误事件。 */
    data class Error(val error: AiError) : AiStreamChunk
}
