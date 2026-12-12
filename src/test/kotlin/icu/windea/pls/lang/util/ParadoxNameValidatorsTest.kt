package icu.windea.pls.lang.util

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxNameValidators
 */
class ParadoxNameValidatorsTest {
    @Test
    fun checkScriptedVariableName_acceptsOnlyIdentifierChars() {
        Assert.assertTrue(ParadoxNameValidators.checkScriptedVariableName("my_var_1"))
        Assert.assertFalse(ParadoxNameValidators.checkScriptedVariableName(""))
        Assert.assertFalse(ParadoxNameValidators.checkScriptedVariableName("my.var"))
        Assert.assertFalse(ParadoxNameValidators.checkScriptedVariableName("my-var"))
        Assert.assertFalse(ParadoxNameValidators.checkScriptedVariableName("my var"))
    }

    @Test
    fun checkScriptPropertyNameAndDefinitionName_allowsDotsAndHyphens() {
        Assert.assertTrue(ParadoxNameValidators.checkScriptPropertyName("ns.event-1_a"))
        Assert.assertTrue(ParadoxNameValidators.checkDefinitionName("ns.event-1_a"))
        Assert.assertFalse(ParadoxNameValidators.checkScriptPropertyName(""))
        Assert.assertFalse(ParadoxNameValidators.checkScriptPropertyName("a'b"))
        Assert.assertFalse(ParadoxNameValidators.checkDefinitionName(""))
        Assert.assertFalse(ParadoxNameValidators.checkDefinitionName("a b"))
    }

    @Test
    fun checkLocalisationPropertyName_allowsDotsAndHyphensOnly() {
        Assert.assertTrue(ParadoxNameValidators.checkLocalisationPropertyName("key.sub-1"))
        Assert.assertFalse(ParadoxNameValidators.checkLocalisationPropertyName(""))
        Assert.assertFalse(ParadoxNameValidators.checkLocalisationPropertyName("key'1"))
    }

    @Test
    fun checkLocalisationNameAndParameterName_allowsApostrophesDotsAndHyphens() {
        Assert.assertTrue(ParadoxNameValidators.checkLocalisationName("hero's_path.1-a"))
        Assert.assertTrue(ParadoxNameValidators.checkLocalisationParameterName("param's.1-a"))
        Assert.assertFalse(ParadoxNameValidators.checkLocalisationName(""))
        Assert.assertFalse(ParadoxNameValidators.checkLocalisationName("bad name"))
        Assert.assertFalse(ParadoxNameValidators.checkLocalisationParameterName(""))
        Assert.assertFalse(ParadoxNameValidators.checkLocalisationParameterName("bad:name"))
    }

    @Test
    fun checkParameterName_acceptsOnlyIdentifierChars() {
        Assert.assertTrue(ParadoxNameValidators.checkParameterName("PARAM_1"))
        Assert.assertFalse(ParadoxNameValidators.checkParameterName(""))
        Assert.assertFalse(ParadoxNameValidators.checkParameterName("PARAM.1"))
        Assert.assertFalse(ParadoxNameValidators.checkParameterName("PARAM'1"))
    }
}
