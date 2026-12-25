package icu.windea.pls.lang.intentions.script

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import icu.windea.pls.script.text.ParadoxScriptTextBuilder.parameter as p

/**
 * @see ReplaceInlineMathWithEvaluationResultIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ReplaceInlineMathWithEvaluationResultIntentionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun constant_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceInlineMathWithEvaluationResult")
        myFixture.configureByText("inline_maths.test.txt", "key = <caret>@[ 1 + 1 ]")
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("key = 2")
    }

    @Test
    fun parameterWithDefaultValue_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceInlineMathWithEvaluationResult")
        myFixture.configureByText("inline_maths.test.txt", "key = <caret>@[ 1 + ${p("NUM", "1")} ]")
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("key = 2")
    }

    @Test
    fun dynamic_notAvailable_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceInlineMathWithEvaluationResult")
        myFixture.configureByText("inline_maths.test.txt", "key = <caret>@[ 1 + ${p("NUM")} ]")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }

    // region Arithmetic Boundaries

    @Test
    fun negativeAndDecimal_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceInlineMathWithEvaluationResult")

        myFixture.configureByText("inline_maths_neg.test.txt", "key = <caret>@[ 2 - 5 ]")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("key = -3")

        myFixture.configureByText("inline_maths_dec.test.txt", "key = <caret>@[ 1.5 + 2.25 ]")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("key = 3.75")
    }

    @Test
    fun divisionByZeroAndEmpty_notAvailable_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceInlineMathWithEvaluationResult")

        myFixture.configureByText("inline_maths_div0.test.txt", "key = <caret>@[ 1 / 0 ]")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }

        myFixture.configureByText("inline_maths_empty.test.txt", "key = <caret>@[]")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }

    // endregion
}
