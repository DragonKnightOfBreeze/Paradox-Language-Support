package icu.windea.pls.script.psi

import com.intellij.psi.tree.TokenSet
import icu.windea.pls.script.psi.ParadoxScriptElementTypes.*
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxScriptTokenSets
 */
class ParadoxScriptTokenSetsTest {
    @Test
    fun separators_containExpectedTokensWithoutDuplicates() {
        assertTokensWithoutDuplicates("SEPARATORS", ParadoxScriptTokenSets.SEPARATORS)
        assertTokensWithoutDuplicates("PROPERTY_SEPARATORS", ParadoxScriptTokenSets.PROPERTY_SEPARATORS)
    }

    private fun assertTokensWithoutDuplicates(name: String, tokenSet: TokenSet) {
        val actual = tokenSet.types
        val expected = setOf(EQUAL_SIGN, NOT_EQUAL_SIGN, LT_SIGN, GT_SIGN, LE_SIGN, GE_SIGN, SAFE_ASSIGN_SIGN, SAFE_CALL_ASSIGN_SIGN)
        // 若 TokenSet 中出现重复条目，types 的长度会大于去重后的长度，因此不能只比较集合
        Assert.assertEquals("$name should not contain duplicate tokens", actual.size, actual.distinct().size)
        Assert.assertEquals("$name should contain expected tokens", expected, actual.toSet())
    }
}
