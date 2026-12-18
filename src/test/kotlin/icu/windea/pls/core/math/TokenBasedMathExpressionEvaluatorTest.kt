package icu.windea.pls.core.math

import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

/**
 * @see TokenBasedMathExpressionEvaluator
 */
class TokenBasedMathExpressionEvaluatorTest {
    // region Evaluate

    @Test
    fun evaluate_simpleTest_1() {
        val source = listOf(
            MathToken.Operand(MathResult.from(2.2)),
        )
        val expect = MathResult.from(2.2)
        assertEvaluate(expect, source)
    }

    @Test
    fun evaluate_simpleTest_2() {
        val source = listOf(
            MathToken.Operand(MathResult.from(2.2)),
            MathToken.Operator.Plus,
            MathToken.Operand(MathResult.from(3.3)),
        )
        val expect = MathResult.from(5.5)
        assertEvaluate(expect, source)
    }

    @Test
    fun evaluate_simpleTest_3() {
        val source = listOf(
            MathToken.Operand(MathResult.from(2.0)),
            MathToken.Operator.Plus,
            MathToken.Operand(MathResult.from(0.3)),
        )
        val expect = MathResult.from(2.3)
        assertEvaluate(expect, source)
    }

    @Test
    fun evaluate_complexTest_1() {
        val source = listOf(
            MathToken.Operand(MathResult.from(1)),
            MathToken.Operator.Plus,
            MathToken.Operand(MathResult.from(2)),
            MathToken.Operator.Times,
            MathToken.Operand(MathResult.from(3)),
            MathToken.Operator.Plus,
            MathToken.Operator.LeftPar,
            MathToken.Operand(MathResult.from(10)),
            MathToken.Operator.Div,
            MathToken.Operand(MathResult.from(2)),
            MathToken.Operator.Mod,
            MathToken.Operand(MathResult.from(3)),
            MathToken.Operator.Pow,
            MathToken.Operand(MathResult.from(2)),
            MathToken.Operator.RightPar,
            MathToken.Operator.Minus,
            MathToken.Operator.LeftAbs,
            MathToken.Operand(MathResult.from(1.0)),
            MathToken.Operator.Minus,
            MathToken.Operand(MathResult.from(2.0)),
            MathToken.Operator.RightAbs,
        )
        val expect = MathResult.from(10.0)
        assertEvaluate(expect, source)
    }

    private fun assertEvaluate(expect: MathResult, source: List<MathToken>) {
        Assert.assertEquals(expect, TokenBasedMathExpressionEvaluator().evaluate(source))
    }

    // endregion

    // region evaluateOrNull

    @Test
    fun evaluateOrNull_returnsResultForValidTokens() {
        val tokens = listOf(
            MathToken.Operand(MathResult.from(1)),
            MathToken.Operator.Plus,
            MathToken.Operand(MathResult.from(2)),
        )
        Assert.assertEquals(MathResult.from(3), TokenBasedMathExpressionEvaluator().evaluateOrNull(tokens))
    }

    @Test
    fun evaluateOrNull_returnsNullInsteadOfThrowingForArithmeticFailure() {
        val tokens = listOf(
            MathToken.Operand(MathResult.from(1)),
            MathToken.Operator.Div,
            MathToken.Operand(MathResult.from(0)),
        )
        Assert.assertNull(TokenBasedMathExpressionEvaluator().evaluateOrNull(tokens))
    }

    @Test
    fun evaluateOrNull_returnsNullForEmptyTokens() {
        Assert.assertNull(TokenBasedMathExpressionEvaluator().evaluateOrNull(emptyList()))
    }

    // endregion

    // region Failure Matrix

    /**
     * 校验失败矩阵中每一组输入在 [TokenBasedMathExpressionEvaluator.evaluate] 下抛出预期异常类型。
     */
    @Test
    fun evaluate_throwsExpectedException() {
        collectMatrixFailures("evaluate failure matrix") {
            for ((caseName, tokens, expectedException) in failureMatrixCases) {
                runCase(caseName) {
                    Assert.assertThrows(expectedException) { TokenBasedMathExpressionEvaluator().evaluate(tokens) }
                }
            }
        }
    }

    /**
     * 校验失败矩阵中每一组输入在 [TokenBasedMathExpressionEvaluator.evaluateOrNull] 下返回 `null`。
     */
    @Test
    fun evaluateOrNull_returnsNull() {
        collectMatrixFailures("evaluateOrNull failure matrix") {
            for ((caseName, tokens, _) in failureMatrixCases) {
                runCase(caseName) {
                    Assert.assertNull(TokenBasedMathExpressionEvaluator().evaluateOrNull(tokens))
                }
            }
        }
    }

    private companion object {
        private fun operand(value: Int) = MathToken.Operand(MathResult.from(value))
        private fun operand(value: Double) = MathToken.Operand(MathResult.from(value))

        private val failureMatrixCases: List<Triple<String, List<MathToken>, Class<out Throwable>>> = listOf(
            Triple("empty tokens", emptyList(), IllegalStateException::class.java),
            Triple("adjacent operands", listOf(operand(1), operand(2)), IllegalStateException::class.java),
            Triple("division by zero", listOf(operand(1), MathToken.Operator.Div, operand(0)), ArithmeticException::class.java),
            Triple("modulo by zero", listOf(operand(1), MathToken.Operator.Mod, operand(0)), ArithmeticException::class.java),
            Triple("NaN operand", listOf(operand(Double.NaN)), ArithmeticException::class.java),
            Triple("infinite operand", listOf(operand(Double.POSITIVE_INFINITY)), ArithmeticException::class.java),
            Triple("missing right operand", listOf(operand(1), MathToken.Operator.Plus), IllegalStateException::class.java),
            Triple("missing left operand of non-unary operator", listOf(MathToken.Operator.Times, operand(1)), IllegalStateException::class.java),
            Triple("unary operator without operand", listOf(MathToken.Operator.Minus), IllegalStateException::class.java),
            Triple("unclosed left parenthesis", listOf(MathToken.Operator.LeftPar, operand(1)), IllegalStateException::class.java),
            Triple("unopened right parenthesis", listOf(operand(1), MathToken.Operator.RightPar), IllegalStateException::class.java),
            Triple("unclosed left absolute sign", listOf(MathToken.Operator.LeftAbs, operand(1)), IllegalStateException::class.java),
            Triple("unopened right absolute sign", listOf(operand(1), MathToken.Operator.RightAbs), IllegalStateException::class.java),
            Triple("empty absolute sign", listOf(MathToken.Operator.LeftAbs, MathToken.Operator.RightAbs), IllegalStateException::class.java),
        )
    }

    // endregion
}
