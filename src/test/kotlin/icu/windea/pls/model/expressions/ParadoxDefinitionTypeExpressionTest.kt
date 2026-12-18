package icu.windea.pls.model.expressions

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxDefinitionTypeExpression
 */
class ParadoxDefinitionTypeExpressionTest {
    @Test
    fun resolve_singleTypeWithoutSubtypes() {
        val expr = ParadoxDefinitionTypeExpression.resolve("event")
        Assert.assertEquals("event", expr.type)
        Assert.assertTrue(expr.subtypes.isEmpty())
        val (type, subtypes) = expr
        Assert.assertEquals("event", type)
        Assert.assertTrue(subtypes.isEmpty())
        Assert.assertEquals("event", expr.toString())
    }

    @Test
    fun resolve_typeWithMultipleSubtypes() {
        val expr = ParadoxDefinitionTypeExpression.resolve("event.hidden.country_event")
        Assert.assertEquals("event", expr.type)
        Assert.assertEquals(listOf("hidden", "country_event"), expr.subtypes)
    }

    @Test
    fun matches_checksTypeAndAllSubtypes() {
        val expr = ParadoxDefinitionTypeExpression.resolve("event.hidden")
        Assert.assertTrue(expr.matches("event", listOf("hidden", "country_event")))
        Assert.assertTrue(expr.matches("event.country_event.hidden"))
        Assert.assertTrue(expr.matches(ParadoxDefinitionTypeExpression.resolve("event.hidden")))
        Assert.assertFalse(expr.matches("event", listOf("country_event")))
        Assert.assertFalse(expr.matches("civic.hidden"))
    }

    @Test
    fun equals_and_hashCode_dependOnText() {
        val a = ParadoxDefinitionTypeExpression.resolve("event.hidden")
        val b = ParadoxDefinitionTypeExpression.resolve("event.hidden")
        val c = ParadoxDefinitionTypeExpression.resolve("event.other")
        Assert.assertEquals(a, b)
        Assert.assertEquals(a.hashCode(), b.hashCode())
        Assert.assertNotEquals(a, c)
    }
}
