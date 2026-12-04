package icu.windea.pls.ai.localisation.prompts

/**
 * 提示词拼装使用的轻量本地化条目载体。
 */
data class LocalisationAiPromptEntry(
    val key: String,
    val text: String,
)

/**
 * 本地化 AI 处理操作类型。
 */
enum class LocalisationAiOperation {
    TRANSLATE,
    POLISH,
}

/**
 * 可在本地化文本中出现的富文本语法语法枚举。
 */
enum class LocalisationAiRichTextFeature(
    val id: String,
    val resourcePath: String,
) {
    COLORFUL_TEXT("colorful_text", "/prompts/localisation/syntax/colorful-text.md"),
    PARAMETER("parameter", "/prompts/localisation/syntax/parameter.md"),
    COMMAND("command", "/prompts/localisation/syntax/command.md"),
    ICON("icon", "/prompts/localisation/syntax/icon.md"),
    CONCEPT_COMMAND("concept_command", "/prompts/localisation/syntax/concept-command.md"),
    TEXT_FORMAT("text_format", "/prompts/localisation/syntax/text-format.md"),
    TEXT_ICON("text_icon", "/prompts/localisation/syntax/text-icon.md"),
}
