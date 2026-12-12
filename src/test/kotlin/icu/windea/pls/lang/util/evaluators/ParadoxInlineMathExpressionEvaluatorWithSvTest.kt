package icu.windea.pls.lang.util.evaluators

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.math.MathResult
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptInlineMath
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxInlineMathExpressionEvaluator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxInlineMathExpressionEvaluatorWithSvTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Scripted Variable Resolution

    @Test
    fun simpleWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_simple_with_sv.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_simple_with_sv.test.txt")
        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        assertResult(MathResult.from(2)) { evaluator.evaluate(map.getValue("k1")) }
        assertResult(MathResult.from(2)) { evaluator.evaluate(map.getValue("k2")) }
        assertResult(MathResult.from(2)) { evaluator.evaluate(map.getValue("k2"), mapOf("v" to "NaN")) }
        assertResult(MathResult.from(2)) { evaluator.evaluate(map.getValue("k2"), mapOf("v" to "1")) }
        assertResult(ArithmeticException::class.java) { evaluator.evaluate(map.getValue("k2"), mapOf("var" to "NaN")) }
        assertResult(MathResult.from(2)) { evaluator.evaluate(map.getValue("k2"), mapOf("var" to "1")) }
        assertResult(MathResult.from(3)) { evaluator.evaluate(map.getValue("k2"), mapOf("var" to "2")) }
    }

    @Test
    fun overrideWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_override.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_override.test.txt")

        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        assertResult(MathResult.from(2)) { evaluator.evaluate(map.getValue("k1")) }
        assertResult(MathResult.from(3)) { evaluator.evaluate(map.getValue("k2")) }
    }

    @Test
    fun multiOverrideWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_multi_override.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_multi_override.test.txt")

        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        assertResult(MathResult.from(2.5)) { evaluator.evaluate(map.getValue("k1")) }
        assertResult(MathResult.from(3)) { evaluator.evaluate(map.getValue("k2")) }
        assertResult(MathResult.from(5)) { evaluator.evaluate(map.getValue("k3")) }
    }

    @Test
    fun crossFileNotVisibleWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_cross_file_main.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_cross_file_main.test.txt")

        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_cross_file_other.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_cross_file_other.test.txt")

        assertResult(IllegalArgumentException::class.java) { evaluator.evaluate(map.getValue("k1")) }
    }

    @Test
    fun beforeOnlyWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_before_only.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_before_only.test.txt")

        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        assertResult(IllegalArgumentException::class.java) { evaluator.evaluate(map.getValue("k1")) }
    }

    // endregion

    // region Nested Inline Math with Scripted Variables

    @Test
    fun inlineMathValueWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_inline_math_basic.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_inline_math_basic.test.txt")

        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        assertResult(MathResult.from(8)) { evaluator.evaluate(map.getValue("k1")) }
    }

    @Test
    fun inlineMathValueWithParamWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_inline_math_with_param.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_inline_math_with_param.test.txt")

        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        assertResult(IllegalArgumentException::class.java) { evaluator.evaluate(map.getValue("k1")) }
        assertResult(MathResult.from(8)) { evaluator.evaluate(map.getValue("k1"), mapOf("\$NUM$" to "2")) }
    }

    @Test
    fun inlineMathValueMultiLevelWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_inline_math_multi_level.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_inline_math_multi_level.test.txt")

        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        assertResult(MathResult.from(4)) { evaluator.evaluate(map.getValue("k1")) }
    }

    @Test
    fun inlineMathValueRecursionWithSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/evaluator_sv_inline_math_recursion.test.txt")
        myFixture.configureByFile("features/evaluators/inline_math_sv_inline_math_recursion.test.txt")

        val file = myFixture.file as ParadoxScriptFile
        val map = toInlineMathMap(file)
        val evaluator = ParadoxInlineMathExpressionEvaluator()

        assertResult(IllegalArgumentException::class.java) { evaluator.evaluate(map.getValue("k1")) }
    }

    // endregion

    // region Helpers

    private fun toInlineMathMap(file: ParadoxScriptFile): Map<String, ParadoxScriptInlineMath> {
        return file.properties().toList()
            .associateBy({ it.name }, { it.propertyValue })
            .mapValues { (_, v) -> v as ParadoxScriptInlineMath }
    }

    private fun assertResult(expect: MathResult, expression: () -> MathResult) {
        Assert.assertEquals(expect, expression())
    }

    private fun assertResult(expect: Class<out Throwable>, expression: () -> MathResult) {
        Assert.assertThrows(expect) { expression() }
    }

    // endregion
}
