package icu.windea.pls.config.configExpression

import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * @see CwtCardinalityExpression
 */
class CwtCardinalityExpressionTest {
    @Test
    fun resolve_parsesMinMaxAndLenientFlags() {
        data class Case(
            val expression: String,
            val expectedMin: Int,
            val expectedMax: Int?,
            val expectedLenientMin: Boolean,
            val expectedLenientMax: Boolean,
        )

        val cases = listOf(
            Case("", 0, null, false, false),
            Case("0..1", 0, 1, false, false),
            Case("0..inf", 0, null, false, false),
            Case("~1..10", 1, 10, true, false),
            Case("1..~10", 1, 10, false, true),
            Case("~1..~inf", 1, null, true, true),
        )
        collectMatrixFailures("CwtCardinalityExpression resolve matrix") {
            for (case in cases) {
                runCase(case.expression.ifEmpty { "<empty>" }) {
                    val e = CwtCardinalityExpression.resolve(case.expression)
                    assertEquals(case.expression, e.expressionString)
                    assertEquals(case.expectedMin, e.min)
                    assertEquals(case.expectedMax, e.max)
                    assertEquals(case.expectedLenientMin, e.lenientMin)
                    assertEquals(case.expectedLenientMax, e.lenientMax)
                    assertEquals(case.expression, e.toString())
                }
            }
        }
    }

    @Test
    fun resolve_emptyExpressionReturnsCachedSingleton() {
        val first = CwtCardinalityExpression.resolve("")
        val second = CwtCardinalityExpression.resolve("")
        assertEquals(first, second)
    }
}
