package icu.windea.pls.lang.actions.csv

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestActionEvent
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
 * @see ManipulateRowActionBase
 * @see InsertRowAboveAction
 * @see InsertRowBelowAction
 * @see MoveRowUpAction
 * @see MoveRowDownAction
 * @see SelectRowAction
 * @see RemoveRowAction
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ManipulateRowActionsTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun createEvent(action: AnAction): AnActionEvent {
        val dataContext = SimpleDataContext.builder()
            .add(CommonDataKeys.PROJECT, project)
            .add(CommonDataKeys.PSI_FILE, myFixture.file)
            .add(CommonDataKeys.EDITOR, myFixture.editor)
            .build()
        return TestActionEvent.createTestEvent(action, dataContext)
    }

    private fun performAndWait(action: AnAction, condition: () -> Boolean) {
        val event = createEvent(action)
        ActionUtil.updateAction(action, event)
        Assert.assertTrue("Action should be enabled: ${action.javaClass.simpleName}", event.presentation.isEnabled)
        ActionUtil.performAction(action, event)
        val deadline = System.currentTimeMillis() + 5000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            Thread.sleep(20)
        }
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
    }

    // region Update & Enablement

    @Test
    fun testUpdate_nonCsvFileIsHiddenAndHeaderRowNotRow() {
        myFixture.configureByText("not_csv_row.test.txt", "a = 1")
        val action = SelectRowAction()
        val nonCsvEvent = createEvent(action)
        ActionUtil.updateAction(action, nonCsvEvent)
        Assert.assertFalse(nonCsvEvent.presentation.isVisible)
        Assert.assertFalse(nonCsvEvent.presentation.isEnabled)

        myFixture.configureByText(
            "move_row_edge.test.csv",
            """
            h1;h2
            <caret>a1;b1
            a2;b2
            """.trimIndent()
        )
        val moveUpOnFirst = MoveRowUpAction()
        val upEvent = createEvent(moveUpOnFirst)
        ActionUtil.updateAction(moveUpOnFirst, upEvent)
        Assert.assertTrue(upEvent.presentation.isVisible)
        Assert.assertFalse(upEvent.presentation.isEnabled)

        val moveDownOnFirst = MoveRowDownAction()
        val downEvent = createEvent(moveDownOnFirst)
        ActionUtil.updateAction(moveDownOnFirst, downEvent)
        Assert.assertTrue(downEvent.presentation.isVisible)
        Assert.assertTrue(downEvent.presentation.isEnabled)
    }

    @Test
    fun testUpdate_singleVsBatchPresentationText() {
        myFixture.configureByText(
            "batch_row_text.test.csv",
            """
            h1;h2
            <caret>a1;b1
            a2;b2
            """.trimIndent()
        )
        val selectAction = SelectRowAction()
        val singleEvent = createEvent(selectAction)
        ActionUtil.updateAction(selectAction, singleEvent)
        val singleText = singleEvent.presentation.text

        myFixture.configureByText(
            "batch_row_text_2.test.csv",
            """
            h1;h2
            <selection>a1;b1
            a2;b2</selection>
            """.trimIndent()
        )
        val batchEvent = createEvent(selectAction)
        ActionUtil.updateAction(selectAction, batchEvent)
        val batchText = batchEvent.presentation.text
        Assert.assertNotEquals(singleText, batchText)
    }

    // endregion

    // region Row Actions Execution

    @Test
    fun testInsertRowAboveAndBelow() {
        myFixture.configureByText(
            "insert_row.test.csv",
            """
            h1;h2;h3
            <caret>a1;b1;c1
            """.trimIndent()
        )
        performAndWait(InsertRowAboveAction()) { myFixture.file.text.contains(";;;\na1") }
        myFixture.checkResult(
            """
            h1;h2;h3
            ;;;
            a1;b1;c1
            """.trimIndent()
        )

        myFixture.configureByText(
            "insert_row_below.test.csv",
            """
            h1;h2;h3
            <caret>a1;b1;c1
            """.trimIndent()
        )
        performAndWait(InsertRowBelowAction()) { myFixture.file.text.contains("a1;b1;c1\n;;;") }
        myFixture.checkResult(
            """
            h1;h2;h3
            a1;b1;c1
            ;;;
            """.trimIndent()
        )
    }

    @Test
    fun testMoveRowUpAndDown() {
        myFixture.configureByText(
            "move_row_up.test.csv",
            """
            h1;h2
            a1;b1
            <caret>a2;b2
            """.trimIndent()
        )
        performAndWait(MoveRowUpAction()) { myFixture.file.text.contains("a2;b2\na1;b1") }
        myFixture.checkResult(
            """
            h1;h2
            a2;b2
            a1;b1
            """.trimIndent()
        )

        myFixture.configureByText(
            "move_row_down.test.csv",
            """
            h1;h2
            <caret>a1;b1
            a2;b2
            """.trimIndent()
        )
        performAndWait(MoveRowDownAction()) { myFixture.file.text.contains("a2;b2\na1;b1") }
        myFixture.checkResult(
            """
            h1;h2
            a2;b2
            a1;b1
            """.trimIndent()
        )
    }

    @Test
    fun testSelectRowAndRemoveRow() {
        myFixture.configureByText(
            "select_remove_row.test.csv",
            """
            h1;h2
            <caret>a1;b1
            a2;b2
            """.trimIndent()
        )
        performAndWait(SelectRowAction()) { myFixture.editor.selectionModel.selectedText == "a1;b1" }
        Assert.assertEquals("a1;b1", myFixture.editor.selectionModel.selectedText)

        performAndWait(RemoveRowAction()) { !myFixture.file.text.contains("a1;b1") }
        Assert.assertFalse(myFixture.file.text.contains("a1;b1"))
        Assert.assertTrue(myFixture.file.text.contains("a2;b2"))
    }

    // endregion
}
