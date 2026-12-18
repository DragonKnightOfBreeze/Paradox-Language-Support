package icu.windea.pls.script.editor.wordSelection

import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 脚本选词扩展处理器测试。
 *
 * @see ParadoxScriptBlockWordSelectionHandler
 * @see ParadoxScriptConditionalBlockWordSelectionHandler
 * @see ParadoxScriptInlineMathWordSelectionHandler
 * @see ParadoxScriptPropertyWordSelectionHandler
 * @see ParadoxScriptScriptedVariableWordSelectionHandler
 * @see ParadoxScriptQuoteAwareWordSelectionHandler
 * @see ParadoxScriptWordSelectionFilter
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptWordSelectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun wordSelection_insideQuotedValue_expandsWithinQuotesThenFullString() {
        myFixture.configureByText("ws_quote.test.txt", """key = "hello <caret>world"""")
        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
        Assert.assertEquals("world", myFixture.editor.selectionModel.selectedText)
        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
        Assert.assertEquals("hello world", myFixture.editor.selectionModel.selectedText)
        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
        Assert.assertEquals("\"hello world\"", myFixture.editor.selectionModel.selectedText)
    }

    @Test
    fun wordSelection_insideInlineMath_expandsToInlineMath() {
        myFixture.configureByText("ws_math.test.txt", "val = @[ 1 + <caret>2 ]")
        val selections = collectSelections(5)
        Assert.assertTrue("Expected inline math selection in $selections", selections.any { it == "@[ 1 + 2 ]" })
    }

    @Test
    fun wordSelection_insideConditionalBlock_expandsToConditionalBlock() {
        myFixture.configureByText(
            "ws_cond.test.txt",
            """
            block = {
                [[PARAM]
                    <caret>nested = yes
                ]
            }
            """.trimIndent(),
        )
        val selections = collectSelections(6)
        Assert.assertTrue("Expected conditional block selection in $selections", selections.any { it.startsWith("[[PARAM]") && it.endsWith("]") })
        Assert.assertTrue("Expected block selection in $selections", selections.any { it.startsWith("{") && it.endsWith("}") })
    }

    @Test
    fun wordSelection_onScriptedVariable_expandsToScriptedVariable() {
        myFixture.configureByText("ws_var.test.txt", "@my_<caret>var = 10")
        val selections = collectSelections(4)
        Assert.assertTrue("Expected scripted variable selection in $selections", selections.any { it == "@my_var = 10" })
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
