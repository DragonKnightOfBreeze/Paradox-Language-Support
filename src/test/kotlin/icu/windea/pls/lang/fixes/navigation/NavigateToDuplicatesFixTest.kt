package icu.windea.pls.lang.fixes.navigation

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see NavigateToDuplicatesFix
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class NavigateToDuplicatesFixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun textAndPopupMetadata_formattedWithLineNumber() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        val file = myFixture.configureByText("test.txt", "@dup = 1\n@dup = 2\n")
        val vars = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptScriptedVariable::class.java).toList()
        assertEquals(2, vars.size)

        val fix = NavigateToDuplicatesFix("dup", vars[0], vars)
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.duplicateScriptedVariables.name"), fix.text)
        assertEquals(ChronicleInspectionBundle.message("fix.navigateTo.duplicateScriptedVariables.popup.title", "dup"), fix.getPopupTitle(myFixture.editor))
        assertEquals(ChronicleInspectionBundle.message("fix.navigate.popup.text.atLine", "dup", 1), fix.getPopupText(myFixture.editor, vars[1]))
        assertFalse(fix.availableInBatchMode())
        assertTrue(fix.isAvailable(project, file, vars[0], vars[0]))
    }

    @Test
    fun invoke_excludesTargetAndNavigatesToSingleRemainingDuplicate() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        val file = myFixture.configureByText("test.txt", "@dup = 1\n@dup = 2\n")
        val vars = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptScriptedVariable::class.java).toList()
        assertEquals(2, vars.size)

        val fix = NavigateToDuplicatesFix("dup", vars[0], vars)
        myFixture.editor.caretModel.moveToOffset(0)
        fix.invoke(project, file, myFixture.editor, vars[0], vars[0])

        val caretElement = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)
        assertSame(vars[1], caretElement)
    }

    @Test
    fun invoke_noRemainingTarget_doesNotMoveCaret() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        val file = myFixture.configureByText("test.txt", "@dup = 1\n")
        val target = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptScriptedVariable::class.java).single()

        val fix = NavigateToDuplicatesFix("dup", target, listOf(target))
        myFixture.editor.caretModel.moveToOffset(0)
        fix.invoke(project, file, myFixture.editor, target, target)

        assertEquals(0, myFixture.editor.caretModel.offset)
    }
}
