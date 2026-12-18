package icu.windea.pls.lang.text

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxResolutionTextValidator
 */
class ParadoxResolutionTextValidatorTest {
    // region scriptVariableName

    @Test
    fun scriptVariableName_valid() {
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("my_var_1"))
        // 相比 ParadoxTextValidator 更加宽松
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("my.var-1"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("my'var"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("my var"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("a:b"))
        // 长度为 1 时不会被判定为携带参数
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("\$"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("["))
    }

    @Test
    fun scriptVariableName_empty() {
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName(""))
    }

    @Test
    fun scriptVariableName_parameterized() {
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("\$PARAM\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("a_\$PARAM\$_b"))
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("a\$b"))
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("\$\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("[[PARAM]b]"))
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("a_[[PARAM]b]_c"))
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("a[["))
        // 偶数个反斜线未转义
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("\\\\\$a"))
        Assert.assertFalse(ParadoxResolutionTextValidator.scriptVariableName("\\\\[[P]a]"))
    }

    @Test
    fun scriptVariableName_escapedOrSingleBracket() {
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("\\\$a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("a\\\$b"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("\\[[P]a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("[a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.scriptVariableName("a["))
    }

    // endregion

    // region definitionName

    @Test
    fun definitionName_valid() {
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("ns.event-1_a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("hero's_event"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("event name"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("a/b:c"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("\$"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("["))
    }

    @Test
    fun definitionName_empty() {
        Assert.assertFalse(ParadoxResolutionTextValidator.definitionName(""))
    }

    @Test
    fun definitionName_parameterized() {
        Assert.assertFalse(ParadoxResolutionTextValidator.definitionName("\$DEF\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.definitionName("ns.\$DEF\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.definitionName("a\$b"))
        Assert.assertFalse(ParadoxResolutionTextValidator.definitionName("[[PARAM]def]"))
        Assert.assertFalse(ParadoxResolutionTextValidator.definitionName("a_[[PARAM]b]_c"))
        Assert.assertFalse(ParadoxResolutionTextValidator.definitionName("\\\\\$a"))
    }

    @Test
    fun definitionName_escapedOrSingleBracket() {
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("\\\$a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("\\[[P]a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("[a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.definitionName("a["))
    }

    // endregion

    // region localisationName

    @Test
    fun localisationName_valid() {
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("hero's_path.1-a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("loc name"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("a:b"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("\$"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("["))
    }

    @Test
    fun localisationName_empty() {
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationName(""))
    }

    @Test
    fun localisationName_parameterized() {
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationName("\$LOC\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationName("key_\$LOC\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationName("a\$b"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationName("[[PARAM]loc]"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationName("a_[[PARAM]b]_c"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationName("\\\\\$a"))
    }

    @Test
    fun localisationName_escapedOrSingleBracket() {
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("\\\$a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("\\[[P]a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("[a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationName("a["))
    }

    // endregion

    // region inlineScriptExpression

    @Test
    fun inlineScriptExpression_valid() {
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("my_inline_script"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("events/my_inline_script"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("common/sub/my.script-1"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("path with spaces"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("\$"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("["))
    }

    @Test
    fun inlineScriptExpression_empty() {
        Assert.assertFalse(ParadoxResolutionTextValidator.inlineScriptExpression(""))
    }

    @Test
    fun inlineScriptExpression_parameterized() {
        Assert.assertFalse(ParadoxResolutionTextValidator.inlineScriptExpression("\$SCRIPT\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.inlineScriptExpression("events/\$SCRIPT\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.inlineScriptExpression("a\$b"))
        Assert.assertFalse(ParadoxResolutionTextValidator.inlineScriptExpression("events/[[PARAM]a]"))
        Assert.assertFalse(ParadoxResolutionTextValidator.inlineScriptExpression("[[PARAM]b]"))
        Assert.assertFalse(ParadoxResolutionTextValidator.inlineScriptExpression("\\\\\$a"))
    }

    @Test
    fun inlineScriptExpression_escapedOrSingleBracket() {
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("events/\\\$a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("\\[[P]a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("events/[a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.inlineScriptExpression("a["))
    }

    // endregion

    // region parameterName

    @Test
    fun parameterName_valid() {
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("PARAM_1"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("param.1-a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("param's name"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("script"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("\$"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("["))
    }

    @Test
    fun parameterName_empty() {
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName(""))
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("", forInlineScript = true))
    }

    @Test
    fun parameterName_parameterized() {
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("\$PARAM\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("a_\$PARAM\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("a\$b"))
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("[[PARAM]b]"))
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("a_[[PARAM]b]_c"))
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("\$PARAM\$", forInlineScript = true))
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("[[PARAM]b]", forInlineScript = true))
    }

    @Test
    fun parameterName_escapedOrSingleBracket() {
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("\\\$a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("\\[[P]a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("[a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("a["))
    }

    @Test
    fun parameterName_forInlineScript() {
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("script", forInlineScript = false))
        Assert.assertFalse(ParadoxResolutionTextValidator.parameterName("script", forInlineScript = true))
        // 仅精确排除 "script"
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("SCRIPT", forInlineScript = true))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("my_script", forInlineScript = true))
        Assert.assertTrue(ParadoxResolutionTextValidator.parameterName("script_1", forInlineScript = true))
    }

    // endregion

    // region localisationParameterName

    @Test
    fun localisationParameterName_valid() {
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("PARAM_1"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("param's.1-a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("param with spaces"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("a:b"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("\$"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("["))
    }

    @Test
    fun localisationParameterName_empty() {
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationParameterName(""))
    }

    @Test
    fun localisationParameterName_parameterized() {
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationParameterName("\$PARAM\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationParameterName("p_\$PARAM\$"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationParameterName("a\$b"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationParameterName("[[PARAM]b]"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationParameterName("a_[[PARAM]b]_c"))
        Assert.assertFalse(ParadoxResolutionTextValidator.localisationParameterName("\\\\\$a"))
    }

    @Test
    fun localisationParameterName_escapedOrSingleBracket() {
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("\\\$a"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("\\[[P]a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("[a]"))
        Assert.assertTrue(ParadoxResolutionTextValidator.localisationParameterName("a["))
    }

    // endregion
}
