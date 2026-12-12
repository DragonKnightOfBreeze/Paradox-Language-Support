package icu.windea.pls.script.psi

import icu.windea.pls.script.psi.ParadoxScriptElementTypes.*
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxScriptTokenSets
 */
class ParadoxScriptTokenSetsTest {
    @Test
    fun separators_containExpectedTokens() {
        val expected = arrayOf(EQUAL_SIGN, NOT_EQUAL_SIGN, LT_SIGN, GT_SIGN, LE_SIGN, GE_SIGN, SAFE_ASSIGN_SIGN, SAFE_CALL_ASSIGN_SIGN)
        Assert.assertEquals(expected.toSet(), ParadoxScriptTokenSets.SEPARATORS.types.toSet())
        Assert.assertEquals(expected.toSet(), ParadoxScriptTokenSets.PROPERTY_SEPARATORS.types.toSet())
    }
}
