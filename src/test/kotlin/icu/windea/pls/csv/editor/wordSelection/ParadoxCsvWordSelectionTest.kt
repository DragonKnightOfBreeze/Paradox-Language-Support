package icu.windea.pls.csv.editor.wordSelection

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
 * CSV 选词扩展处理器测试。
 *
 * @see ParadoxCsvQuoteAwareWordSelectionHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvWordSelectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun wordSelection_insideQuotedColumn_expandsWithinQuotesThenFullColumn() {
        myFixture.configureByText(
            "ws_csv.test.csv",
            """
            name;note
            alpha;"hello <caret>world"
            """.trimIndent(),
        )
        val selections = mutableListOf<String>()
        repeat(4) {
            myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
            myFixture.editor.selectionModel.selectedText?.let { selections += it }
        }
        Assert.assertTrue("Expected inner word selection in $selections", selections.contains("world"))
        Assert.assertTrue("Expected unquoted text selection in $selections", selections.contains("hello world"))
        Assert.assertTrue("Expected quoted column selection in $selections", selections.contains("\"hello world\""))
    }
}
