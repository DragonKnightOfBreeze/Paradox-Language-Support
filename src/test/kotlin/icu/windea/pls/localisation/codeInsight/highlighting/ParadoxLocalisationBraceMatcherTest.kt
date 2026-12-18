package icu.windea.pls.localisation.codeInsight.highlighting

import icu.windea.pls.localisation.psi.ParadoxLocalisationElementTypes
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxLocalisationBraceMatcher
 */
class ParadoxLocalisationBraceMatcherTest {
    private val matcher = ParadoxLocalisationBraceMatcher()

    @Test
    fun pairs_coversAllLocalisationBracePairsAndStructuralFlags() {
        val pairs = matcher.pairs.map { Triple(it.leftBraceType, it.rightBraceType, it.isStructural) }
        Assert.assertEquals(
            listOf(
                Triple(ParadoxLocalisationElementTypes.LEFT_QUOTE, ParadoxLocalisationElementTypes.RIGHT_QUOTE, true),
                Triple(ParadoxLocalisationElementTypes.COLORFUL_TEXT_START, ParadoxLocalisationElementTypes.COLORFUL_TEXT_END, false),
                Triple(ParadoxLocalisationElementTypes.PARAMETER_START, ParadoxLocalisationElementTypes.PARAMETER_END, true),
                Triple(ParadoxLocalisationElementTypes.LEFT_BRACKET, ParadoxLocalisationElementTypes.RIGHT_BRACKET, true),
                Triple(ParadoxLocalisationElementTypes.ICON_START, ParadoxLocalisationElementTypes.ICON_END, false),
                Triple(ParadoxLocalisationElementTypes.LEFT_SINGLE_QUOTE, ParadoxLocalisationElementTypes.RIGHT_SINGLE_QUOTE, false),
                Triple(ParadoxLocalisationElementTypes.TEXT_FORMAT_START, ParadoxLocalisationElementTypes.TEXT_FORMAT_END, true),
                Triple(ParadoxLocalisationElementTypes.TEXT_ICON_START, ParadoxLocalisationElementTypes.TEXT_ICON_END, false),
                Triple(ParadoxLocalisationElementTypes.TAGGED_PARAMETER_START, ParadoxLocalisationElementTypes.TAGGED_PARAMETER_END, true),
            ),
            pairs,
        )
    }

    @Test
    fun isPairedBracesAllowedBeforeType_returnsTrue() {
        Assert.assertTrue(matcher.isPairedBracesAllowedBeforeType(ParadoxLocalisationElementTypes.LEFT_BRACKET, null))
        Assert.assertTrue(matcher.isPairedBracesAllowedBeforeType(ParadoxLocalisationElementTypes.TEXT_FORMAT_START, ParadoxLocalisationElementTypes.TEXT_TOKEN))
    }

    @Test
    fun getCodeConstructStart_returnsOpeningBraceOffset() {
        Assert.assertEquals(8, matcher.getCodeConstructStart(null, 8))
    }
}
