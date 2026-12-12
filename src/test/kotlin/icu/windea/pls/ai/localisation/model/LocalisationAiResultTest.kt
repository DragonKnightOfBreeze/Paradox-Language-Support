package icu.windea.pls.ai.localisation.model

import icu.windea.pls.ai.localisation.validation.LocalisationRichTextValidator
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

/**
 * [LocalisationAiResult.fromLine] 与 [LocalisationRichTextValidator] 离线单元测试。
 *
 * @see LocalisationAiResult
 * @see LocalisationRichTextValidator
 */
class LocalisationAiResultTest {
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

    @Test
    fun richTextValidator_detectsMissingOrMismatchedDelimiter() {
        val cases = listOf(
            Triple("color end", "§RWarning§!", "§R警告"),
            Triple("bracket", "[Root.GetName]", "[Root.GetName"),
            Triple("parameter", "${'$'}VALUE${'$'}", "${'$'}OTHER${'$'}"),
            Triple("text format end", "#v bold#!", "#v 加粗"),
            Triple("text icon", "@icon!", "@icon"),
        )
        collectMatrixFailures("Rich text missing delimiter matrix") {
            for ((issueKeyword, sourceText, resultText) in cases) {
                runCase(issueKeyword) {
                    val validation = validator.validate("broken_key", sourceText, resultText)
                    Assert.assertTrue(validation.hasIssues)
                    Assert.assertTrue(
                        "Expected issue mentioning '$issueKeyword', actual=${validation.issues}",
                        validation.issues.any { it.contains(issueKeyword) },
                    )
                }
            }
        }
    }

    // endregion
}
