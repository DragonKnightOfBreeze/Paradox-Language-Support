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
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see GotoRelatedLocalisationsHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class GotoRelatedLocalisationsHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val handler = GotoRelatedLocalisationsHandler()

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

    // region Source and Target Resolution

    @Test
    fun getSourceAndTargetElements_forDefinition_findsRelatedLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText("00_items.txt", "alpha<caret>_item = { hp = 1 }")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val locFile = myFixture.configureByText("00_test_l_english.yml", "l_english:\n alpha_item: \"Alpha Item\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.openFileInEditor(scriptFile.virtualFile)
        val data = callGetSourceAndTargetElements(myFixture.editor, scriptFile)
        assertNotNull(data)
        assertEquals(1, data!!.targets.size)
        val targetLoc = data.targets.single() as ParadoxLocalisationProperty
        assertEquals("alpha_item", targetLoc.name)
        assertEquals(locFile, targetLoc.containingFile)
    }

    @Test
    fun getSourceAndTargetElements_forScriptedVariable_findsRelatedLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        val svFile = myFixture.configureByText("00_vars.txt", "@my<caret>_sv = 5")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText("00_test_l_english.yml", "l_english:\n my_sv: \"My Var\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.openFileInEditor(svFile.virtualFile)
        val data = callGetSourceAndTargetElements(myFixture.editor, svFile)
        assertNotNull(data)
        assertEquals(1, data!!.targets.size)
        assertEquals("my_sv", (data.targets.single() as ParadoxLocalisationProperty).name)
    }

    // endregion

    // region Titles and Metadata

    @Test
    fun titlesAndFeatureKey_dispatchBySourceElement() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            @my_sv = 1
            alpha_item = { hp = 1 }
            """.trimIndent()
        )
        val sv = scriptFile.findElementAt(scriptFile.text.indexOf("@my_sv"))!!.parentOfType<ParadoxScriptScriptedVariable>()!!
        val defProp = scriptFile.findElementAt(scriptFile.text.indexOf("alpha_item"))!!.parentOfType<ParadoxScriptProperty>()!!

        assertEquals("navigation.goto.paradoxRelatedLocalisations", callGetFeatureUsedKey())
        assertTrue(callGetChooserTitle(sv).contains("my_sv"))
        assertTrue(callGetFindUsagesTitle(sv).contains("my_sv"))
        assertTrue(callGetChooserTitle(defProp).contains("alpha_item"))
        assertTrue(callGetFindUsagesTitle(defProp).contains("alpha_item"))
        assertTrue(callGetNotFoundMessage(project, myFixture.editor, scriptFile).isNotBlank())
    }

    // endregion
}
