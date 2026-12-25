package icu.windea.pls.lang.intentions.localisation

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.datatransfer.DataFlavor

/**
 * @see CopyLocalisationListWithLocaleIntention
 * @see CopyLocalisationListWithoutLocaleIntention
 */
@RunWith(JUnit4::class)
class CopyLocalisationListIntentionsTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun checkClipboard(text: String) {
        val contents = CopyPasteManager.getInstance().getContents<String>(DataFlavor.stringFlavor)
        assertEquals(text, contents)
    }

    private fun configureSampleFile() {
        myFixture.configureByText(
            "test.yml",
            """
            # Comment
            <caret>l_english:
             # Comment
             KEY:0 "Some text."
             OTHER_KEY:0 "Some other text."
            """.trimIndent(),
        )
    }

    @Test
    fun copyWithLocale() {
        configureSampleFile()

        myFixture.launchAction(ChronicleIntentionBundle.message("intention.copyLocalisationListWithLocale"))
        checkClipboard(
            """
            l_english:
             # Comment
             KEY:0 "Some text."
             OTHER_KEY:0 "Some other text."
            """.trimIndent(),
        )
    }

    @Test
    fun copyWithoutLocale() {
        configureSampleFile()

        myFixture.launchAction(ChronicleIntentionBundle.message("intention.copyLocalisationListWithoutLocale"))
        checkClipboard(
            """
            # Comment
            KEY:0 "Some text."
            OTHER_KEY:0 "Some other text."
            """.trimIndent(),
        )
    }

    // region Availability Boundaries

    @Test
    fun isAvailable_negativeBoundaries() {
        val withLocale = CopyLocalisationListWithLocaleIntention()
        val withoutLocale = CopyLocalisationListWithoutLocaleIntention()

        myFixture.configureByText("not_loc.test.txt", "a = 1")
        assertFalse(withLocale.isAvailable(project, myFixture.editor, myFixture.file))
        assertFalse(withoutLocale.isAvailable(project, myFixture.editor, myFixture.file))

        myFixture.configureByText(
            "caret_on_comment.yml",
            """
            # <caret>Comment
            l_english:
             KEY:0 "Some text."
            """.trimIndent(),
        )
        assertFalse(withLocale.isAvailable(project, myFixture.editor, myFixture.file))
        assertFalse(withoutLocale.isAvailable(project, myFixture.editor, myFixture.file))

        myFixture.configureByText(
            "caret_on_entry.yml",
            """
            l_english:
             <caret>KEY:0 "Some text."
            """.trimIndent(),
        )
        assertFalse(withLocale.isAvailable(project, myFixture.editor, myFixture.file))
        assertFalse(withoutLocale.isAvailable(project, myFixture.editor, myFixture.file))
    }

    @Test
    fun copy_preservesCommentsAndBlankLines() {
        myFixture.configureByText(
            "blank_lines.yml",
            """
            # Leading comment
            <caret>l_english:
             # Inner comment
             KEY_1:0 "One"

             # Between entries
             KEY_2:0 "Two"
             # Trailing comment
            """.trimIndent(),
        )

        // 语法层仅将列表内部的注释和空行归入 `property_list`，文件首尾注释位于列表节点之外
        myFixture.launchAction(ChronicleIntentionBundle.message("intention.copyLocalisationListWithLocale"))
        checkClipboard(
            """
            l_english:
             # Inner comment
             KEY_1:0 "One"

             # Between entries
             KEY_2:0 "Two"
            """.trimIndent(),
        )

        myFixture.launchAction(ChronicleIntentionBundle.message("intention.copyLocalisationListWithoutLocale"))
        checkClipboard(
            """
            # Inner comment
            KEY_1:0 "One"

            # Between entries
            KEY_2:0 "Two"
            """.trimIndent(),
        )
    }

    // endregion
}
