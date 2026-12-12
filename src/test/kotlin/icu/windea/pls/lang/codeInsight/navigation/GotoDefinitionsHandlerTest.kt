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
 * @see GotoDefinitionsHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class GotoDefinitionsHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val handler = GotoDefinitionsHandler()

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

    // region Helpers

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

    // endregion

    // region Tests

    @Test
    fun getSourceAndTargetElements_multipleDefinitionsWithSameName_excludesSource() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_a.txt")
        val fileA = myFixture.configureByText("00_a.txt", "dup<caret>_item = { hp = 1 }")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_b.txt")
        val fileB = myFixture.configureByText("01_b.txt", "dup_item = { hp = 2 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.openFileInEditor(fileA.virtualFile)
        val data = callGetSourceAndTargetElements(myFixture.editor, fileA)
        assertNotNull(data)
        assertTrue(data!!.source is ParadoxScriptProperty)
        assertEquals(1, data.targets.size)
        assertEquals(fileB, data.targets.single().containingFile)
    }

    @Test
    fun getSourceAndTargetElements_onlySelfOrNonDefinition_returnsNoTargets() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_single.txt")
        val file = myFixture.configureByText(
            "00_single.txt",
            """
            solo<caret>_item = {
                hp = 1
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        // 仅有自身时，移除自身后目标为空
        val selfOnly = callGetSourceAndTargetElements(myFixture.editor, file)
        assertNotNull(selfOnly)
        assertEquals(0, selfOnly!!.targets.size)

        // 光标不在定义类型键或名称上时不可用
        myFixture.editor.caretModel.moveToOffset(file.text.indexOf("hp"))
        assertNull(callGetSourceAndTargetElements(myFixture.editor, file))
    }

    @Test
    fun titlesAndFeatureKey_areNonEmpty() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_a.txt")
        val file = myFixture.configureByText("00_a.txt", "alpha_item = { hp = 1 }")
        val prop = file.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>()!!

        assertEquals("navigation.goto.paradoxDefinitions", callGetFeatureUsedKey())
        assertTrue(callGetChooserTitle(prop).contains("alpha_item"))
        assertTrue(callGetFindUsagesTitle(prop).contains("alpha_item"))
        assertTrue(callGetNotFoundMessage(project, myFixture.editor, file).isNotBlank())
    }

    // endregion
}
