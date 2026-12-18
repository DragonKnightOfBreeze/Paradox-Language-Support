package icu.windea.pls.lang.fixes

import com.intellij.codeInsight.intention.PriorityAction
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.match.similarity.SimilarityMatchResult
import icu.windea.pls.core.match.similarity.SimilarityMatchStrategy
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ReplaceWithSimilarExpressionFix
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ReplaceWithSimilarExpressionFixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun metadata_matchesExpectedNamePriorityAndModes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "key = <caret>old_val")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val match = SimilarityMatchResult("new_val", 0.9, SimilarityMatchStrategy.TYPO)
        val fix = ReplaceWithSimilarExpressionFix(element, match)

        assertEquals(ChronicleInspectionBundle.message("fix.replaceWithSimilarExpression.name", "new_val"), fix.text)
        assertEquals(ChronicleInspectionBundle.message("fix.replaceWithSimilarExpression.familyName"), fix.familyName)
        assertEquals(PriorityAction.Priority.HIGH, fix.priority)
        assertTrue(fix.availableInBatchMode())
        assertFalse(fix.startInWriteAction())
    }

    @Test
    fun invoke_replacesExpressionAsynchronously() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "key = <caret>alpha_mod")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val match = SimilarityMatchResult("alpha_mode", 0.9, SimilarityMatchStrategy.TYPO)
        val fix = ReplaceWithSimilarExpressionFix(element, match)

        fix.invoke(project, myFixture.file, myFixture.editor, element, element)
        PlatformTestUtil.waitWithEventsDispatching(
            "Timed out waiting for ReplaceWithSimilarExpressionFix",
            { myFixture.file.text == "key = alpha_mode" },
            5
        )
        myFixture.checkResult("key = alpha_mode")
    }
}
