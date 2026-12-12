package icu.windea.pls.model.expressions

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxDefinitionSubtypeExpression
 */
class ParadoxDefinitionSubtypeExpressionTest {
    @Test
    fun matches_positiveSubtype() {
        val expr = ParadoxDefinitionSubtypeExpression.resolve("rare")
        Assert.assertTrue(expr.matches(listOf("rare", "dangerous")))
        Assert.assertFalse(expr.matches(listOf("dangerous")))
    }

    @Test
    fun matches_negatedSubtype() {
        val expr = ParadoxDefinitionSubtypeExpression.resolve("!hidden")
        Assert.assertTrue(expr.matches(listOf("rare")))
        Assert.assertTrue(expr.matches(emptyList()))
        Assert.assertFalse(expr.matches(listOf("hidden")))
    }

    @Test
    fun matches_conjunctionWithPositiveAndNegatedParts() {
        val expr = ParadoxDefinitionSubtypeExpression.resolve("rare&!hidden")
        Assert.assertEquals(2, expr.parts.size)
        Assert.assertTrue(expr.matches(listOf("rare", "dangerous")))
        Assert.assertFalse(expr.matches(listOf("rare", "hidden")))
        Assert.assertFalse(expr.matches(listOf("dangerous")))
    }

    @Test
    fun equals_and_hashCode_dependOnText() {
        val a = ParadoxDefinitionSubtypeExpression.resolve("rare&!hidden")
        val b = ParadoxDefinitionSubtypeExpression.resolve("rare&!hidden")
        Assert.assertEquals(a, b)
        Assert.assertEquals(a.hashCode(), b.hashCode())
        Assert.assertEquals("rare&!hidden", a.toString())
    }
}
