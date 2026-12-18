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
 * @see GotoRelatedConfigsHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class GotoRelatedConfigsHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val handler = GotoRelatedConfigsHandler()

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
    fun getSourceAndTargetElements_onMatchedScriptProperty_returnsConfigElements() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText(
            "00_items.txt",
            """
            alpha_item = {
                h<caret>p = 10
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val data = callGetSourceAndTargetElements(myFixture.editor, file)
        assertNotNull(data)
        assertTrue(data!!.targets.isNotEmpty())
    }

    @Test
    fun getSourceAndTargetElements_onCommentOrWhitespace_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText(
            "00_items.txt",
            """
            # <caret>comment
            alpha_item = { hp = 10 }
            """.trimIndent()
        )
        assertNull(callGetSourceAndTargetElements(myFixture.editor, file))
    }

    @Test
    fun titlesAndFeatureKey_areNonEmpty() {
        val file = myFixture.configureByText("plain.txt", "a = 1")
        assertEquals("navigation.goto.paradoxRelatedConfigs", callGetFeatureUsedKey())
        assertTrue(callGetChooserTitle(file).isNotBlank())
        assertTrue(callGetFindUsagesTitle(file).isNotBlank())
        assertTrue(callGetNotFoundMessage(project, myFixture.editor, file).isNotBlank())
    }
}
