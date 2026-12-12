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
 * @see ManipulateColumnActionBase
 * @see SelectColumnCellAction
 * @see InsertColumnLeftAction
 * @see InsertColumnRightAction
 * @see MoveColumnLeftAction
 * @see MoveColumnRightAction
 * @see SelectColumnAction
 * @see RemoveColumnAction
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ManipulateColumnActionsTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testUpdate_nonCsvFileIsHiddenAndDisabled() {
        myFixture.configureByText("not_csv.test.txt", "a = 1")
        val action = SelectColumnCellAction()
        val event = createEvent(action)
        ActionUtil.updateAction(action, event)
        Assert.assertFalse(event.presentation.isVisible)
        Assert.assertFalse(event.presentation.isEnabled)
    }

    @Test
    fun testUpdate_moveColumnEdgeEnablement() {
        myFixture.configureByText(
            "move_edge.test.csv",
            """
            h1;h2;h3
            <caret>a1;b1;c1
            """.trimIndent()
        )
        val moveLeftOnFirst = MoveColumnLeftAction()
        val leftEvent = createEvent(moveLeftOnFirst)
        ActionUtil.updateAction(moveLeftOnFirst, leftEvent)
        Assert.assertTrue(leftEvent.presentation.isVisible)
        Assert.assertFalse(leftEvent.presentation.isEnabled)

        val moveRightOnFirst = MoveColumnRightAction()
        val rightEvent = createEvent(moveRightOnFirst)
        ActionUtil.updateAction(moveRightOnFirst, rightEvent)
        Assert.assertTrue(rightEvent.presentation.isVisible)
        Assert.assertTrue(rightEvent.presentation.isEnabled)

        myFixture.configureByText(
            "move_edge_last.test.csv",
            """
            h1;h2;h3
            a1;b1;<caret>c1
            """.trimIndent()
        )
        val moveRightOnLast = MoveColumnRightAction()
        val rightLastEvent = createEvent(moveRightOnLast)
        ActionUtil.updateAction(moveRightOnLast, rightLastEvent)
        Assert.assertTrue(rightLastEvent.presentation.isVisible)
        Assert.assertFalse(rightLastEvent.presentation.isEnabled)
    }

    // endregion

    // region Column Actions Execution

    @Test
    fun testInsertColumnLeftAndRight() {
        myFixture.configureByText(
            "insert_col.test.csv",
            """
            h1;h2
            a1;<caret>b1
            """.trimIndent()
        )
        performAndWait(InsertColumnLeftAction()) { myFixture.file.text.contains("a1;;b1") }
        myFixture.checkResult(
            """
            h1;;h2
            a1;;b1
            """.trimIndent()
        )

        myFixture.configureByText(
            "insert_col_right.test.csv",
            """
            h1;h2
            a1;<caret>b1
            """.trimIndent()
        )
        performAndWait(InsertColumnRightAction()) { myFixture.file.text.contains("a1;b1;;") }
        myFixture.checkResult(
            """
            h1;h2;;
            a1;b1;;
            """.trimIndent()
        )
    }

    @Test
    fun testMoveColumnLeftAndRight() {
        myFixture.configureByText(
            "move_col.test.csv",
            """
            h1;h2;h3
            a1;<caret>b1;c1
            """.trimIndent()
        )
        performAndWait(MoveColumnLeftAction()) { myFixture.file.text.contains("b1;a1;c1") }
        myFixture.checkResult(
            """
            h2;h1;h3
            b1;a1;c1
            """.trimIndent()
        )

        myFixture.configureByText(
            "move_col_right.test.csv",
            """
            h1;h2;h3
            a1;<caret>b1;c1
            """.trimIndent()
        )
        performAndWait(MoveColumnRightAction()) { myFixture.file.text.contains("a1;c1;b1") }
        myFixture.checkResult(
            """
            h1;h3;h2
            a1;c1;b1
            """.trimIndent()
        )
    }

    @Test
    fun testSelectColumnCellAndSelectColumn() {
        myFixture.configureByText(
            "select_col.test.csv",
            """
            h1;h2
            a1;<caret>b1
            a2;b2
            """.trimIndent()
        )
        performAndWait(SelectColumnCellAction()) { myFixture.editor.selectionModel.selectedText == "b1" }
        Assert.assertEquals("b1", myFixture.editor.selectionModel.selectedText)

        performAndWait(SelectColumnAction()) { myFixture.editor.caretModel.caretCount == 3 }
        Assert.assertEquals(listOf("h2", "b1", "b2"), myFixture.editor.caretModel.allCarets.map { it.selectedText })
    }

    @Test
    fun testRemoveColumn() {
        myFixture.configureByText(
            "remove_col.test.csv",
            """
            h1;h2;h3
            a1;<caret>b1;c1
            a2;b2;c2
            """.trimIndent()
        )
        performAndWait(RemoveColumnAction()) { !myFixture.file.text.contains("b1") }
        myFixture.checkResult(
            """
            h1;h3
            a1;c1
            a2;c2
            """.trimIndent()
        )
    }

    // endregion
}
