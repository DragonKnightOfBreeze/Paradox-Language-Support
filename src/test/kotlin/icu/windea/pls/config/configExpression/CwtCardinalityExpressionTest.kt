package icu.windea.pls.config.configExpression

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized

/**
 * @see CwtCardinalityExpression
 */
@RunWith(Enclosed::class)
class CwtCardinalityExpressionTest {
    @RunWith(Parameterized::class)
    class ResolveMatrixTests(
        private val expression: String,
        private val expectedMin: Int,
        private val expectedMax: Int?,
        private val expectedLenientMin: Boolean,
        private val expectedLenientMax: Boolean,
    ) {
        @Test
        fun resolve_parsesMinMaxAndLenientFlags() {
            val e = CwtCardinalityExpression.resolve(expression)
            assertEquals(expression, e.expressionString)
            assertEquals(expectedMin, e.min)
            assertEquals(expectedMax, e.max)
            assertEquals(expectedLenientMin, e.lenientMin)
            assertEquals(expectedLenientMax, e.lenientMax)
            assertEquals(expression, e.toString())
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): Collection<Array<Any?>> = listOf(
                arrayOf("", 0, null, false, false),
                arrayOf("0..1", 0, 1, false, false),
                arrayOf("0..inf", 0, null, false, false),
                arrayOf("~1..10", 1, 10, true, false),
                arrayOf("1..~10", 1, 10, false, true),
                arrayOf("~1..~inf", 1, null, true, true),
            )
        }
    }

    @RunWith(JUnit4::class)
    class UnitTests {
        @Test
        fun resolve_emptyExpressionReturnsCachedSingleton() {
            val first = CwtCardinalityExpression.resolve("")
            val second = CwtCardinalityExpression.resolve("")
            assertEquals(first, second)
        }
    }
}
