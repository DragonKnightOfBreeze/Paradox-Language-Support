package icu.windea.pls.lang.codeInsight.navigation

import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.Presentation
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiFile
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see GotoSuperDefinitionActionHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class GotoSuperDefinitionActionHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val handler = GotoSuperDefinitionActionHandler()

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

    private fun callFindSuperDefinition(editor: Editor, file: PsiFile): ParadoxDefinitionElement? {
        val method = GotoSuperDefinitionActionHandler::class.java.getDeclaredMethod("findSuperDefinition", Editor::class.java, PsiFile::class.java)
        method.isAccessible = true
        return method.invoke(handler, editor, file) as ParadoxDefinitionElement?
    }

    @Test
    fun findSuperDefinition_forSwappedSubtype_returnsEnclosingBaseDefinition() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText(
            "00_items.txt",
            """
            base_item = {
                sub<caret>_item = {
                    hp = 5
                }
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val superDef = callFindSuperDefinition(myFixture.editor, file)
        assertNotNull(superDef)
        assertEquals("base_item", superDef!!.name)
    }

    @Test
    fun findSuperDefinition_forBaseDefinitionWithoutParent_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText("00_items.txt", "base<caret>_item = { hp = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        assertNull(callFindSuperDefinition(myFixture.editor, file))
    }

    @Test
    fun updateAndStartInWriteAction_reflectsActionPlaceAndNonWriteAction() {
        val file = myFixture.configureByText("plain.txt", "a = 1")
        val presentationNormal = Presentation()
        handler.update(myFixture.editor, file, presentationNormal, ActionPlaces.KEYBOARD_SHORTCUT)
        // `Presentation.text` 会解析并剥离助记符标记
        assertEquals(ChronicleBundle.message("action.GotoSuperDefinition.text").replace("_", ""), presentationNormal.text)
        assertEquals(ChronicleBundle.message("action.GotoSuperDefinition.description"), presentationNormal.description)

        val presentationMenu = Presentation()
        handler.update(myFixture.editor, file, presentationMenu, ActionPlaces.MAIN_MENU)
        assertEquals(ChronicleBundle.message("action.GotoSuperDefinition.MainMenu.text").replace("_", ""), presentationMenu.text)

        assertFalse(handler.startInWriteAction())
    }
}
