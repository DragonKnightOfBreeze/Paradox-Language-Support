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
 * @see ParadoxScriptSemanticWordSelectionHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptSemanticWordSelectionHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun selectWord_inScopeFieldExpression_expandsAlongSemanticNodes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_eff = {
                scope_prop = root.event_target:my_<caret>target
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selections = collectSelections(5)
        assertTrue("Expected my_target in $selections", selections.any { it == "my_target" })
        assertTrue("Expected event_target:my_target in $selections", selections.any { it == "event_target:my_target" })
        assertTrue("Expected full scope expression in $selections", selections.any { it == "root.event_target:my_target" })
    }

    @Test
    fun selectWord_inLinkedArgumentScopeExpression_expandsWithinAndAcrossArguments() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_eff = {
                scope_prop = "root.test_scope(root, some_<caret>obj)"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selections = collectSelections(6)
        assertTrue("Expected some_obj in $selections", selections.any { it == "some_obj" })
        assertTrue("Expected argument call node in $selections", selections.any { it == "test_scope(root, some_obj)" })
        assertTrue("Expected full linked expression in $selections", selections.any { it == "root.test_scope(root, some_obj)" })
    }

    @Test
    fun selectWord_inPlainScalar_fallsBackToStandardSelection() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_eff = {
                plain_prop = hello_<caret>world
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
        assertEquals("hello_world", myFixture.editor.selectionModel.selectedText)
    }

    private fun collectSelections(steps: Int): List<String> {
        val result = mutableListOf<String>()
        repeat(steps) {
            myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
            myFixture.editor.selectionModel.selectedText?.let { result += it }
        }
        return result
    }
}
