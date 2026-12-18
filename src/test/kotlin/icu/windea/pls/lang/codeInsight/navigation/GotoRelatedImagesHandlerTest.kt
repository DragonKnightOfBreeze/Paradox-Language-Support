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
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see GotoRelatedImagesHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class GotoRelatedImagesHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val handler = GotoRelatedImagesHandler()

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
    fun getSourceAndTargetElements_forDefinition_findsRelatedImageFile() {
        val imageFile = myFixture.addFileToProject("gfx/test/alpha_item.dds", "")
        imageFile.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "gfx/test/alpha_item.dds")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText("00_items.txt", "alpha<caret>_item = { hp = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val data = callGetSourceAndTargetElements(myFixture.editor, scriptFile)
        assertNotNull(data)
        assertEquals(1, data!!.targets.size)
        val targetFile = data.targets.single() as PsiFile
        assertEquals("alpha_item.dds", targetFile.name)
    }

    @Test
    fun getSourceAndTargetElements_withoutImages_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText("00_items.txt", "missing<caret>_item = { hp = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        assertNull(callGetSourceAndTargetElements(myFixture.editor, scriptFile))
    }

    @Test
    fun titlesAndFeatureKey_forDefinition() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText("00_items.txt", "alpha_item = { hp = 1 }")
        val defProp = scriptFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>()!!

        assertEquals("navigation.goto.paradoxRelatedImages", callGetFeatureUsedKey())
        assertTrue(callGetChooserTitle(defProp).contains("alpha_item"))
        assertTrue(callGetFindUsagesTitle(defProp).contains("alpha_item"))
        assertTrue(callGetNotFoundMessage(project, myFixture.editor, scriptFile).isNotBlank())
    }
}
