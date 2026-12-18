package icu.windea.pls.lang.editor

import com.intellij.openapi.actionSystem.IdeActions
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
 * @see ParadoxLocalisationSemanticWordSelectionHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationSemanticWordSelectionHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/editor")
        markConfigDirectory("features/editor/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun selectWord_inCommandExpression_expandsAlongCommandNodes() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             KEY:0 "Hello [Root.event_target:my_<caret>target.GetName]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selections = collectSelections()
        assertTrue("Expected my_target in $selections", selections.any { it == "my_target" })
        assertTrue("Expected event_target:my_target in $selections", selections.any { it == "event_target:my_target" })
        assertTrue("Expected Root.event_target:my_target in $selections", selections.any { it == "Root.event_target:my_target" })
        assertTrue("Expected full command in $selections", selections.any { it == "Root.event_target:my_target.GetName" })
    }

    @Test
    fun selectWord_inPlainLocalisationText_fallsBackToStandardSelection() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             KEY:0 "Hello <caret>world"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
        assertEquals("world", myFixture.editor.selectionModel.selectedText)
    }

    private fun collectSelections(): List<String> {
        val result = mutableListOf<String>()
        repeat(5) {
            myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
            myFixture.editor.selectionModel.selectedText?.let { result += it }
        }
        return result
    }
}
