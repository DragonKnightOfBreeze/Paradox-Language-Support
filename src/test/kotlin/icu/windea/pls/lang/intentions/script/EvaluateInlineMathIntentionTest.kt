package icu.windea.pls.lang.intentions.script

import com.intellij.codeInsight.intention.PriorityAction
import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.modcommand.ActionContext
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see EvaluateInlineMathIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class EvaluateInlineMathIntentionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val intention = EvaluateInlineMathIntention()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testIsElementApplicable_evaluableAndNonEvaluable() {
        myFixture.configureByText("eval_math.test.txt", "k = @[<caret>1 + 2]")
        val context = ActionContext.from(myFixture.editor, myFixture.file)
        val asIntention = intention.asIntention()

        Assert.assertTrue(asIntention.isAvailable(project, myFixture.editor, myFixture.file))

        val presentation = intention.getPresentation(context)!!
        Assert.assertEquals(ChronicleIntentionBundle.message("intention.evaluateInlineMath"), presentation.name)
        Assert.assertEquals(PriorityAction.Priority.HIGH, presentation.priority)

        myFixture.configureByText("eval_math_unresolvable.test.txt", "k = @[<caret>]")
        Assert.assertFalse(asIntention.isAvailable(project, myFixture.editor, myFixture.file))
        val badContext = ActionContext.from(myFixture.editor, myFixture.file)
        Assert.assertNull(intention.getPresentation(badContext))
    }

    @Test
    fun testGeneratePreview_returnsHtmlPreviewWithoutDialog() {
        myFixture.configureByText("eval_math_preview.test.txt", "k = @[<caret>2 * 3]")
        val asIntention = intention.asIntention()

        val preview = asIntention.generatePreview(project, myFixture.editor, myFixture.file)
        Assert.assertTrue(preview is IntentionPreviewInfo.Html)
    }
}
