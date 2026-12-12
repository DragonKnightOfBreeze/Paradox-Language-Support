package icu.windea.pls.cwt.codeInsight.highlighting

import icu.windea.pls.cwt.psi.CwtElementTypes
import org.junit.Assert
import org.junit.Test

/**
 * @see CwtBraceMatcher
 */
class CwtBraceMatcherTest {
    private val matcher = CwtBraceMatcher()

    @Test
    fun pairs_containsStructuralCurlyBraces() {
        val pairs = matcher.pairs
        Assert.assertEquals(1, pairs.size)
        val pair = pairs.single()
        Assert.assertEquals(CwtElementTypes.LEFT_BRACE, pair.leftBraceType)
        Assert.assertEquals(CwtElementTypes.RIGHT_BRACE, pair.rightBraceType)
        Assert.assertTrue(pair.isStructural)
    }

    @Test
    fun isPairedBracesAllowedBeforeType_returnsTrue() {
        Assert.assertTrue(matcher.isPairedBracesAllowedBeforeType(CwtElementTypes.LEFT_BRACE, null))
        Assert.assertTrue(matcher.isPairedBracesAllowedBeforeType(CwtElementTypes.LEFT_BRACE, CwtElementTypes.PROPERTY_KEY_TOKEN))
    }

    @Test
    fun getCodeConstructStart_returnsOpeningBraceOffset() {
        Assert.assertEquals(12, matcher.getCodeConstructStart(null, 12))
    }
}
