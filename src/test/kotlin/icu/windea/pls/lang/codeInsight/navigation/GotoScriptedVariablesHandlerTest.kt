package icu.windea.pls.lang.codeInsight.navigation

import com.intellij.codeInsight.navigation.GotoTargetHandler
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see GotoScriptedVariablesHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class GotoScriptedVariablesHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val handler = GotoScriptedVariablesHandler()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun callGetSourceAndTargetElements(editor: Editor, file: PsiFile): GotoTargetHandler.GotoData? {
        val m = handler.javaClass.getDeclaredMethod("getSourceAndTargetElements", Editor::class.java, PsiFile::class.java)
        m.isAccessible = true
        return m.invoke(handler, editor, file) as GotoTargetHandler.GotoData?
    }

    private fun callGetFeatureUsedKey(): String {
        val m = handler.javaClass.getDeclaredMethod("getFeatureUsedKey")
        m.isAccessible = true
        return m.invoke(handler) as String
    }

    private fun callGetChooserTitle(sourceElement: PsiElement): String {
        val m = handler.javaClass.getDeclaredMethod("getChooserTitle", PsiElement::class.java, String::class.java, Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
        m.isAccessible = true
        return m.invoke(handler, sourceElement, null, 2, true) as String
    }

    private fun callGetFindUsagesTitle(sourceElement: PsiElement): String {
        val m = handler.javaClass.getDeclaredMethod("getFindUsagesTitle", PsiElement::class.java, String::class.java, Int::class.javaPrimitiveType)
        m.isAccessible = true
        return m.invoke(handler, sourceElement, null, 2) as String
    }

    private fun callGetNotFoundMessage(project: Project, editor: Editor, file: PsiFile): String {
        val m = handler.javaClass.getDeclaredMethod("getNotFoundMessage", Project::class.java, Editor::class.java, PsiFile::class.java)
        m.isAccessible = true
        return m.invoke(handler, project, editor, file) as String
    }

    @Test
    fun getSourceAndTargetElements_findsLocalAndGlobalScriptedVariables() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_global.txt")
        val globalFile = myFixture.configureByText("00_global.txt", "@dup_sv = 10")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val localFile = myFixture.configureByText("00_items.txt", "@dup<caret>_sv = 5\nalpha_item = { hp = @dup_sv }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.openFileInEditor(localFile.virtualFile)
        val data = callGetSourceAndTargetElements(myFixture.editor, localFile)
        assertNotNull(data)
        assertEquals(1, data!!.targets.size)
        val target = data.targets.single() as ParadoxScriptScriptedVariable
        assertEquals(globalFile, target.containingFile)
    }

    @Test
    fun titlesAndFeatureKey_arePopulated() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_global.txt")
        val file = myFixture.configureByText("00_global.txt", "@dup_sv = 10")
        val sv = file.findElementAt(file.text.indexOf("@dup_sv"))!!.parentOfType<ParadoxScriptScriptedVariable>()!!

        assertEquals("navigation.goto.paradoxScriptedVariables", callGetFeatureUsedKey())
        assertTrue(callGetChooserTitle(sv).contains("dup_sv"))
        assertTrue(callGetFindUsagesTitle(sv).contains("dup_sv"))
        assertTrue(callGetNotFoundMessage(project, myFixture.editor, file).isNotBlank())
    }
}
