package icu.windea.pls.core.math

import org.junit.Assert
import org.junit.Test

/**
 * @see TextBasedMathExpressionEvaluator
 */
class TextBasedMathExpressionEvaluatorTest {
    @Test
    fun evaluate_simpleTest_1() {
        val source = "2.2"
        val expect = MathResult.from(2.2)
        assertEvaluate(expect, source)
    }

    @Test
    fun evaluate_simpleTest_2() {
        val source = "2.2 + 3.3"
        val expect = MathResult.from(5.5)
        assertEvaluate(expect, source)
    }

    @Test
    fun evaluate_simpleTest_3() {
        val source = "2. + .3"
        val expect = MathResult.from(2.3)
        assertEvaluate(expect, source)
    }

    @Test
    fun evaluate_simpleTest_failed_1() {
        val source = "2.2 + 3.3 = ?"
        assertEvaluateFailed(IllegalStateException::class.java, source)
    }

    @Test
    fun evaluate_simpleTest_failed_2() {
        val source = "2.2 + 3.3 + 4.5.6"
        assertEvaluateFailed(IllegalStateException::class.java, source)
    }

    @Test
    fun evaluate_complexTest_1() {
        val source = " 1 + 2 * 3 + (10 / 2 % 3 ^ 2) - | 1.0 - 2.0 | " // = 10.0
        val expect = MathResult.from(10.0)
        assertEvaluate(expect, source)
    }

    @Test
    fun evaluate_blankTextFails() {
        assertEvaluateFailed(IllegalStateException::class.java, "   ")
    }

    @Test
    fun evaluate_divisionByZeroFails() {
        assertEvaluateFailed(ArithmeticException::class.java, "1 / 0")
    }

    @Test
    fun evaluate_mismatchedParenthesesFails() {
        assertEvaluateFailed(IllegalStateException::class.java, "(1 + 2")
    }

    @Test
    fun evaluate_missingOperandFails() {
        assertEvaluateFailed(IllegalStateException::class.java, "1 +")
    }

    @Test
    fun evaluateOrNull_returnsResultForValidText() {
        Assert.assertEquals(MathResult.from(3), TextBasedMathExpressionEvaluator().evaluateOrNull("1 + 2"))
    }

    @Test
    fun evaluateOrNull_returnsNullForBlankText() {
        Assert.assertNull(TextBasedMathExpressionEvaluator().evaluateOrNull("  "))
    }

    @Test
    fun evaluateOrNull_returnsNullForUnscannableText() {
        Assert.assertNull(TextBasedMathExpressionEvaluator().evaluateOrNull("2.2 + 3.3 = ?"))
    }

    @Test
    fun evaluateOrNull_returnsNullForArithmeticFailure() {
        Assert.assertNull(TextBasedMathExpressionEvaluator().evaluateOrNull("1 % 0"))
    }

    private fun assertEvaluate(expect: MathResult, source: String) {
        Assert.assertEquals(expect, TextBasedMathExpressionEvaluator().evaluate(source))
    }

    private fun assertEvaluateFailed(expect: Class<out Throwable>, source: String) {
        Assert.assertThrows(expect) { TextBasedMathExpressionEvaluator().evaluate(source) }
    }
}
