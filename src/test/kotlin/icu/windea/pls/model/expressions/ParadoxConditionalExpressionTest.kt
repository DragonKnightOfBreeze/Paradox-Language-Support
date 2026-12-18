package icu.windea.pls.model.expressions

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxConditionalExpression
 */
class ParadoxConditionalExpressionTest {
    @Test
    fun matches_positiveParameter() {
        val expr = ParadoxConditionalExpression.resolve("PARAM")
        Assert.assertTrue(expr.matches(listOf("PARAM", "OTHER")))
        Assert.assertFalse(expr.matches(listOf("OTHER")))
        Assert.assertFalse(expr.matches(null))
    }

    @Test
    fun matches_negatedParameter() {
        val expr = ParadoxConditionalExpression.resolve("!PARAM")
        Assert.assertTrue(expr.matches(null))
        Assert.assertTrue(expr.matches(emptyList()))
        Assert.assertTrue(expr.matches(listOf("OTHER")))
        Assert.assertFalse(expr.matches(listOf("PARAM")))
    }

    @Test
    fun equals_hashCode_toString() {
        val a = ParadoxConditionalExpression.resolve("!PARAM")
        val b = ParadoxConditionalExpression.resolve("!PARAM")
        Assert.assertEquals(a, b)
        Assert.assertEquals(a.hashCode(), b.hashCode())
        Assert.assertEquals("!PARAM", a.toString())
    }
}
