package icu.windea.pls.localisation.editor.wordSelection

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
 * 本地化选词扩展处理器测试。
 *
 * @see ParadoxLocalisationPropertyWordSelectionHandler
 * @see ParadoxLocalisationQuoteAwareWordSelectionHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationWordSelectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun wordSelection_insidePropertyValue_expandsAcrossValueAndProperty() {
        myFixture.configureByText(
            "ws_loc_l_english.test.yml",
            """
            l_english:
             my_key:0 "hello <caret>world"
            """.trimIndent(),
        )
        val selections = mutableListOf<String>()
        repeat(5) {
            myFixture.performEditorAction(IdeActions.ACTION_EDITOR_SELECT_WORD_AT_CARET)
            myFixture.editor.selectionModel.selectedText?.let { selections += it }
        }
        Assert.assertTrue("Expected inner word selection in $selections", selections.contains("world"))
        Assert.assertTrue("Expected unquoted text selection in $selections", selections.contains("hello world"))
        Assert.assertTrue("Expected quoted value selection in $selections", selections.contains("\"hello world\""))
        Assert.assertTrue("Expected full property selection in $selections", selections.any { it == "my_key:0 \"hello world\"" })
    }
}
