package icu.windea.pls.lang.codeInsight.navigation

import com.intellij.codeInsight.navigation.GotoTargetHandler
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see GotoFilesHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class GotoFilesHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val handler = GotoFilesHandler()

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
        return m.invoke(handler, sourceElement, null, 1, true) as String
    }

    private fun callGetFindUsagesTitle(sourceElement: PsiElement): String {
        val m = handler.javaClass.getDeclaredMethod("getFindUsagesTitle", PsiElement::class.java, String::class.java, Int::class.javaPrimitiveType)
        m.isAccessible = true
        return m.invoke(handler, sourceElement, null, 1) as String
    }

    private fun callGetNotFoundMessage(project: Project, editor: Editor, file: PsiFile): String {
        val m = handler.javaClass.getDeclaredMethod("getNotFoundMessage", Project::class.java, Editor::class.java, PsiFile::class.java)
        m.isAccessible = true
        return m.invoke(handler, project, editor, file) as String
    }

    @Test
    fun getSourceAndTargetElements_findsOtherFilesWithSameRelativePath() {
        val fileA = myFixture.addFileToProject("mod_a/common/test_items/00_shared.txt", "alpha_item = { hp = 1 }")
        fileA.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_shared.txt")
        val fileB = myFixture.addFileToProject("mod_b/common/test_items/00_shared.txt", "alpha_item = { hp = 2 }")
        fileB.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_shared.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.openFileInEditor(fileA.virtualFile)
        val data = callGetSourceAndTargetElements(myFixture.editor, fileA)
        assertNotNull(data)
        assertEquals(1, data!!.targets.size)
        assertEquals(fileB, data.targets.single() as PsiFile)
    }

    @Test
    fun titlesAndFeatureKey_arePopulated() {
        val file = myFixture.configureByText("plain.txt", "a = 1")
        assertEquals("navigation.goto.paradoxFiles", callGetFeatureUsedKey())
        assertTrue(callGetChooserTitle(file).contains("plain.txt"))
        assertTrue(callGetFindUsagesTitle(file).contains("plain.txt"))
        assertTrue(callGetNotFoundMessage(project, myFixture.editor, file).isNotBlank())
    }
}
