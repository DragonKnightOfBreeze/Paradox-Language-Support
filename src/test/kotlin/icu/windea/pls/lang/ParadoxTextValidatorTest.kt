package icu.windea.pls.lang

import icu.windea.pls.lang.text.ParadoxTextValidator
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxTextValidator
 */
class ParadoxTextValidatorTest {
    @Test
    fun checkScriptedVariableName_acceptsOnlyIdentifierChars() {
        Assert.assertTrue(ParadoxTextValidator.scriptedVariableName("my_var_1"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName(""))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my.var"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my-var"))
        Assert.assertFalse(ParadoxTextValidator.scriptedVariableName("my var"))
    }

    @Test
    fun checkScriptPropertyNameAndDefinitionName_allowsDotsAndHyphens() {
        Assert.assertTrue(ParadoxTextValidator.scriptPropertyName("ns.event-1_a"))
        Assert.assertTrue(ParadoxTextValidator.definitionName("ns.event-1_a"))
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName(""))
        Assert.assertFalse(ParadoxTextValidator.scriptPropertyName("a'b"))
        Assert.assertFalse(ParadoxTextValidator.definitionName(""))
        Assert.assertFalse(ParadoxTextValidator.definitionName("a b"))
    }

    @Test
    fun checkLocalisationPropertyName_allowsDotsAndHyphensOnly() {
        Assert.assertTrue(ParadoxTextValidator.localisationPropertyName("key.sub-1"))
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName(""))
        Assert.assertFalse(ParadoxTextValidator.localisationPropertyName("key'1"))
    }

    @Test
    fun checkLocalisationNameAndParameterName_allowsApostrophesDotsAndHyphens() {
        Assert.assertTrue(ParadoxTextValidator.localisationName("hero's_path.1-a"))
        Assert.assertTrue(ParadoxTextValidator.localisationParameterName("param's.1-a"))
        Assert.assertFalse(ParadoxTextValidator.localisationName(""))
        Assert.assertFalse(ParadoxTextValidator.localisationName("bad name"))
        Assert.assertFalse(ParadoxTextValidator.localisationParameterName(""))
        Assert.assertFalse(ParadoxTextValidator.localisationParameterName("bad:name"))
    }

    @Test
    fun checkParameterName_acceptsOnlyIdentifierChars() {
        Assert.assertTrue(ParadoxTextValidator.parameterName("PARAM_1"))
        Assert.assertFalse(ParadoxTextValidator.parameterName(""))
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM.1"))
        Assert.assertFalse(ParadoxTextValidator.parameterName("PARAM'1"))
    }
}
