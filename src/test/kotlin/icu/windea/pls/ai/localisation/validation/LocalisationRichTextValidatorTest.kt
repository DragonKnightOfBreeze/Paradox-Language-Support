package icu.windea.pls.ai.localisation.validation

import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see LocalisationRichTextValidator
 */
@RunWith(JUnit4::class)
class LocalisationRichTextValidatorTest {
    private val validator = LocalisationRichTextValidator.DEFAULT

    @Test
    fun validate_identicalTextsShortCircuitToValid() {
        val result = validator.validate("k1", "§YBroken unbalanced [text", "§YBroken unbalanced [text")
        Assert.assertFalse(result.hasIssues)
        Assert.assertTrue(result.issues.isEmpty())
    }

    @Test
    fun validate_toleratesReorderedTokensAcrossTranslations() {
        val result = validator.validate(
            "k1",
            "Gain \$AMOUNT|G\$ in [Root.GetName] with £energy£ and #T bold #! and @icon!",
            "在 [Root.GetName] 中获得 @icon! 与 #T 粗体 #! 的 £energy£ 共 \$AMOUNT|G\$",
        )
        Assert.assertFalse(result.issues.toString(), result.hasIssues)
    }

    @Test
    fun validate_detectsColorStartAndEndChanges() {
        val missingEnd = validator.validate("k1", "§YAlert§!", "§Y警报")
        Assert.assertTrue(missingEnd.hasIssues)
        Assert.assertTrue(missingEnd.issues.any { "color end `§!`" in it })

        val missingStart = validator.validate("k1", "§YAlert§!", "Alert§!")
        Assert.assertTrue(missingStart.hasIssues)
        Assert.assertTrue(missingStart.issues.any { "color start `§`" in it })
    }

    @Test
    fun validate_ignoresEscapedDollarSignsAndRespectsLineBreaksForParameters() {
        val escaped = validator.validate("k1", "Cost \\\$100 for \$NAME\$", "花费 \\\$100 购买 \$NAME\$")
        Assert.assertFalse(escaped.issues.toString(), escaped.hasIssues)

        val brokenParamAcrossNewline = validator.validate("k1", "Gain \$A\$ and \$B\$", "获得 \$A\nB\$")
        Assert.assertTrue(brokenParamAcrossNewline.hasIssues)
        Assert.assertTrue(brokenParamAcrossNewline.issues.any { "parameter" in it })
    }

    @Test
    fun validate_detectsBracketAndDuplicateTokenMismatches() {
        val bracket = validator.validate("k1", "[Root.GetName]", "Root.GetName]")
        Assert.assertTrue(bracket.hasIssues)
        Assert.assertTrue(bracket.issues.any { "bracket" in it })

        val duplicateIcon = validator.validate("k1", "£energy£ text", "£energy£ £energy£ 文本")
        Assert.assertTrue(duplicateIcon.hasIssues)
        Assert.assertTrue(duplicateIcon.issues.any { "icon" in it })
    }

    @Test
    fun validate_detectsFormatEndAndTextIconExcludingDollarVariablePrefix() {
        val formatEnd = validator.validate("k1", "#T Title #!", "#T 标题")
        Assert.assertTrue(formatEnd.hasIssues)
        Assert.assertTrue(formatEnd.issues.any { "text format end" in it })

        val validWithVar = validator.validate("k1", "\$@var! value", "\$@var! 值")
        Assert.assertFalse(validWithVar.issues.toString(), validWithVar.hasIssues)

        val droppedTextIcon = validator.validate("k1", "@minerals! Minerals", "Minerals")
        Assert.assertTrue(droppedTextIcon.hasIssues)
        Assert.assertTrue(droppedTextIcon.issues.any { "text icon" in it })
    }
}
