package icu.windea.pls.cwt.editor.wordSelection

import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * CWT 选词扩展处理器测试。
 *
 * @see CwtBlockWordSelectionHandler
 * @see CwtPropertyWordSelectionHandler
 * @see CwtOptionWordSelectionHandler
 * @see CwtQuoteAwareWordSelectionHandler
 * @see CwtWordSelectionFilter
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtWordSelectionTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    @Test
    fun wordSelection_insideQuotedValue_expandsWithinQuotesThenFullString() {
        myFixture.configureByText("ws_quote.test.cwt", """key = "hello <caret>world"""")
        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
        Assert.assertEquals("world", myFixture.editor.selectionModel.selectedText)
        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
        Assert.assertEquals("hello world", myFixture.editor.selectionModel.selectedText)
        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
        Assert.assertEquals("\"hello world\"", myFixture.editor.selectionModel.selectedText)
    }

    @Test
    fun wordSelection_insideBlock_expandsToBlockAndProperty() {
        myFixture.configureByText(
            "ws_block.test.cwt",
            """
            root = {
                <caret>alpha = 1
            }
            """.trimIndent(),
        )
        val selections = mutableListOf<String>()
        repeat(5) {
            myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
            myFixture.editor.selectionModel.selectedText?.let { selections += it }
        }
        Assert.assertTrue("Expected property selection in $selections", selections.any { it == "alpha = 1" })
        Assert.assertTrue("Expected block selection in $selections", selections.any { it.startsWith("{") && it.endsWith("}") })
        Assert.assertTrue("Expected root property selection in $selections", selections.any { it.startsWith("root = {") })
    }
}
