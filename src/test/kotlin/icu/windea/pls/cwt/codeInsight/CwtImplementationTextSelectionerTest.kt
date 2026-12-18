package icu.windea.pls.cwt.codeInsight

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtPropertyKey
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtImplementationTextSelectioner
 */
@RunWith(JUnit4::class)
class CwtImplementationTextSelectionerTest : BasePlatformTestCase() {
    private val selectioner = CwtImplementationTextSelectioner()

    @Test
    fun forPropertyKey_withAttachedComments() {
        myFixture.configureByText(
            "test.cwt",
            """
            # doc line 1
            # doc line 2
            <caret>key = value
            """.trimIndent()
        )
        val key = myFixture.file.findElementAt(myFixture.caretOffset)?.parentOfType<CwtPropertyKey>(withSelf = true)!!
        val start = selectioner.getTextStartOffset(key)
        val end = selectioner.getTextEndOffset(key)
        val selected = myFixture.file.text.substring(start, end)
        Assert.assertEquals("# doc line 1\n# doc line 2\nkey = value", selected)
    }

    @Test
    fun forPropertyKey_withoutComments() {
        myFixture.configureByText("test.cwt", "<caret>key = value")
        val key = myFixture.file.findElementAt(myFixture.caretOffset)?.parentOfType<CwtPropertyKey>(withSelf = true)!!
        val property = key.parent as CwtProperty
        val start = selectioner.getTextStartOffset(key)
        val end = selectioner.getTextEndOffset(key)
        Assert.assertEquals(property.textRange.startOffset, start)
        Assert.assertEquals(property.textRange.endOffset, end)
        Assert.assertEquals("key = value", myFixture.file.text.substring(start, end))
    }
}
