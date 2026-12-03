package icu.windea.pls.ai.prompts

import icu.windea.pls.ai.context.AiContextCollectionResult
import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.model.ParadoxGameType

/**
 * 本地化 AI 处理操作类型。
 */
enum class LocalisationAiOperation {
    TRANSLATE,
    POLISH,
}

/**
 * 提示词拼装使用的轻量本地化条目载体。
 *
 * @property key 本地化键名。
 * @property text 待处理的本地化文本（不含外层双引号）。
 */
data class LocalisationPromptEntry(
    val key: String,
    val text: String,
)

/**
 * 拼装完成并可直接下发至传输层的系统/用户提示词对。
 *
 * @property systemPrompt 以静态不变前缀开头、后接任务级说明的系统提示词。
 * @property userPrompt 包含批次上下文、按需语法提示与待处理条目的用户消息。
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

/**
 * 面向本地化翻译与润色的类型安全提示词组装器。
 *
 * 采用 Prompt Caching 友好的分层结构：
 * 1. System Prompt 最前部放置完全静态不变的角色定位、`<rules>` 输出规范与禁止项；
 * 2. System Prompt 后部放置同一批作业内不变的 `<task>` 与多行 `<extra_instructions>`；
 * 3. User Message 内放置随批次动态变化的 `<context>`、`<syntax_notes>` 与 `<entries>`。
 */
object AiPromptManager {
    const val TRANSLATE_SYSTEM_PATH: String = "/prompts/localisation/translate-system.md"
    const val POLISH_SYSTEM_PATH: String = "/prompts/localisation/polish-system.md"
    const val TRANSLATE_TASK_PATH: String = "/prompts/localisation/translate-task.md"
    const val POLISH_TASK_PATH: String = "/prompts/localisation/polish-task.md"

    /** 返回指定操作类型完全静态不变的 System Prompt 前缀文本。 */
    fun getStaticSystemPrefix(
        operation: LocalisationAiOperation,
        loader: AiPromptLoader = AiPromptLoader.DEFAULT,
    ): String {
        val path = when (operation) {
            LocalisationAiOperation.TRANSLATE -> TRANSLATE_SYSTEM_PATH
            LocalisationAiOperation.POLISH -> POLISH_SYSTEM_PATH
        }
        return loader.render(path)
    }

    /** 基于 [ParadoxLocalisationManipulationContext] 列表构建本地化提示词。 */
    fun buildLocalisationPromptsFromContexts(
        operation: LocalisationAiOperation,
        contexts: List<ParadoxLocalisationManipulationContext>,
        targetLocale: CwtLocaleConfig? = null,
        gameType: ParadoxGameType = ParadoxGameType.Core,
        extraInstructions: String? = null,
        contextResult: AiContextCollectionResult? = null,
        loader: AiPromptLoader = AiPromptLoader.DEFAULT,
    ): AiPromptMessages {
        val entries = contexts.map { LocalisationPromptEntry(it.key, it.newText) }
        return buildLocalisationPrompts(
            operation = operation,
            entries = entries,
            targetLocale = targetLocale,
            gameType = gameType,
            extraInstructions = extraInstructions,
            contextResult = contextResult,
            loader = loader,
        )
    }

    /** 构建本地化翻译或润色提示词。 */
    fun buildLocalisationPrompts(
        operation: LocalisationAiOperation,
        entries: List<LocalisationPromptEntry>,
        targetLocale: CwtLocaleConfig? = null,
        gameType: ParadoxGameType = ParadoxGameType.Core,
        extraInstructions: String? = null,
        contextResult: AiContextCollectionResult? = null,
        loader: AiPromptLoader = AiPromptLoader.DEFAULT,
    ): AiPromptMessages {
        return when (operation) {
            LocalisationAiOperation.TRANSLATE -> buildTranslationPrompts(
                entries = entries,
                targetLocale = requireNotNull(targetLocale) { "targetLocale is required for TRANSLATE operation" },
                gameType = gameType,
                extraInstructions = extraInstructions,
                contextResult = contextResult,
                loader = loader,
            )
            LocalisationAiOperation.POLISH -> buildPolishingPrompts(
                entries = entries,
                gameType = gameType,
                extraInstructions = extraInstructions,
                contextResult = contextResult,
                loader = loader,
            )
        }
    }

    /** 构建本地化翻译提示词。 */
    fun buildTranslationPrompts(
        entries: List<LocalisationPromptEntry>,
        targetLocale: CwtLocaleConfig,
        gameType: ParadoxGameType = ParadoxGameType.Core,
        extraInstructions: String? = null,
        contextResult: AiContextCollectionResult? = null,
        loader: AiPromptLoader = AiPromptLoader.DEFAULT,
    ): AiPromptMessages {
        val staticPrefix = getStaticSystemPrefix(LocalisationAiOperation.TRANSLATE, loader)
        val localeText = targetLocale.text.takeIf { it.isNotBlank() } ?: targetLocale.name
        val taskSection = loader.render(
            path = TRANSLATE_TASK_PATH,
            variables = mapOf(
                "game_type_title" to gameType.title,
                "game_type_id" to gameType.id,
                "target_locale_text" to localeText,
                "target_locale_id" to targetLocale.name,
            ),
        )
        val systemPrompt = assembleSystemPrompt(staticPrefix, taskSection, extraInstructions)
        val userPrompt = assembleUserPrompt(entries, contextResult)
        return AiPromptMessages(systemPrompt = systemPrompt, userPrompt = userPrompt)
    }

    /** 构建本地化润色提示词。 */
    fun buildPolishingPrompts(
        entries: List<LocalisationPromptEntry>,
        gameType: ParadoxGameType = ParadoxGameType.Core,
        extraInstructions: String? = null,
        contextResult: AiContextCollectionResult? = null,
        loader: AiPromptLoader = AiPromptLoader.DEFAULT,
    ): AiPromptMessages {
        val staticPrefix = getStaticSystemPrefix(LocalisationAiOperation.POLISH, loader)
        val taskSection = loader.render(
            path = POLISH_TASK_PATH,
            variables = mapOf(
                "game_type_title" to gameType.title,
                "game_type_id" to gameType.id,
            ),
        )
        val systemPrompt = assembleSystemPrompt(staticPrefix, taskSection, extraInstructions)
        val userPrompt = assembleUserPrompt(entries, contextResult)
        return AiPromptMessages(systemPrompt = systemPrompt, userPrompt = userPrompt)
    }

    /** 将本地化条目格式化为 `{key}: "{text}"` 行序列。 */
    fun formatEntries(entries: List<LocalisationPromptEntry>): String {
        return entries.joinToString("\n") { entry -> "${entry.key}: \"${entry.text}\"" }
    }

    private fun assembleSystemPrompt(
        staticPrefix: String,
        taskSection: String,
        extraInstructions: String?,
    ): String {
        val normalizedExtra = normalizeExtraInstructions(extraInstructions)
        return buildString {
            append(staticPrefix)
            append("\n\n")
            append(taskSection)
            if (normalizedExtra != null) {
                append("\n\n<extra_instructions>\n")
                append(normalizedExtra)
                append("\n</extra_instructions>")
            }
        }
    }

    private fun assembleUserPrompt(
        entries: List<LocalisationPromptEntry>,
        contextResult: AiContextCollectionResult?,
    ): String {
        val contextText = contextResult?.contextText?.takeIf { it.isNotBlank() }
        val syntaxNotesText = contextResult?.syntaxNotesText?.takeIf { it.isNotBlank() }
        val formattedEntries = formatEntries(entries)

        return buildString {
            if (contextText != null) {
                append("<context>\n")
                append(contextText)
                append("\n</context>\n\n")
            }
            if (syntaxNotesText != null) {
                append("<syntax_notes>\n")
                append(syntaxNotesText)
                append("\n</syntax_notes>\n\n")
            }
            append("<entries>\n")
            append(formattedEntries)
            append("\n</entries>")
        }
    }

    private fun normalizeExtraInstructions(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        if (normalized.isBlank()) return null
        // 避免用户输入中意外包含闭合标签破坏 XML 边界
        return normalized.replace("</extra_instructions>", "</extra_instructions\\>")
    }
}
