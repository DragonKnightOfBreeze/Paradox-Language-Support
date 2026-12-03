package icu.windea.pls.ai.localisation.prompts

import icu.windea.pls.ai.context.AiContextCollectionResult
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.ai.localisation.context.LocalisationRichTextFeature
import icu.windea.pls.ai.prompts.AiPromptLoader
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [AiPromptLoader] 与 [LocalisationAiPromptManager] 离线单元测试。
 *
 * @see AiPromptLoader
 * @see LocalisationAiPromptManager
 */
@RunWith(JUnit4::class)
class LocalisationAiPromptManagerTest {
    private val loader = AiPromptLoader.DEFAULT

    @Test
    fun staticResourcesHaveNoLegacyDirectivesAndStrictPlaceholders() {
        val resourcePaths = listOf(
            LocalisationAiPromptManager.TRANSLATE_SYSTEM_PATH,
            LocalisationAiPromptManager.POLISH_SYSTEM_PATH,
            LocalisationAiPromptManager.TRANSLATE_TASK_PATH,
            LocalisationAiPromptManager.POLISH_TASK_PATH,
        ) + LocalisationRichTextFeature.entries.map { it.resourcePath }

        for (path in resourcePaths) {
            val content = loader.load(path)
            Assert.assertTrue("Prompt resource $path must not be blank", content.isNotBlank())
            Assert.assertFalse("Legacy @if directive found in $path", content.contains("@if"))
            Assert.assertFalse("Legacy @include directive found in $path", content.contains("@include"))
        }

        Assert.assertEquals(emptySet<String>(), loader.extractPlaceholders(loader.load(LocalisationAiPromptManager.TRANSLATE_SYSTEM_PATH)))
        Assert.assertEquals(emptySet<String>(), loader.extractPlaceholders(loader.load(LocalisationAiPromptManager.POLISH_SYSTEM_PATH)))
        Assert.assertEquals(
            setOf("game_type_title", "game_type_id", "target_locale_text", "target_locale_id"),
            loader.extractPlaceholders(loader.load(LocalisationAiPromptManager.TRANSLATE_TASK_PATH)),
        )
        Assert.assertEquals(
            setOf("game_type_title", "game_type_id"),
            loader.extractPlaceholders(loader.load(LocalisationAiPromptManager.POLISH_TASK_PATH)),
        )
        for (feature in LocalisationRichTextFeature.entries) {
            Assert.assertEquals(
                "Syntax snippet ${feature.resourcePath} should have no template placeholders",
                emptySet<String>(),
                loader.extractPlaceholders(loader.load(feature.resourcePath)),
            )
        }
    }

    @Test
    fun loaderValidatesMissingAndExtraVariables() {
        val missingEx = Assert.assertThrows(IllegalArgumentException::class.java) {
            loader.render(LocalisationAiPromptManager.POLISH_TASK_PATH, mapOf("game_type_title" to "Stellaris"))
        }
        Assert.assertTrue(missingEx.message!!.contains("game_type_id"))

        val extraEx = Assert.assertThrows(IllegalArgumentException::class.java) {
            loader.render(
                LocalisationAiPromptManager.POLISH_TASK_PATH,
                mapOf(
                    "game_type_title" to "Stellaris",
                    "game_type_id" to "stellaris",
                    "unexpected_key" to "value",
                ),
            )
        }
        Assert.assertTrue(extraEx.message!!.contains("unexpected_key"))

        // 单趟替换不应二次展开变量值内部包含的 {{...}}
        val rendered = loader.renderTemplate("Value: {{a}}", mapOf("a" to "{{b}}"))
        Assert.assertEquals("Value: {{b}}", rendered)
    }

    @Test
    fun syntaxResourcesReflectCorrectedFormats() {
        val paramDoc = loader.load(LocalisationRichTextFeature.PARAMETER.resourcePath)
        Assert.assertTrue(paramDoc.contains("\${name}|{args}\$"))
        Assert.assertTrue(paramDoc.contains("\$key|R\$"))
        Assert.assertFalse(paramDoc.contains("\${name}|\${args}\$"))

        val textFormatDoc = loader.load(LocalisationRichTextFeature.TEXT_FORMAT.resourcePath)
        Assert.assertTrue(textFormatDoc.contains("#{expression} {richText}#!"))
        Assert.assertFalse(textFormatDoc.contains("!#"))

        val textIconDoc = loader.load(LocalisationRichTextFeature.TEXT_ICON.resourcePath)
        Assert.assertTrue(textIconDoc.contains("@{id}!"))
        Assert.assertFalse(textIconDoc.contains("!#"))
    }

    @Test
    fun systemPromptPrefixIsCacheFriendlyAndStableAcrossJobsAndBatches() {
        val staticTranslatePrefix = LocalisationAiPromptManager.getStaticSystemPrefix(LocalisationAiOperation.TRANSLATE)
        Assert.assertTrue(staticTranslatePrefix.contains("professional video game localisation translator"))
        Assert.assertFalse(staticTranslatePrefix.contains("experienced mod author"))
        Assert.assertTrue(staticTranslatePrefix.contains("<rules>"))
        Assert.assertTrue(staticTranslatePrefix.contains("</rules>"))

        val locale = CwtLocaleConfig.resolveFallback()
        val batch1Context = AiContextCollectionResult(
            items = listOf(
                AiContextItem("meta", LocalisationAiContextSections.METADATA, "Game: Stellaris", priority = 10),
                AiContextItem("syntax", LocalisationAiContextSections.SYNTAX_NOTES, "- Colored text...", priority = 15),
            ),
            totalChars = 30,
            estimatedTokens = 10,
        )
        val batch2Context = AiContextCollectionResult(
            items = listOf(
                AiContextItem("memory", LocalisationAiContextSections.MEMORY, "- k1: \"a\" -> \"b\"", priority = 25),
            ),
            totalChars = 16,
            estimatedTokens = 8,
        )

        val job1Batch1 = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationPromptEntry("k1", "Hello")),
            targetLocale = locale,
            gameType = ParadoxGameType.Stellaris,
            extraInstructions = "  Line 1: keep sci-fi tone.\r\n\r\nLine 2: prefer concise UI labels.  ",
            contextResult = batch1Context,
        )
        val job1Batch2 = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationPromptEntry("k2", "World")),
            targetLocale = locale,
            gameType = ParadoxGameType.Stellaris,
            extraInstructions = "  Line 1: keep sci-fi tone.\r\n\r\nLine 2: prefer concise UI labels.  ",
            contextResult = batch2Context,
        )
        val job2 = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationPromptEntry("k3", "Empire")),
            targetLocale = locale,
            gameType = ParadoxGameType.Ck3,
            extraInstructions = null,
            contextResult = null,
        )

        // 跨游戏、跨附加说明共享完全静态前缀
        Assert.assertTrue(job1Batch1.systemPrompt.startsWith(staticTranslatePrefix))
        Assert.assertTrue(job2.systemPrompt.startsWith(staticTranslatePrefix))
        // 同作业不同分块的完整 System Prompt 保持字节级一致
        Assert.assertEquals(job1Batch1.systemPrompt, job1Batch2.systemPrompt)

        // 验证多行附加说明完整保留（无首行截断）与 XML 标签隔离
        Assert.assertTrue(
            job1Batch1.systemPrompt.contains(
                "<extra_instructions>\nLine 1: keep sci-fi tone.\n\nLine 2: prefer concise UI labels.\n</extra_instructions>",
            ),
        )
        Assert.assertFalse(job2.systemPrompt.contains("<extra_instructions>"))

        val closingTagAttempt = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationPromptEntry("k1", "Hello")),
            targetLocale = locale,
            extraInstructions = "Avoid </extra_instructions> breakout",
        )
        Assert.assertTrue(closingTagAttempt.systemPrompt.contains("Avoid </extra_instructions\\> breakout"))

        // 验证 User Prompt 按需包含 XML 标签
        Assert.assertTrue(job1Batch1.userPrompt.contains("<context>\nGame: Stellaris\n</context>"))
        Assert.assertTrue(job1Batch1.userPrompt.contains("<syntax_notes>\n- Colored text...\n</syntax_notes>"))
        Assert.assertTrue(job1Batch1.userPrompt.contains("<entries>\nk1: \"Hello\"\n</entries>"))

        Assert.assertTrue(job2.userPrompt.contains("<entries>\nk3: \"Empire\"\n</entries>"))
        Assert.assertFalse(job2.userPrompt.contains("<context>"))
        Assert.assertFalse(job2.userPrompt.contains("<syntax_notes>"))
    }

    @Test
    fun polishPromptUsesProfessionalEditorRoleAndOmitsTargetLocale() {
        val staticPolishPrefix = LocalisationAiPromptManager.getStaticSystemPrefix(LocalisationAiOperation.POLISH)
        Assert.assertTrue(staticPolishPrefix.contains("professional video game localisation editor"))
        Assert.assertFalse(staticPolishPrefix.contains("experienced mod author"))

        val messages = LocalisationAiPromptManager.buildPolishingPrompts(
            entries = listOf(LocalisationPromptEntry("ui_ok", "Confirm")),
            gameType = ParadoxGameType.Vic3,
        )
        Assert.assertTrue(messages.systemPrompt.startsWith(staticPolishPrefix))
        Assert.assertTrue(messages.systemPrompt.contains("Victoria 3 (vic3)"))
        Assert.assertFalse(messages.systemPrompt.contains("Target locale"))
        Assert.assertTrue(messages.userPrompt.contains("<entries>\nui_ok: \"Confirm\"\n</entries>"))
    }
}
