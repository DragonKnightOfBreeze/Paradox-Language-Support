package icu.windea.pls.ai.localisation.model

/**
 * 本地化 AI 批量执行阶段的进度类型。
 */
enum class LocalisationAiProgressStage {
    STARTING,
    THINKING,
    STREAMING,
}

/**
 * 本地化 AI 批量执行阶段上报给后台进度条的结构化事件。
 *
 * @property chunkIndex 当前分块序号（从 `1` 开始）。
 * @property totalChunks 总分块数量。
 * @property stage 当前所处的执行阶段。
 */
data class LocalisationAiProgressEvent(
    val chunkIndex: Int,
    val totalChunks: Int,
    val stage: LocalisationAiProgressStage,
)
