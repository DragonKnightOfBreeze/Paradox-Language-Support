package icu.windea.pls.lang.util

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxMarkerManager
 */
class ParadoxMarkerManagerTest {
    @Test
    fun isLeftMarker_withoutExpression() {
        for (c in listOf('(', '[', '{', '<')) {
            Assert.assertTrue("Expected left marker: $c", ParadoxMarkerManager.isLeftMarker(c))
        }
        for (c in listOf(')', ']', '}', '>', 'a', '|')) {
            Assert.assertFalse("Unexpected left marker: $c", ParadoxMarkerManager.isLeftMarker(c))
        }
    }

    @Test
    fun isLeftOrRightMarker_withoutExpression() {
        for (c in listOf('(', ')', '[', ']', '{', '}', '<', '>')) {
            Assert.assertTrue("Expected marker: $c", ParadoxMarkerManager.isLeftOrRightMarker(c))
        }
        for (c in listOf('a', '.', ':', '|', ' ')) {
            Assert.assertFalse("Unexpected marker: $c", ParadoxMarkerManager.isLeftOrRightMarker(c))
        }
    }

    @Test
    fun getMatchedMarkerFromLeft() {
        Assert.assertEquals(')', ParadoxMarkerManager.getMatchedMarkerFromLeft('('))
        Assert.assertEquals(']', ParadoxMarkerManager.getMatchedMarkerFromLeft('['))
        Assert.assertEquals('}', ParadoxMarkerManager.getMatchedMarkerFromLeft('{'))
        Assert.assertEquals('>', ParadoxMarkerManager.getMatchedMarkerFromLeft('<'))
        Assert.assertNull(ParadoxMarkerManager.getMatchedMarkerFromLeft(')'))
        Assert.assertNull(ParadoxMarkerManager.getMatchedMarkerFromLeft('a'))
    }

    @Test
    fun getMatchedMarker() {
        Assert.assertEquals(')', ParadoxMarkerManager.getMatchedMarker('('))
        Assert.assertEquals('(', ParadoxMarkerManager.getMatchedMarker(')'))
        Assert.assertEquals(']', ParadoxMarkerManager.getMatchedMarker('['))
        Assert.assertEquals('[', ParadoxMarkerManager.getMatchedMarker(']'))
        Assert.assertEquals('}', ParadoxMarkerManager.getMatchedMarker('{'))
        Assert.assertEquals('{', ParadoxMarkerManager.getMatchedMarker('}'))
        Assert.assertEquals('>', ParadoxMarkerManager.getMatchedMarker('<'))
        Assert.assertEquals('<', ParadoxMarkerManager.getMatchedMarker('>'))
        Assert.assertNull(ParadoxMarkerManager.getMatchedMarker('a'))
    }
}
