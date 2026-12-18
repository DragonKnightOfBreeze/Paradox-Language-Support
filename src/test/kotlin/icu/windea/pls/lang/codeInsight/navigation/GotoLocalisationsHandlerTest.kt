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
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see GotoLocalisationsHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class GotoLocalisationsHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val handler = GotoLocalisationsHandler()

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
    fun getSourceAndTargetElements_findsSameNameLocalisationsInOtherFiles() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_a_l_english.yml")
        val fileA = myFixture.configureByText("00_a_l_english.yml", "l_english:\n shared<caret>_key: \"English\"")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/00_b_l_simp_chinese.yml")
        val fileB = myFixture.configureByText("00_b_l_simp_chinese.yml", "l_simp_chinese:\n shared_key: \"Chinese\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.openFileInEditor(fileA.virtualFile)
        val data = callGetSourceAndTargetElements(myFixture.editor, fileA)
        assertNotNull(data)
        assertEquals(1, data!!.targets.size)
        val target = data.targets.single() as ParadoxLocalisationProperty
        assertEquals(fileB, target.containingFile)
    }

    @Test
    fun titlesAndFeatureKey_arePopulated() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_a_l_english.yml")
        val file = myFixture.configureByText("00_a_l_english.yml", "l_english:\n shared_key: \"English\"")
        val prop = file.findElementAt(file.text.indexOf("shared_key"))!!.parentOfType<ParadoxLocalisationProperty>()!!

        assertEquals("navigation.goto.paradoxLocalisations", callGetFeatureUsedKey())
        assertTrue(callGetChooserTitle(prop).contains("shared_key"))
        assertTrue(callGetFindUsagesTitle(prop).contains("shared_key"))
        assertTrue(callGetNotFoundMessage(project, myFixture.editor, file).isNotBlank())
    }
}
