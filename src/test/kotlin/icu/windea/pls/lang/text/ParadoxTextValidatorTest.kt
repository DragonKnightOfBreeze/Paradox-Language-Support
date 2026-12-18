package icu.windea.pls.lang.text

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxTextValidator
 */
class ParadoxTextValidatorTest {
    // region scriptPropertyName

    @Test
    fun scriptPropertyName_valid() {
        Assert.assertTrue(ParadoxTextValidator.scriptPropertyName("ns.event-1_a"))
        Assert.assertTrue(ParadoxTextValidator.scriptPropertyName("123"))
        Assert.assertTrue(ParadoxTextValidator.scriptPropertyName("_"))
        Assert.assertTrue(ParadoxTextValidator.scriptPropertyName(".-"))
        Assert.assertTrue(ParadoxTextValidator.scriptPropertyName("\$prop"))
    }

    @Test
    fun scriptPropertyName_empty() {
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName(""))
    }

    @Test
    fun scriptPropertyName_invalidChars() {
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName("a'b"))
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName("a b"))
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName("a\tb"))
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName("a:b"))
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName("a/b"))
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName("a@b"))
    }

    // endregion

    // region localisationPropertyName

    @Test
    fun localisationPropertyName_valid() {
        Assert.assertTrue(ParadoxTextValidator.localisationPropertyName("key.sub-1_a"))
        Assert.assertTrue(ParadoxTextValidator.localisationPropertyName("123"))
        Assert.assertTrue(ParadoxTextValidator.localisationPropertyName("_"))
        Assert.assertTrue(ParadoxTextValidator.localisationPropertyName(".-"))
        Assert.assertTrue(ParadoxTextValidator.localisationPropertyName("\$key"))
    }

    @Test
    fun localisationPropertyName_empty() {
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName(""))
    }

    @Test
    fun localisationPropertyName_invalidChars() {
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName("key'1"))
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName("key 1"))
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName("key\t1"))
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName("key:1"))
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName("key/1"))
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName("key@1"))
    }

    // endregion

    // region scriptedVariableName

    @Test
    fun scriptedVariableName_valid() {
        Assert.assertTrue(ParadoxTextValidator.scriptedVariableName("my_var_1"))
        Assert.assertTrue(ParadoxTextValidator.scriptedVariableName("1_var"))
        Assert.assertTrue(ParadoxTextValidator.scriptedVariableName("_"))
        Assert.assertTrue(ParadoxTextValidator.scriptedVariableName("\$var"))
    }

    @Test
    fun scriptedVariableName_empty() {
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName(""))
    }

    @Test
    fun scriptedVariableName_invalidChars() {
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my.var"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my-var"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my'var"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my var"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my\tvar"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my:var"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my/var"))
    }

    // endregion

    // region definitionName

    @Test
    fun definitionName_valid() {
        Assert.assertTrue(ParadoxTextValidator.definitionName("ns.event-1_a"))
        Assert.assertTrue(ParadoxTextValidator.definitionName("1_event"))
        Assert.assertTrue(ParadoxTextValidator.definitionName("_"))
        Assert.assertTrue(ParadoxTextValidator.definitionName(".-"))
        Assert.assertTrue(ParadoxTextValidator.definitionName("\$def"))
    }

    @Test
    fun definitionName_empty() {
        Assert.assertFalse(ParadoxTextValidator.definitionName(""))
    }

    @Test
    fun definitionName_invalidChars() {
        Assert.assertFalse(ParadoxTextValidator.definitionName("a'b"))
        Assert.assertFalse(ParadoxTextValidator.definitionName("a b"))
        Assert.assertFalse(ParadoxTextValidator.definitionName("a\tb"))
        Assert.assertFalse(ParadoxTextValidator.definitionName("a:b"))
        Assert.assertFalse(ParadoxTextValidator.definitionName("a/b"))
        Assert.assertFalse(ParadoxTextValidator.definitionName("a@b"))
    }

    // endregion

    // region localisationName

    @Test
    fun localisationName_valid() {
        Assert.assertTrue(ParadoxTextValidator.localisationName("hero's_path.1-a"))
        Assert.assertTrue(ParadoxTextValidator.localisationName("1_loc"))
        Assert.assertTrue(ParadoxTextValidator.localisationName("_"))
        Assert.assertTrue(ParadoxTextValidator.localisationName(".-'"))
        Assert.assertTrue(ParadoxTextValidator.localisationName("\$loc"))
    }

    @Test
    fun localisationName_empty() {
        Assert.assertFalse(ParadoxTextValidator.localisationName(""))
    }

    @Test
    fun localisationName_invalidChars() {
        Assert.assertFalse(ParadoxTextValidator.localisationName("bad name"))
        Assert.assertFalse(ParadoxTextValidator.localisationName("bad\tname"))
        Assert.assertFalse(ParadoxTextValidator.localisationName("bad:name"))
        Assert.assertFalse(ParadoxTextValidator.localisationName("bad/name"))
        Assert.assertFalse(ParadoxTextValidator.localisationName("bad\"name"))
    }

    // endregion

    // region parameterName

    @Test
    fun parameterName_valid() {
        Assert.assertTrue(ParadoxTextValidator.parameterName("PARAM_1"))
        Assert.assertTrue(ParadoxTextValidator.parameterName("1_PARAM"))
        Assert.assertTrue(ParadoxTextValidator.parameterName("_"))
        Assert.assertTrue(ParadoxTextValidator.parameterName("\$PARAM"))
    }

    @Test
    fun parameterName_empty() {
        Assert.assertFalse(ParadoxTextValidator.parameterName(""))
    }

    @Test
    fun parameterName_invalidChars() {
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM.1"))
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM-1"))
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM'1"))
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM 1"))
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM\t1"))
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM:1"))
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM/1"))
    }

    // endregion

    // region localisationParameterName

    @Test
    fun localisationParameterName_valid() {
        Assert.assertTrue(ParadoxTextValidator.localisationParameterName("param's.1-a"))
        Assert.assertTrue(ParadoxTextValidator.localisationParameterName("1_param"))
        Assert.assertTrue(ParadoxTextValidator.localisationParameterName("_"))
        Assert.assertTrue(ParadoxTextValidator.localisationParameterName(".-'"))
        Assert.assertTrue(ParadoxTextValidator.localisationParameterName("\$param"))
    }

    @Test
    fun localisationParameterName_empty() {
        Assert.assertFalse(ParadoxTextValidator.localisationParameterName(""))
    }

    @Test
    fun localisationParameterName_invalidChars() {
        Assert.assertFalse(ParadoxTextValidator.localisationParameterName("bad name"))
        Assert.assertFalse(ParadoxTextValidator.localisationParameterName("bad\tname"))
        Assert.assertFalse(ParadoxTextValidator.localisationParameterName("bad:name"))
        Assert.assertFalse(ParadoxTextValidator.localisationParameterName("bad/name"))
        Assert.assertFalse(ParadoxTextValidator.localisationParameterName("bad\"name"))
    }

    // endregion
}
