package icu.windea.pls.script.codeInsight.highlighting

import icu.windea.pls.script.psi.ParadoxScriptElementTypes
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxScriptBraceMatcher
 */
class ParadoxScriptBraceMatcherTest {
    private val matcher = ParadoxScriptBraceMatcher()

    @Test
    fun pairs_coversAllScriptBracePairsAndStructuralFlags() {
        val pairs = matcher.pairs.map { Triple(it.leftBraceType, it.rightBraceType, it.isStructural) }
        Assert.assertEquals(
            listOf(
                Triple(ParadoxScriptElementTypes.LEFT_BRACE, ParadoxScriptElementTypes.RIGHT_BRACE, true),
                Triple(ParadoxScriptElementTypes.PARAMETER_START, ParadoxScriptElementTypes.PARAMETER_END, false),
                Triple(ParadoxScriptElementTypes.LEFT_BRACKET, ParadoxScriptElementTypes.RIGHT_BRACKET, false),
                Triple(ParadoxScriptElementTypes.NESTED_LEFT_BRACKET, ParadoxScriptElementTypes.NESTED_RIGHT_BRACKET, false),
                Triple(ParadoxScriptElementTypes.INLINE_MATH_START, ParadoxScriptElementTypes.INLINE_MATH_END, true),
                Triple(ParadoxScriptElementTypes.LABS_SIGN, ParadoxScriptElementTypes.RABS_SIGN, false),
                Triple(ParadoxScriptElementTypes.LP_SIGN, ParadoxScriptElementTypes.RP_SIGN, true),
            ),
            pairs,
        )
    }

    @Test
    fun isPairedBracesAllowedBeforeType_returnsTrue() {
        Assert.assertTrue(matcher.isPairedBracesAllowedBeforeType(ParadoxScriptElementTypes.LEFT_BRACE, null))
        Assert.assertTrue(matcher.isPairedBracesAllowedBeforeType(ParadoxScriptElementTypes.INLINE_MATH_START, ParadoxScriptElementTypes.INT_NUMBER_TOKEN))
    }

    @Test
    fun getCodeConstructStart_returnsOpeningBraceOffset() {
        Assert.assertEquals(24, matcher.getCodeConstructStart(null, 24))
    }
}
