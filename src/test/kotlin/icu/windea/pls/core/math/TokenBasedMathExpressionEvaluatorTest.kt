package icu.windea.pls.core.math

import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized

/**
 * @see TokenBasedMathExpressionEvaluator
 */
@RunWith(Enclosed::class)
class TokenBasedMathExpressionEvaluatorTest {
    // region Evaluate

    @RunWith(JUnit4::class)
    class EvaluateTests {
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
    }

    // endregion

    // region evaluateOrNull

    @RunWith(JUnit4::class)
    class EvaluateOrNullTests {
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
    }

    // endregion

    // region Failure Matrix

    /**
     * 每一行同时校验 [TokenBasedMathExpressionEvaluator.evaluate] 抛出的异常类型与 [TokenBasedMathExpressionEvaluator.evaluateOrNull] 返回 `null`。
     */
    @RunWith(Parameterized::class)
    class FailureMatrixTests(
        @Suppress("unused") private val caseName: String,
        private val tokens: List<MathToken>,
        private val expectedException: Class<out Throwable>,
    ) {
        @Test
        fun evaluate_throwsExpectedException() {
            Assert.assertThrows(expectedException) { TokenBasedMathExpressionEvaluator().evaluate(tokens) }
        }

        @Test
        fun evaluateOrNull_returnsNull() {
            Assert.assertNull(TokenBasedMathExpressionEvaluator().evaluateOrNull(tokens))
        }

        companion object {
            private fun operand(value: Int) = MathToken.Operand(MathResult.from(value))
            private fun operand(value: Double) = MathToken.Operand(MathResult.from(value))

            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): Collection<Array<Any>> = listOf(
                arrayOf("empty tokens", emptyList<MathToken>(), IllegalStateException::class.java),
                arrayOf("adjacent operands", listOf(operand(1), operand(2)), IllegalStateException::class.java),
                arrayOf("division by zero", listOf(operand(1), MathToken.Operator.Div, operand(0)), ArithmeticException::class.java),
                arrayOf("modulo by zero", listOf(operand(1), MathToken.Operator.Mod, operand(0)), ArithmeticException::class.java),
                arrayOf("NaN operand", listOf(operand(Double.NaN)), ArithmeticException::class.java),
                arrayOf("infinite operand", listOf(operand(Double.POSITIVE_INFINITY)), ArithmeticException::class.java),
                arrayOf("missing right operand", listOf(operand(1), MathToken.Operator.Plus), IllegalStateException::class.java),
                arrayOf("missing left operand of non-unary operator", listOf(MathToken.Operator.Times, operand(1)), IllegalStateException::class.java),
                arrayOf("unary operator without operand", listOf(MathToken.Operator.Minus), IllegalStateException::class.java),
                arrayOf("unclosed left parenthesis", listOf(MathToken.Operator.LeftPar, operand(1)), IllegalStateException::class.java),
                arrayOf("unopened right parenthesis", listOf(operand(1), MathToken.Operator.RightPar), IllegalStateException::class.java),
                arrayOf("unclosed left absolute sign", listOf(MathToken.Operator.LeftAbs, operand(1)), IllegalStateException::class.java),
                arrayOf("unopened right absolute sign", listOf(operand(1), MathToken.Operator.RightAbs), IllegalStateException::class.java),
                arrayOf("empty absolute sign", listOf(MathToken.Operator.LeftAbs, MathToken.Operator.RightAbs), IllegalStateException::class.java),
            )
        }
    }

    // endregion
}
