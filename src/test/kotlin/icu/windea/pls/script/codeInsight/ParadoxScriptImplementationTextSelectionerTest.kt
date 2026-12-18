package icu.windea.pls.script.codeInsight

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptImplementationTextSelectioner
 */
@RunWith(JUnit4::class)
class ParadoxScriptImplementationTextSelectionerTest : BasePlatformTestCase(), ChronicleTestScope {
    private val selectioner = ParadoxScriptImplementationTextSelectioner()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun forPropertyKey_withAttachedComments() {
        myFixture.configureByText(
            "test.txt",
            """
            # comment 1
            # comment 2
            <caret>key = value
            """.trimIndent()
        )
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val start = selectioner.getTextStartOffset(key)
        val end = selectioner.getTextEndOffset(key)
        val selected = myFixture.file.text.substring(start, end)
        Assert.assertEquals("# comment 1\n# comment 2\nkey = value", selected)
    }

    @Test
    fun forPropertyKey_withoutComments() {
        myFixture.configureByText("test.txt", "<caret>key = value")
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val property = key.parent as ParadoxScriptProperty
        val start = selectioner.getTextStartOffset(key)
        val end = selectioner.getTextEndOffset(key)
        Assert.assertEquals(property.textRange.startOffset, start)
        Assert.assertEquals(property.textRange.endOffset, end)
        Assert.assertEquals("key = value", myFixture.file.text.substring(start, end))
    }
}
