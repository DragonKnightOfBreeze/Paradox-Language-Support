package icu.windea.pls.ai.localisation.prompts

import icu.windea.pls.ai.context.AiContextCollectionResult
import icu.windea.pls.ai.localisation.LocalisationAiLocaleSupport
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.ai.prompts.AiPromptLoader
import icu.windea.pls.ai.prompts.AiPromptMessages
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.model.ParadoxGameType

/**
 * 面向本地化翻译与润色的类型安全提示词组装器。
 *
 * 采用 Prompt Caching 友好的分层结构：
 * 1. System Prompt 最前部放置完全静态不变的角色定位、`<rules>` 输出规范与禁止项；
 * 2. System Prompt 后部放置同一批作业内不变的 `<task>` 与多行 `<extra_instructions>`；
 * 3. User Message 内放置随批次动态变化的 `<context>`、`<syntax_notes>` 与 `<entries>`。
 */
object LocalisationAiPromptManager {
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
        sourceLocale: CwtLocaleConfig? = null,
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
            sourceLocale = sourceLocale,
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
        sourceLocale: CwtLocaleConfig? = null,
        gameType: ParadoxGameType = ParadoxGameType.Core,
        extraInstructions: String? = null,
        contextResult: AiContextCollectionResult? = null,
        loader: AiPromptLoader = AiPromptLoader.DEFAULT,
    ): AiPromptMessages {
        return when (operation) {
            LocalisationAiOperation.TRANSLATE -> buildTranslationPrompts(
                entries = entries,
                targetLocale = requireNotNull(targetLocale) { "targetLocale is required for TRANSLATE operation" },
                sourceLocale = sourceLocale,
                gameType = gameType,
                extraInstructions = extraInstructions,
                contextResult = contextResult,
                loader = loader,
            )
            LocalisationAiOperation.POLISH -> buildPolishingPrompts(
                entries = entries,
                sourceLocale = sourceLocale,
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
        sourceLocale: CwtLocaleConfig? = null,
        gameType: ParadoxGameType = ParadoxGameType.Core,
        extraInstructions: String? = null,
        contextResult: AiContextCollectionResult? = null,
        loader: AiPromptLoader = AiPromptLoader.DEFAULT,
    ): AiPromptMessages {
        val staticPrefix = getStaticSystemPrefix(LocalisationAiOperation.TRANSLATE, loader)
        val taskSection = renderTaskSection(
            path = TRANSLATE_TASK_PATH,
            gameType = gameType,
            sourceLocale = sourceLocale,
            targetLocale = targetLocale,
            loader = loader,
        )
        val systemPrompt = assembleSystemPrompt(staticPrefix, taskSection, extraInstructions)
        val userPrompt = assembleUserPrompt(entries, contextResult)
        return AiPromptMessages(systemPrompt = systemPrompt, userPrompt = userPrompt)
    }

    /** 构建本地化润色提示词。 */
    fun buildPolishingPrompts(
        entries: List<LocalisationPromptEntry>,
        sourceLocale: CwtLocaleConfig? = null,
        gameType: ParadoxGameType = ParadoxGameType.Core,
        extraInstructions: String? = null,
        contextResult: AiContextCollectionResult? = null,
        loader: AiPromptLoader = AiPromptLoader.DEFAULT,
    ): AiPromptMessages {
        val staticPrefix = getStaticSystemPrefix(LocalisationAiOperation.POLISH, loader)
        val taskSection = renderTaskSection(
            path = POLISH_TASK_PATH,
            gameType = gameType,
            sourceLocale = sourceLocale,
            targetLocale = null,
            loader = loader,
        )
        val systemPrompt = assembleSystemPrompt(staticPrefix, taskSection, extraInstructions)
        val userPrompt = assembleUserPrompt(entries, contextResult)
        return AiPromptMessages(systemPrompt = systemPrompt, userPrompt = userPrompt)
    }

    private fun renderTaskSection(
        path: String,
        gameType: ParadoxGameType,
        sourceLocale: CwtLocaleConfig?,
        targetLocale: CwtLocaleConfig?,
        loader: AiPromptLoader,
    ): String {
        val rawTemplate = loader.load(path)
        val effectiveTemplate = if (sourceLocale != null) {
            rawTemplate
        } else {
            rawTemplate.lineSequence().filterNot { "{{source_locale}}" in it }.joinToString("\n")
        }
        val variables = buildMap {
            put("game_type_title", gameType.title)
            put("game_type_id", gameType.id)
            if (sourceLocale != null) {
                put("source_locale", LocalisationAiLocaleSupport.formatLocale(sourceLocale))
            }
            if (targetLocale != null) {
                put("target_locale", LocalisationAiLocaleSupport.formatLocale(targetLocale))
            }
        }
        return loader.renderTemplate(effectiveTemplate, variables, sourceName = path)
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
        val contextText = contextResult?.formatSections(
            LocalisationAiContextSections.METADATA,
            LocalisationAiContextSections.CONTEXT,
            LocalisationAiContextSections.MEMORY,
        )?.takeIf { it.isNotBlank() }
        val syntaxNotesText = contextResult?.formatSections(
            LocalisationAiContextSections.SYNTAX_NOTES,
        )?.takeIf { it.isNotBlank() }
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
        return normalized.replace("</extra_instructions>", "</extra_instructions\\>")
    }
}
