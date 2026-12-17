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
 *
 * 遵循 WHATWG HTML Living Standard（Server-Sent Events）以下细则：
 * - 首行可选剥离 UTF-8 BOM（`\uFEFF`），每行通过 `trimEnd('\r')` 兼容 `CRLF` 与 `LF`。
 * - 以 `:` 开头的行视为注释并忽略。
 * - `field: value` 仅在冒号后存在前导空格时剥离至多 1 个空格；无冒号的非空行视作值为空的字段名。
 * - 多行 `data:` 字段按 `\n` 依次拼接；空行在存在 `data:` 缓冲时触发事件派发。
 * - `id:` 含 `\u0000` 时按规范忽略；否则更新跨帧持久的 `currentId`。
 * - `retry:` 仅接受非负十进制整数，非法字符或负值按规范忽略并保留先前有效值。
 *
 * 工程取舍说明：
 * - `dispatch()` 每次派发后主动重置 `currentRetry = null`，使 [SseEvent.retry] 仅反映当前事件帧是否显式下发了重连间隔（`currentId` 仍跨帧保留）。
 * - `flush()` 在流 EOF 时主动冲刷尚未以空行结束的尾帧（区别于 WHATWG 标准对无尾空行事件块的丢弃策略），用以兼容部分省略末尾空行的 LLM 聚合网关。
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
            // NOTE 3.1.1 WHATWG SSE 解析细则与两处工程取舍已在 `SseParser` KDoc 与 `lightweight-ai-module-v3.1.1.md` 第 6 节详述：
            // 1. 遵循规范：首行可选剥离 `\uFEFF`、`trimEnd('\r')` 兼容 `CRLF`、`:` 注释行忽略、冒号后至多剥离 1 个空格、
            //    无冒号行作空值字段、多行 `data:` 用 `\n` 拼接、`id:` 含 `\u0000` 忽略、`retry:` 仅接受非负十进制整数（否则保留原值）。
            // 2. 工程取舍：`dispatch()` 派发后重置 `currentRetry = null`（使 `SseEvent.retry` 仅反映本帧显式下发值）；
            //    `flush()` 在流 EOF 时主动冲刷未以空行结束的尾帧，以兼容省略末尾空行的 LLM 聚合网关。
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
