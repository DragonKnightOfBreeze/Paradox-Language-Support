package icu.windea.pls.ai.transport

/**
 * 传输无关的 Server-Sent Events（SSE）事件帧。
 *
 * @property event 事件类型（来自 `event:` 字段）。
 * @property data 事件负载文本（来自一个或多个 `data:` 字段并按 `\n` 拼接）。
 * @property id 事件编号（来自 `id:` 字段）。
 * @property retry 服务端建议的重连间隔毫秒数（来自 `retry:` 字段）。
 */
data class SseEvent(
    val event: String? = null,
    val data: String,
    val id: String? = null,
    val retry: Long? = null,
)

/**
 * 传输无关的增量 SSE 行分帧器。
 *
 * 按行喂入响应流文本，在遇到空行或流结束时产出完整 [SseEvent]。
 */
class SseParser {
    private var isFirstLine = true
    private var currentEvent: String? = null
    private var currentId: String? = null
    private var currentRetry: Long? = null
    private val dataLines = mutableListOf<String>()

    /** 喂入单行文本（不含换行符）；若触发事件边界则返回完整 [SseEvent]，否则返回 `null`。 */
    fun feedLine(rawLine: String): SseEvent? {
        val line = if (isFirstLine) {
            isFirstLine = false
            rawLine.removePrefix("\uFEFF")
        } else {
            rawLine
        }.trimEnd('\r')

        if (line.isEmpty()) {
            return dispatch()
        }
        // SSE 注释行以冒号开头，直接忽略
        if (line.startsWith(':')) {
            return null
        }

        val colonIndex = line.indexOf(':')
        val field: String
        val value: String
        if (colonIndex == -1) {
            field = line
            value = ""
        } else {
            field = line.substring(0, colonIndex)
            val rawValue = line.substring(colonIndex + 1)
            value = if (rawValue.startsWith(' ')) rawValue.substring(1) else rawValue
        }

        when (field) {
            "event" -> currentEvent = value
            "data" -> dataLines += value
            "id" -> if (!value.contains('\u0000')) currentId = value
            // TODO [review] 3.1.1 关于 SSE 的规范，应在 ADR 中以及注释中，更加详细地说明一下
            // 非负整数以外（含非法或负值）的 retry 按规范忽略，保留此前已设置的值
            "retry" -> value.toLongOrNull()?.takeIf { it >= 0 }?.let { currentRetry = it }
        }
        return null
    }

    /** 在流结束（EOF）时冲刷尚未以空行结束的尾部事件。 */
    fun flush(): SseEvent? = dispatch()

    private fun dispatch(): SseEvent? {
        if (dataLines.isEmpty()) {
            currentEvent = null
            currentRetry = null
            return null
        }
        val event = SseEvent(
            event = currentEvent,
            data = dataLines.joinToString("\n"),
            id = currentId,
            retry = currentRetry,
        )
        currentEvent = null
        currentRetry = null
        dataLines.clear()
        return event
    }
}
