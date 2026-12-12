package icu.windea.pls.ai.localisation.prompt

import icu.windea.pls.ai.context.AiContextCollectionResult
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.ai.prompt.AiPromptManager
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [AiPromptManager] 与 [LocalisationAiPromptManager] 离线单元测试。
 *
 * @see AiPromptManager
 * @see LocalisationAiPromptManager
 * @see LocalisationAiRichTextFeature
 * @see CwtLocaleConfig
 */
@RunWith(JUnit4::class)
class LocalisationAiPromptManagerTest {
    @Test
    fun staticResourcesHaveNoLegacyDirectivesAndStrictPlaceholders() {
        val resourcePaths = listOf(
            LocalisationAiPromptManager.TRANSLATE_SYSTEM_PATH,
            LocalisationAiPromptManager.POLISH_SYSTEM_PATH,
            LocalisationAiPromptManager.TRANSLATE_TASK_PATH,
            LocalisationAiPromptManager.POLISH_TASK_PATH,
        ) + LocalisationAiRichTextFeature.entries.map { it.resourcePath }

        for (path in resourcePaths) {
            val content = AiPromptManager.load(path)
            Assert.assertTrue("Prompt resource $path must not be blank", content.isNotBlank())
            Assert.assertFalse("Legacy @if directive found in $path", content.contains("@if"))
            Assert.assertFalse("Legacy @include directive found in $path", content.contains("@include"))
        }

        Assert.assertEquals(emptySet<String>(), AiPromptManager.extractPlaceholders(AiPromptManager.load(LocalisationAiPromptManager.TRANSLATE_SYSTEM_PATH)))
        Assert.assertEquals(emptySet<String>(), AiPromptManager.extractPlaceholders(AiPromptManager.load(LocalisationAiPromptManager.POLISH_SYSTEM_PATH)))
        Assert.assertEquals(
            setOf("game_type_title", "game_type_id", "source_locale", "target_locale"),
            AiPromptManager.extractPlaceholders(AiPromptManager.load(LocalisationAiPromptManager.TRANSLATE_TASK_PATH)),
        )
        Assert.assertEquals(
            setOf("game_type_title", "game_type_id", "source_locale"),
            AiPromptManager.extractPlaceholders(AiPromptManager.load(LocalisationAiPromptManager.POLISH_TASK_PATH)),
        )
        for (feature in LocalisationAiRichTextFeature.entries) {
            Assert.assertEquals(
                "Syntax snippet ${feature.resourcePath} should have no template placeholders",
                emptySet<String>(),
                AiPromptManager.extractPlaceholders(AiPromptManager.load(feature.resourcePath)),
            )
        }
    }

    @Test
    fun loaderValidatesMissingAndExtraVariables() {
        val missingEx = Assert.assertThrows(IllegalArgumentException::class.java) {
            AiPromptManager.render(LocalisationAiPromptManager.POLISH_TASK_PATH, mapOf("game_type_title" to "Stellaris"))
        }
        Assert.assertTrue(missingEx.message!!.contains("game_type_id"))

        val extraEx = Assert.assertThrows(IllegalArgumentException::class.java) {
            AiPromptManager.render(
                LocalisationAiPromptManager.POLISH_TASK_PATH,
                mapOf(
                    "game_type_title" to "Stellaris",
                    "game_type_id" to "stellaris",
                    "source_locale" to "l_english (English)",
                    "unexpected_key" to "value",
                ),
            )
        }
        Assert.assertTrue(extraEx.message!!.contains("unexpected_key"))

        // 单趟替换不应二次展开变量值内部包含的 {{...}}
        val rendered = AiPromptManager.renderTemplate("Value: {{a}}", mapOf("a" to "{{b}}"))
        Assert.assertEquals("Value: {{b}}", rendered)
    }

    @Test
    fun syntaxResourcesReflectCorrectedFormats() {
        val paramDoc = AiPromptManager.load(LocalisationAiRichTextFeature.PARAMETER.resourcePath)
        Assert.assertTrue(paramDoc.contains("\${name}|{args}$"))
        Assert.assertTrue(paramDoc.contains("\$key|R$"))
        Assert.assertFalse(paramDoc.contains("\${name}|\${args}$"))

        val textFormatDoc = AiPromptManager.load(LocalisationAiRichTextFeature.TEXT_FORMAT.resourcePath)
        Assert.assertTrue(textFormatDoc.contains("#{expression} {richText}#!"))
        Assert.assertFalse(textFormatDoc.contains("!#"))

        val textIconDoc = AiPromptManager.load(LocalisationAiRichTextFeature.TEXT_ICON.resourcePath)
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

        val locale = fakeLocale("l_english", "English")
        val cnLocale = fakeLocale("l_simp_chinese", "Simplified Chinese")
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
            entries = listOf(LocalisationAiPromptEntry("k1", "Hello")),
            targetLocale = locale,
            sourceLocale = cnLocale,
            gameType = ParadoxGameType.Stellaris,
            extraInstructions = "  Line 1: keep sci-fi tone.\r\n\r\nLine 2: prefer concise UI labels.  ",
            contextResult = batch1Context,
        )
        val job1Batch2 = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k2", "World")),
            targetLocale = locale,
            sourceLocale = cnLocale,
            gameType = ParadoxGameType.Stellaris,
            extraInstructions = "  Line 1: keep sci-fi tone.\r\n\r\nLine 2: prefer concise UI labels.  ",
            contextResult = batch2Context,
        )
        val job2 = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k3", "Empire")),
            targetLocale = locale,
            gameType = ParadoxGameType.Ck3,
            extraInstructions = null,
            contextResult = null,
        )

        // 跨游戏、跨附加说明共享完全静态前缀，并且 Locale 格式与 presentableText 对齐
        Assert.assertTrue(job1Batch1.systemPrompt.startsWith(staticTranslatePrefix))
        Assert.assertTrue(job1Batch1.systemPrompt.contains("Source locale: l_simp_chinese (Simplified Chinese)"))
        Assert.assertTrue(job1Batch1.systemPrompt.contains("Target locale: l_english (English)"))
        Assert.assertTrue(job2.systemPrompt.startsWith(staticTranslatePrefix))
        Assert.assertFalse(job2.systemPrompt.contains("Source locale:"))
        Assert.assertTrue(job2.systemPrompt.contains("Target locale: l_english (English)"))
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
            entries = listOf(LocalisationAiPromptEntry("k1", "Hello")),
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

        val messagesWithoutLocale = LocalisationAiPromptManager.buildPolishingPrompts(
            entries = listOf(LocalisationAiPromptEntry("ui_ok", "Confirm")),
            gameType = ParadoxGameType.Vic3,
        )
        Assert.assertTrue(messagesWithoutLocale.systemPrompt.startsWith(staticPolishPrefix))
        Assert.assertTrue(messagesWithoutLocale.systemPrompt.contains("Victoria 3 (vic3)"))
        Assert.assertFalse(messagesWithoutLocale.systemPrompt.contains("Target locale"))
        Assert.assertFalse(messagesWithoutLocale.systemPrompt.contains("Locale:"))
        Assert.assertTrue(messagesWithoutLocale.userPrompt.contains("<entries>\nui_ok: \"Confirm\"\n</entries>"))

        val messagesWithLocale = LocalisationAiPromptManager.buildPolishingPrompts(
            entries = listOf(LocalisationAiPromptEntry("ui_ok", "确认")),
            sourceLocale = fakeLocale("l_simp_chinese", "Simplified Chinese"),
            gameType = ParadoxGameType.Vic3,
        )
        Assert.assertTrue(messagesWithLocale.systemPrompt.contains("Locale: l_simp_chinese (Simplified Chinese)"))
        Assert.assertFalse(messagesWithLocale.systemPrompt.contains("Target locale"))
    }

    @Test
    fun localePresentableTextFormatsNameAndOptionalDescription() {
        val english = fakeLocale("l_english", "English")
        Assert.assertEquals("l_english (English)", english.presentableText)
        val blankTextLocale = fakeLocale("l_custom", "  ")
        Assert.assertEquals("l_custom", blankTextLocale.presentableText)
    }

    private fun fakeLocale(localeId: String, description: String): CwtLocaleConfig {
        val base = CwtLocaleConfig.resolveFallback()
        return object : CwtLocaleConfig by base {
            override val name: String get() = localeId
            override val text: String get() = description
            override val presentableText: String get() = super.presentableText
        }
    }
}
