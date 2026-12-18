package icu.windea.pls.lang.intentions.localisation

import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection

/**
 * @see CopyLocalisationIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CopyLocalisationIntentionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val intention = CopyLocalisationIntention()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() {
        CopyPasteManager.getInstance().setContents(StringSelection(""))
        clearIntegrationTest()
    }

    private fun waitForClipboard(expected: String) {
        val deadline = System.currentTimeMillis() + 5000L
        while (System.currentTimeMillis() < deadline) {
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            val current = CopyPasteManager.getInstance().getContents<String>(DataFlavor.stringFlavor)
            if (current == expected) return
            Thread.sleep(20)
        }
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
        Assert.assertEquals(expected, CopyPasteManager.getInstance().getContents<String>(DataFlavor.stringFlavor))
    }

    @Test
    fun testIsAvailable_andPreview() {
        myFixture.configureByText("not_loc.test.txt", "a = 1")
        Assert.assertFalse(intention.isAvailable(project, myFixture.editor, myFixture.file))

        myFixture.configureByText(
            "avail_l_english.test.yml",
            """
            # comment
            <caret>
            l_english:
             k1:0 "Hello"
            """.trimIndent()
        )
        Assert.assertFalse(intention.isAvailable(project, myFixture.editor, myFixture.file))

        myFixture.configureByText(
            "avail_2_l_english.test.yml",
            """
            l_english:
             k1:0 "<caret>Hello"
            """.trimIndent()
        )
        Assert.assertTrue(intention.isAvailable(project, myFixture.editor, myFixture.file))
        Assert.assertEquals(IntentionPreviewInfo.EMPTY, intention.generatePreview(project, myFixture.editor, myFixture.file))
        Assert.assertEquals(ChronicleIntentionBundle.message("intention.copyLocalisation"), intention.familyName)
    }

    @Test
    fun testCopySingle() {
        CopyPasteManager.getInstance().setContents(StringSelection(""))
        myFixture.configureByText(
            "copy_single_l_english.test.yml",
            """
            l_english:
             k1:0 "<caret>Hello"
             k2:0 "World"
            """.trimIndent()
        )
        intention.invoke(project, myFixture.editor, myFixture.file)
        waitForClipboard("k1:0 \"Hello\"")
    }

    @Test
    fun testCopyLocaleAll() {
        CopyPasteManager.getInstance().setContents(StringSelection(""))
        myFixture.configureByText(
            "copy_locale_l_english.test.yml",
            """
            <caret>l_english:
             k1:0 "Hello"
             k2:0 "World"
            """.trimIndent()
        )
        intention.invoke(project, myFixture.editor, myFixture.file)
        waitForClipboard("k1:0 \"Hello\"\nk2:0 \"World\"")
    }

    @Test
    fun testCopySelection() {
        CopyPasteManager.getInstance().setContents(StringSelection(""))
        myFixture.configureByText(
            "copy_selection_l_english.test.yml",
            """
            l_english:
             <selection>k1:0 "Hello"
             k2:0 "Worl<caret></selection>d"
             k3:0 "Skip"
            """.trimIndent()
        )
        intention.invoke(project, myFixture.editor, myFixture.file)
        waitForClipboard("k1:0 \"Hello\"\nk2:0 \"World\"")
    }
}
