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
    // region Static Resources & Placeholders

    @Test
    fun staticResources_haveNoLegacyDirectives() {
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
    }

    @Test
    fun staticResources_declareExpectedPlaceholdersOnly() {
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
    fun syntaxResources_reflectCorrectedRichTextFormats() {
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

    // endregion

    // region Template Rendering & Validation

    @Test
    fun render_throwsWhenRequiredVariableMissing() {
        val missingEx = Assert.assertThrows(IllegalArgumentException::class.java) {
            AiPromptManager.render(LocalisationAiPromptManager.POLISH_TASK_PATH, mapOf("game_type_title" to "Stellaris"))
        }
        Assert.assertTrue(missingEx.message!!.contains("game_type_id"))
    }

    @Test
    fun render_throwsWhenUnexpectedVariableProvided() {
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
    }

    @Test
    fun renderTemplate_performsSinglePassWithoutRecursiveExpansion() {
        val rendered = AiPromptManager.renderTemplate("Value: {{a}}", mapOf("a" to "{{b}}"))
        Assert.assertEquals("Value: {{b}}", rendered)
    }

    // endregion

    // region Prompt Building

    @Test
    fun translatePrompts_keepSystemPrefixStableAcrossJobsAndBatches() {
        val staticTranslatePrefix = LocalisationAiPromptManager.getStaticSystemPrefix(LocalisationAiOperation.TRANSLATE)
        Assert.assertTrue(staticTranslatePrefix.contains("professional video game localisation translator"))
        Assert.assertFalse(staticTranslatePrefix.contains("experienced mod author"))
        Assert.assertTrue(staticTranslatePrefix.contains("<rules>"))
        Assert.assertTrue(staticTranslatePrefix.contains("</rules>"))

        val targetLocale = fakeLocale("l_english", "English")
        val sourceLocale = fakeLocale("l_simp_chinese", "Simplified Chinese")
        val batch1Context = AiContextCollectionResult(
            items = listOf(AiContextItem("meta", LocalisationAiContextSections.METADATA, "Game: Stellaris", priority = 10)),
            totalChars = 15,
            estimatedTokens = 5,
        )
        val batch2Context = AiContextCollectionResult(
            items = listOf(AiContextItem("memory", LocalisationAiContextSections.MEMORY, "- k1: \"a\" -> \"b\"", priority = 25)),
            totalChars = 16,
            estimatedTokens = 8,
        )

        val job1Batch1 = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k1", "Hello")),
            targetLocale = targetLocale,
            sourceLocale = sourceLocale,
            gameType = ParadoxGameType.Stellaris,
            extraInstructions = "  Line 1: keep sci-fi tone.\r\n\r\nLine 2: prefer concise UI labels.  ",
            contextResult = batch1Context,
        )
        val job1Batch2 = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k2", "World")),
            targetLocale = targetLocale,
            sourceLocale = sourceLocale,
            gameType = ParadoxGameType.Stellaris,
            extraInstructions = "  Line 1: keep sci-fi tone.\r\n\r\nLine 2: prefer concise UI labels.  ",
            contextResult = batch2Context,
        )
        val jobWithoutSource = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k3", "Empire")),
            targetLocale = targetLocale,
            gameType = ParadoxGameType.Ck3,
        )

        Assert.assertTrue(job1Batch1.systemPrompt.startsWith(staticTranslatePrefix))
        Assert.assertTrue(job1Batch1.systemPrompt.contains("Source locale: l_simp_chinese (Simplified Chinese)"))
        Assert.assertTrue(job1Batch1.systemPrompt.contains("Target locale: l_english (English)"))
        Assert.assertEquals(job1Batch1.systemPrompt, job1Batch2.systemPrompt)

        Assert.assertTrue(jobWithoutSource.systemPrompt.startsWith(staticTranslatePrefix))
        Assert.assertFalse(jobWithoutSource.systemPrompt.contains("Source locale:"))
        Assert.assertTrue(jobWithoutSource.systemPrompt.contains("Target locale: l_english (English)"))
    }

    @Test
    fun translatePrompts_preservesMultilineExtraInstructionsAndEscapesClosingTags() {
        val locale = fakeLocale("l_english", "English")
        val normal = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k1", "Hello")),
            targetLocale = locale,
            extraInstructions = "  Line 1: keep sci-fi tone.\r\n\r\nLine 2: prefer concise UI labels.  ",
        )
        Assert.assertTrue(
            normal.systemPrompt.contains(
                "<extra_instructions>\nLine 1: keep sci-fi tone.\n\nLine 2: prefer concise UI labels.\n</extra_instructions>",
            ),
        )

        val omitted = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k1", "Hello")),
            targetLocale = locale,
            extraInstructions = null,
        )
        Assert.assertFalse(omitted.systemPrompt.contains("<extra_instructions>"))

        val breakout = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k1", "Hello")),
            targetLocale = locale,
            extraInstructions = "Avoid </extra_instructions> breakout",
        )
        Assert.assertTrue(breakout.systemPrompt.contains("Avoid </extra_instructions\\> breakout"))
    }

    @Test
    fun translatePrompts_includesContextAndSyntaxTagsOnlyWhenPresent() {
        val locale = fakeLocale("l_english", "English")
        val contextResult = AiContextCollectionResult(
            items = listOf(
                AiContextItem("meta", LocalisationAiContextSections.METADATA, "Game: Stellaris", priority = 10),
                AiContextItem("syntax", LocalisationAiContextSections.SYNTAX_NOTES, "- Colored text...", priority = 15),
            ),
            totalChars = 30,
            estimatedTokens = 10,
        )
        val withContext = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k1", "Hello")),
            targetLocale = locale,
            contextResult = contextResult,
        )
        Assert.assertTrue(withContext.userPrompt.contains("<context>\nGame: Stellaris\n</context>"))
        Assert.assertTrue(withContext.userPrompt.contains("<syntax_notes>\n- Colored text...\n</syntax_notes>"))
        Assert.assertTrue(withContext.userPrompt.contains("<entries>\nk1: \"Hello\"\n</entries>"))

        val withoutContext = LocalisationAiPromptManager.buildTranslationPrompts(
            entries = listOf(LocalisationAiPromptEntry("k3", "Empire")),
            targetLocale = locale,
            contextResult = null,
        )
        Assert.assertTrue(withoutContext.userPrompt.contains("<entries>\nk3: \"Empire\"\n</entries>"))
        Assert.assertFalse(withoutContext.userPrompt.contains("<context>"))
        Assert.assertFalse(withoutContext.userPrompt.contains("<syntax_notes>"))
    }

    @Test
    fun polishPrompt_usesEditorRoleAndIncludesOptionalSourceLocaleOnly() {
        val staticPolishPrefix = LocalisationAiPromptManager.getStaticSystemPrefix(LocalisationAiOperation.POLISH)
        Assert.assertTrue(staticPolishPrefix.contains("professional video game localisation editor"))
        Assert.assertFalse(staticPolishPrefix.contains("experienced mod author"))

        val withoutLocale = LocalisationAiPromptManager.buildPolishingPrompts(
            entries = listOf(LocalisationAiPromptEntry("ui_ok", "Confirm")),
            gameType = ParadoxGameType.Vic3,
        )
        Assert.assertTrue(withoutLocale.systemPrompt.startsWith(staticPolishPrefix))
        Assert.assertTrue(withoutLocale.systemPrompt.contains("Victoria 3 (vic3)"))
        Assert.assertFalse(withoutLocale.systemPrompt.contains("Target locale"))
        Assert.assertFalse(withoutLocale.systemPrompt.contains("Locale:"))
        Assert.assertTrue(withoutLocale.userPrompt.contains("<entries>\nui_ok: \"Confirm\"\n</entries>"))

        val withLocale = LocalisationAiPromptManager.buildPolishingPrompts(
            entries = listOf(LocalisationAiPromptEntry("ui_ok", "确认")),
            sourceLocale = fakeLocale("l_simp_chinese", "Simplified Chinese"),
            gameType = ParadoxGameType.Vic3,
        )
        Assert.assertTrue(withLocale.systemPrompt.contains("Locale: l_simp_chinese (Simplified Chinese)"))
        Assert.assertFalse(withLocale.systemPrompt.contains("Target locale"))
    }

    @Test
    fun localePresentableText_formatsNameAndOptionalDescription() {
        Assert.assertEquals("l_english (English)", fakeLocale("l_english", "English").presentableText)
        Assert.assertEquals("l_custom", fakeLocale("l_custom", "  ").presentableText)
    }

    // endregion

    private fun fakeLocale(localeId: String, description: String): CwtLocaleConfig {
        val base = CwtLocaleConfig.resolveFallback()
        return object : CwtLocaleConfig by base {
            override val name: String get() = localeId
            override val text: String get() = description
            override val presentableText: String get() = super.presentableText
        }
    }
}
