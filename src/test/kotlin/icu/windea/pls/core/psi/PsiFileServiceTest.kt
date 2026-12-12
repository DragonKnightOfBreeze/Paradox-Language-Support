package icu.windea.pls.core.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.endOffset
import com.intellij.psi.util.startOffset
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtBlock
import icu.windea.pls.cwt.psi.CwtProperty
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see PsiFileService
 */
@RunWith(JUnit4::class)
class PsiFileServiceTest : BasePlatformTestCase() {
    private fun configureCwt(text: String): PsiFile = myFixture.configureByText("test.cwt", text)

    private fun PsiFile.firstBlock(): CwtBlock = PsiTreeUtil.findChildOfType(this, CwtBlock::class.java)!!

    private fun identity(element: PsiElement): PsiElement = element

    private fun containingBlock(element: PsiElement): PsiElement? = PsiTreeUtil.getParentOfType(element, CwtBlock::class.java)

    // region findElementAt

    @Test
    fun findElementAt_negativeOffsetReturnsNull() {
        val file = configureCwt("a = 1")
        assertNull(PsiFileService.findElementAt(file, -1, transform = ::identity))
    }

    @Test
    fun findElementAt_forwardPrefersElementAtOffset() {
        val file = configureCwt("a = 1")
        val result = PsiFileService.findElementAt(file, 2, forward = true, transform = ::identity)
        assertEquals("=", result?.text)
    }

    @Test
    fun findElementAt_backwardPrefersLeftElement() {
        val file = configureCwt("a = 1")
        val result = PsiFileService.findElementAt(file, 2, forward = false, transform = ::identity)
        assertEquals(" ", result?.text)
    }

    @Test
    fun findElementAt_backwardAtZeroReturnsNull() {
        val file = configureCwt("a = 1")
        assertNull(PsiFileService.findElementAt(file, 0, forward = false, transform = ::identity))
    }

    @Test
    fun findElementAt_nullForwardFallsBackToLeftOnTransformMiss() {
        val file = configureCwt("a = 1")
        val result = PsiFileService.findElementAt(file, 2, forward = null) { element ->
            element.takeIf { it.text == " " }
        }
        assertEquals(" ", result?.text)
    }

    @Test
    fun findElementAt_transformRejectingAllElementsReturnsNull() {
        val file = configureCwt("a = 1")
        assertNull(PsiFileService.findElementAt(file, 2, transform = { null }))
    }

    // endregion

    // region findElementsBetween

    @Test
    fun findElementsBetween_collectsIntersectingBlockChildren() {
        val file = configureCwt("key = { a = 1 b = 2 c = 3 d = 4 }")
        val block = file.firstBlock()
        val properties = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java)
        val startOffset = properties[1].startOffset // b = 2
        val endOffset = properties[2].endOffset // c = 3

        val names = PsiFileService.findElementsBetween(file, startOffset, endOffset) { containingBlock(it) }
            .filterIsInstance<CwtProperty>()
            .map { it.name }
            .toList()

        assertEquals(listOf("b", "c"), names)
    }

    @Test
    fun findElementsBetween_startNotLessThanEndReturnsEmpty() {
        val file = configureCwt("key = { a = 1 b = 2 }")
        val block = file.firstBlock()
        val properties = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java)
        val result = PsiFileService.findElementsBetween(file, properties[1].startOffset, properties[0].endOffset) { containingBlock(it) }
        assertTrue(result.none())
    }

    @Test
    fun findElementsBetween_negativeOffsetsReturnEmpty() {
        val file = configureCwt("key = { a = 1 }")
        assertTrue(PsiFileService.findElementsBetween(file, -1, 5) { containingBlock(it) }.none())
        assertTrue(PsiFileService.findElementsBetween(file, 1, -1) { containingBlock(it) }.none())
    }

    @Test
    fun findElementsBetween_rootTransformRejectingReturnsEmpty() {
        val file = configureCwt("key = { a = 1 b = 2 }")
        val result = PsiFileService.findElementsBetween(file, 1, 6) { null }
        assertTrue(result.none())
    }

    // endregion

    // region findReferenceAt

    @Test
    fun findReferenceAt_negativeOffsetReturnsNull() {
        val file = configureCwt("a = 1")
        assertNull(PsiFileService.findReferenceAt(file, -1) { true })
    }

    @Test
    fun findReferenceAt_noReferenceReturnsNull() {
        // Use plain text so that no CWT reference contributor is triggered during resolution.
        val file = myFixture.configureByText("test.txt", "a = 1")
        assertNull(PsiFileService.findReferenceAt(file, 1) { true })
    }

    // endregion
}
