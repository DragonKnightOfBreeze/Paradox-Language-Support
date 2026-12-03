package icu.windea.pls.ai.localisation.prompts

/**
 * 本地化 AI 处理操作类型。
 */
enum class LocalisationAiOperation {
    TRANSLATE,
    POLISH,
}

/**
 * 提示词拼装使用的轻量本地化条目载体。
 */
data class LocalisationPromptEntry(
    val key: String,
    val text: String,
)
