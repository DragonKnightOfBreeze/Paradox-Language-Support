package icu.windea.pls.lang.fixes

import com.intellij.codeInsight.intention.PriorityAction
import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ReplaceWithExpressionFix
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ReplaceWithExpressionFixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun metadata_matchesExpectedNameFamilyAndPriority() {
        val fix = ReplaceWithExpressionFix("new_value")
        assertEquals(ChronicleInspectionBundle.message("fix.replaceWithExpression.name", "new_value"), fix.name)
        assertEquals(ChronicleInspectionBundle.message("fix.replaceWithExpression.familyName"), fix.familyName)
        assertEquals(PriorityAction.Priority.TOP, fix.priority)
    }

    @Test
    fun replaceScriptString_updatesValue() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "key = <caret>old_value")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val fix = ReplaceWithExpressionFix("new_value")

        val descriptor = InspectionManager.getInstance(project).createProblemDescriptor(
            element,
            "Test problem",
            fix,
            ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
            true
        )
        fix.applyFix(project, descriptor)
        myFixture.checkResult("key = new_value")
    }

    @Test
    fun replaceScriptPropertyKey_updatesKey() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "<caret>old_key = 1")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val fix = ReplaceWithExpressionFix("new_key")

        val descriptor = InspectionManager.getInstance(project).createProblemDescriptor(
            element,
            "Test problem",
            fix,
            ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
            true
        )
        fix.applyFix(project, descriptor)
        myFixture.checkResult("new_key = 1")
    }

    @Test
    fun replaceCsvColumn_updatesColumnValue() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.csv")
        myFixture.configureByText("test.csv", "col1;col2\n<caret>old_col;v2")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxCsvColumn>(withSelf = true)!!
        val fix = ReplaceWithExpressionFix("new_col")

        val descriptor = InspectionManager.getInstance(project).createProblemDescriptor(
            element,
            "Test problem",
            fix,
            ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
            true
        )
        fix.applyFix(project, descriptor)
        myFixture.checkResult("col1;col2\nnew_col;v2")
    }
}
