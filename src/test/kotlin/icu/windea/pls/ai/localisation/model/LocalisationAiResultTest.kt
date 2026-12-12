package icu.windea.pls.ai.localisation.model

import icu.windea.pls.ai.localisation.validation.LocalisationRichTextValidator
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized

/**
 * [LocalisationAiResult.fromLine] 与 [LocalisationRichTextValidator] 离线单元测试。
 *
 * @see LocalisationAiResult
 * @see LocalisationRichTextValidator
 */
@RunWith(Enclosed::class)
class LocalisationAiResultTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        private val validator = LocalisationRichTextValidator.DEFAULT

        // region LocalisationAiResult.fromLine

        @Test
        fun fromLine_validLinesAndInternalSyntax() {
            Assert.assertEquals(LocalisationAiResult("greeting", "Hello"), LocalisationAiResult.fromLine("""greeting: "Hello""""))
            Assert.assertEquals(LocalisationAiResult("greeting", "Hello"), LocalisationAiResult.fromLine("""  greeting:0 "Hello"  """))
            Assert.assertEquals(LocalisationAiResult("greeting", ""), LocalisationAiResult.fromLine("""greeting: """""))
            Assert.assertEquals(LocalisationAiResult("greeting", ""), LocalisationAiResult.fromLine("""greeting:0 """""))
            Assert.assertEquals(
                LocalisationAiResult("warn_msg", "Warning: A: B"),
                LocalisationAiResult.fromLine("""warn_msg:0 "Warning: A: B""""),
            )
            Assert.assertEquals(
                LocalisationAiResult("quote_msg", """Say \"hi\""""),
                LocalisationAiResult.fromLine("""quote_msg: "Say \"hi\"""""),
            )
            Assert.assertEquals(
                LocalisationAiResult("padded", "  padded  "),
                LocalisationAiResult.fromLine("""padded: "  padded  """"),
            )
            Assert.assertEquals(
                LocalisationAiResult("fmt_msg", "#v Highlight#! #normal"),
                LocalisationAiResult.fromLine("""fmt_msg: "#v Highlight#! #normal""""),
            )
            Assert.assertEquals(
                LocalisationAiResult("commented", "Hello"),
                LocalisationAiResult.fromLine("""commented: "Hello" # trailing comment"""),
            )
        }

        @Test
        fun fromLine_fencesBlankAndExplanatoryLines() {
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine(""))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("   \t  "))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("```"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("```yaml"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("```yml"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("# comment line"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("Here is the translation:"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("Output:"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("l_simp_chinese:"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("Note: Here are the translated lines:"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("**Translation**:"))
            Assert.assertEquals(LocalisationAiResult.EMPTY, LocalisationAiResult.fromLine("plain text without colon"))
        }

        @Test
        fun fromLine_missingAndExtraQuotesWithoutOutOfBounds() {
            Assert.assertEquals(LocalisationAiResult("k1", "Missing closing"), LocalisationAiResult.fromLine("""k1: "Missing closing"""))
            Assert.assertEquals(LocalisationAiResult("k2", "Missing opening"), LocalisationAiResult.fromLine("""k2: Missing opening""""))
            Assert.assertEquals(LocalisationAiResult("k3", "No quotes at all"), LocalisationAiResult.fromLine("""k3: No quotes at all"""))
            Assert.assertEquals(LocalisationAiResult("k4", "No quotes with num"), LocalisationAiResult.fromLine("""k4:0 No quotes with num"""))
            Assert.assertEquals(LocalisationAiResult("k5", "123"), LocalisationAiResult.fromLine("""k5: 123"""))
            Assert.assertEquals(LocalisationAiResult("k6", "Double wrapped"), LocalisationAiResult.fromLine("""k6: ""Double wrapped"""""))
            Assert.assertEquals(LocalisationAiResult("k7", ""), LocalisationAiResult.fromLine("""k7: """"))
            Assert.assertEquals(
                LocalisationAiResult("k8", """\"Escaped\""""),
                LocalisationAiResult.fromLine("""k8: "\"Escaped\""""),
            )
        }

        @Test
        fun fromLine_listPrefixAndInlineBackticks() {
            Assert.assertEquals(LocalisationAiResult("item_a", "Alpha"), LocalisationAiResult.fromLine("""- item_a: "Alpha""""))
            Assert.assertEquals(LocalisationAiResult("item_b", "Beta"), LocalisationAiResult.fromLine("""1. item_b:0 "Beta""""))
            Assert.assertEquals(LocalisationAiResult("item_c", "Gamma"), LocalisationAiResult.fromLine("""2) item_c: "Gamma""""))
            Assert.assertEquals(LocalisationAiResult("item_d", "Delta"), LocalisationAiResult.fromLine("""`item_d: "Delta"`"""))
        }

        // endregion

        // region LocalisationRichTextValidator

        @Test
        fun richTextValidator_acceptsPreservedDelimiters() {
            val ok = validator.validate(
                key = "valid_key",
                sourceText = """§RWarning§!: [Root.GetName] £unity£ ${'$'}VALUE|R${'$'} #v bold#! @icon!""",
                resultText = """§R警告§!：[Root.GetName] £unity£ ${'$'}VALUE|R${'$'} #v 加粗#! @icon!""",
            )
            Assert.assertFalse(ok.hasIssues)
        }

        // endregion
    }

    @RunWith(Parameterized::class)
    class RichTextMissingDelimiterMatrixTests(
        private val issueKeyword: String,
        private val sourceText: String,
        private val resultText: String,
    ) {
        @Test
        fun richTextValidator_detectsMissingOrMismatchedDelimiter() {
            val validation = LocalisationRichTextValidator.DEFAULT.validate("broken_key", sourceText, resultText)
            Assert.assertTrue(validation.hasIssues)
            Assert.assertTrue(
                "Expected issue mentioning '$issueKeyword', actual=${validation.issues}",
                validation.issues.any { it.contains(issueKeyword) },
            )
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): Collection<Array<Any>> = listOf(
                arrayOf("color end", "§RWarning§!", "§R警告"),
                arrayOf("bracket", "[Root.GetName]", "[Root.GetName"),
                arrayOf("parameter", "${'$'}VALUE${'$'}", "${'$'}OTHER${'$'}"),
                arrayOf("text format end", "#v bold#!", "#v 加粗"),
                arrayOf("text icon", "@icon!", "@icon"),
            )
        }
    }
}
