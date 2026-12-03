package icu.windea.pls.ai.transport

import icu.windea.pls.ai.model.AiStreamChunk

/**
 * 流式响应分帧格式。
 */
enum class AiStreamFraming {
    SSE,
    NDJSON,
}

/**
 * 协议级有状态流式帧解码器。
 *
 * 每次流式调用创建一个独立实例，将分帧后的数据负载解码为统一的 [AiStreamChunk] 列表。
 */
interface AiStreamDecoder {
    val framing: AiStreamFraming

    /** 解码单帧文本负载；[eventType] 仅在 SSE 存在 `event:` 字段时非空。 */
    fun decode(data: String, eventType: String? = null): List<AiStreamChunk>

    /** 解码单个 [SseEvent]。 */
    fun decode(event: SseEvent): List<AiStreamChunk> = decode(event.data, event.event)

    /** 响应流正常关闭时补齐尾部的结束或汇总事件（实现应保持幂等）。 */
    fun onClosed(): List<AiStreamChunk> = emptyList()
}
