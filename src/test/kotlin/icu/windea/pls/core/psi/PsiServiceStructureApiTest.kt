package icu.windea.pls.core.psi

import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.endOffset
import com.intellij.psi.util.parentOfType
import com.intellij.psi.util.startOffset
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtBlock
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 覆盖 [PsiService] 中边界遍历、结构视图、文本偏移、引用元素与空白范围等 API（注释相关 API 见 [PsiServiceTest]）。
 *
 * @see PsiService
 */
@RunWith(JUnit4::class)
class PsiServiceStructureApiTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun configureCwt(text: String): PsiFile = myFixture.configureByText("test.cwt", text)

    private fun PsiFile.firstBlock(): CwtBlock = PsiTreeUtil.findChildOfType(this, CwtBlock::class.java)!!

    private fun Sequence<PsiElement>.nonWhitespaceTexts(): List<String> {
        return filter { it !is PsiWhiteSpace && it.text.isNotEmpty() }.map { it.text }.toList()
    }

    // region collectBetween

    @Test
    fun collectBetween_forwardStopsBeforeEnd() {
        val block = configureCwt("key = { a = 1 b = 2 c = 3 }").firstBlock()
        val properties = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java)
        val result = PsiService.collectBetween(properties[0], properties[2])
        assertEquals(listOf("b = 2"), result.nonWhitespaceTexts())
    }

    @Test
    fun collectBetween_withoutEndRunsToLastSibling() {
        val block = configureCwt("key = { a = 1 b = 2 c = 3 }").firstBlock()
        val properties = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java)
        val result = PsiService.collectBetween(properties[0], null)
        assertEquals(listOf("b = 2", "c = 3", "}"), result.nonWhitespaceTexts())
    }

    @Test
    fun collectBetween_backwardWalksFromStartToEnd() {
        val block = configureCwt("key = { a = 1 b = 2 c = 3 }").firstBlock()
        val properties = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java)
        val result = PsiService.collectBetween(properties[2], properties[0], forward = false)
        assertEquals(listOf("b = 2"), result.nonWhitespaceTexts())
    }

    // endregion

    // region collectBetweenBounds & collectBetweenLenientBounds

    @Test
    fun collectBetweenBounds_forwardCollectsChildrenBetweenBraces() {
        val block = configureCwt("key = { a = 1 b = 2 }").firstBlock()
        val result = PsiService.collectBetweenBounds(block)!!
        assertEquals(listOf("a = 1", "b = 2"), result.nonWhitespaceTexts())
    }

    @Test
    fun collectBetweenBounds_backwardCollectsInReverseOrder() {
        val block = configureCwt("key = { a = 1 b = 2 }").firstBlock()
        val result = PsiService.collectBetweenBounds(block, forward = false)!!
        assertEquals(listOf("b = 2", "a = 1"), result.nonWhitespaceTexts())
    }

    @Test
    fun collectBetweenBounds_missingRightBoundReturnsNull() {
        val block = configureCwt("key = { a = 1").firstBlock()
        assertNotNull(block.leftBound)
        assertNull(block.rightBound)
        assertNull(PsiService.collectBetweenBounds(block))
    }

    @Test
    fun collectBetweenLenientBounds_missingRightBoundCollectsToLastSibling() {
        val block = configureCwt("key = { a = 1").firstBlock()
        val result = PsiService.collectBetweenLenientBounds(block)!!
        assertEquals(listOf("a = 1"), result.nonWhitespaceTexts())
    }

    @Test
    fun collectBetweenLenientBounds_backwardWithoutRightBoundReturnsNull() {
        val block = configureCwt("key = { a = 1").firstBlock()
        assertNull(PsiService.collectBetweenLenientBounds(block, forward = false))
    }

    @Test
    fun collectBetweenLenientBounds_completeBoundsMatchStrictVariant() {
        val block = configureCwt("key = { a = 1 b = 2 }").firstBlock()
        val result = PsiService.collectBetweenLenientBounds(block)!!
        assertEquals(listOf("a = 1", "b = 2"), result.nonWhitespaceTexts())
    }

    // endregion

    // region isBeforeLeftBound & isBeforeLeftBoundEnd

    @Test
    fun isBeforeLeftBound_comparesOffsetWithLeftBoundStart() {
        val block = configureCwt("key = { a = 1 }").firstBlock()
        val leftBoundStart = block.leftBound!!.startOffset
        assertTrue(PsiService.isBeforeLeftBound(block, leftBoundStart))
        assertTrue(PsiService.isBeforeLeftBound(block, leftBoundStart - 1))
        assertFalse(PsiService.isBeforeLeftBound(block, leftBoundStart + 1))
    }

    @Test
    fun isBeforeLeftBoundEnd_comparesOffsetWithLeftBoundEnd() {
        val block = configureCwt("key = { a = 1 }").firstBlock()
        val leftBoundEnd = block.leftBound!!.endOffset
        assertTrue(PsiService.isBeforeLeftBoundEnd(block, leftBoundEnd))
        assertFalse(PsiService.isBeforeLeftBoundEnd(block, leftBoundEnd + 1))
    }

    // endregion

    // region containsLineBreak & containsBlankLine

    @Test
    fun containsLineBreak_detectsLineBreaksInWhitespace() {
        val file = configureCwt("a = 1\n\nb = 2\nc = 3")
        assertTrue(PsiService.containsLineBreak(file.findElementAt(5) as PsiWhiteSpace))
        assertTrue(PsiService.containsLineBreak(file.findElementAt(12) as PsiWhiteSpace))
        assertFalse(PsiService.containsLineBreak(file.findElementAt(1) as PsiWhiteSpace))
    }

    @Test
    fun containsBlankLine_requiresMoreThanOneLineBreak() {
        val file = configureCwt("a = 1\n\nb = 2\nc = 3")
        assertTrue(PsiService.containsBlankLine(file.findElementAt(5) as PsiWhiteSpace))
        assertFalse(PsiService.containsBlankLine(file.findElementAt(12) as PsiWhiteSpace))
        assertFalse(PsiService.containsBlankLine(file.findElementAt(1) as PsiWhiteSpace))
    }

    // endregion

    // region findAcceptableElementInStructureView

    @Test
    fun findAcceptableElementInStructureView_returnsNearestMatchingAncestor() {
        configureCwt("root = { inner = <caret>value }")
        val leaf = myFixture.findElementAtCaret()!!
        val result = PsiService.findAcceptableElementInStructureView(leaf) { it is CwtProperty }
        assertEquals("inner", (result as CwtProperty).name)
    }

    @Test
    fun findAcceptableElementInStructureView_returnsNullWhenNothingMatchesBeforeFile() {
        configureCwt("root = { inner = <caret>value }")
        val leaf = myFixture.findElementAtCaret()!!
        assertNull(PsiService.findAcceptableElementInStructureView(leaf) { false })
    }

    @Test
    fun findAcceptableElementInStructureView_nullElementReturnsNull() {
        assertNull(PsiService.findAcceptableElementInStructureView(null) { true })
    }

    @Test
    fun findAcceptableElementInStructureView_commentResolvesToAttachingElementWhenEnabled() {
        configureCwt("# <caret>comment\nkey = value")
        val comment = myFixture.findElementAtCaret()!!.let { it as? PsiComment ?: it.parentOfType<PsiComment>()!! }
        val result = PsiService.findAcceptableElementInStructureView(comment, canAttachComments = true) { it is CwtProperty }
        assertEquals("key", (result as CwtProperty).name)
    }

    @Test
    fun findAcceptableElementInStructureView_commentDoesNotResolveWhenAttachingElementIsRejected() {
        configureCwt("# <caret>comment\nkey = value")
        val comment = myFixture.findElementAtCaret()!!.let { it as? PsiComment ?: it.parentOfType<PsiComment>()!! }
        val result = PsiService.findAcceptableElementInStructureView(comment, canAttachComments = true) { it is CwtBlock }
        assertNull(result)
    }

    @Test
    fun findAcceptableElementInStructureView_commentIsNotAttachedByDefault() {
        configureCwt("# <caret>comment\nkey = value")
        val comment = myFixture.findElementAtCaret()!!.let { it as? PsiComment ?: it.parentOfType<PsiComment>()!! }
        assertNull(PsiService.findAcceptableElementInStructureView(comment) { it is CwtProperty })
    }

    // endregion

    // region findTextStartOffsetInView & findTextEndOffsetInView

    @Test
    fun findTextStartOffsetInView_includesAttachedCommentsWhenEnabled() {
        val file = configureCwt("# c1\n# c2\nkey = value")
        val property = PsiTreeUtil.findChildOfType(file, CwtProperty::class.java)!!
        assertEquals(0, PsiService.findTextStartOffsetInView(property, canAttachComment = true))
    }

    @Test
    fun findTextStartOffsetInView_usesElementStartByDefault() {
        val file = configureCwt("# c1\n# c2\nkey = value")
        val property = PsiTreeUtil.findChildOfType(file, CwtProperty::class.java)!!
        assertEquals(property.startOffset, PsiService.findTextStartOffsetInView(property))
    }

    @Test
    fun findTextStartOffsetInView_withoutAttachedCommentsUsesElementStart() {
        val file = configureCwt("# c1\n\nkey = value")
        val property = PsiTreeUtil.findChildOfType(file, CwtProperty::class.java)!!
        assertEquals(property.startOffset, PsiService.findTextStartOffsetInView(property, canAttachComment = true))
    }

    @Test
    fun findTextEndOffsetInView_usesElementEnd() {
        val file = configureCwt("key = value\nother = value")
        val property = PsiTreeUtil.findChildOfType(file, CwtProperty::class.java)!!
        assertEquals(property.endOffset, PsiService.findTextEndOffsetInView(property))
    }

    // endregion

    // region getReferenceElement

    @Test
    fun getReferenceElement_nullReturnsNull() {
        assertNull(PsiService.getReferenceElement(null))
    }

    @Test
    fun getReferenceElement_leafResolvesToParent() {
        configureCwt("key = <caret>value")
        val leaf = myFixture.findElementAtCaret()!!
        assertSame(leaf.parent, PsiService.getReferenceElement(leaf))
    }

    @Test
    fun getReferenceElement_compositeElementResolvesToItself() {
        val file = configureCwt("key = value")
        val property = PsiTreeUtil.findChildOfType(file, CwtProperty::class.java)!!
        assertSame(property, PsiService.getReferenceElement(property))
    }

    @Test
    fun getReferenceElement_whitespaceResolvesFromPreviousSibling() {
        val file = configureCwt("a = 1\nb = 2")
        val whitespace = file.findElementAt(5)!!
        assertTrue(whitespace is PsiWhiteSpace)
        val previous = whitespace.prevSibling
        val expected = if (previous is com.intellij.psi.impl.source.tree.LeafPsiElement) previous.parent else previous
        assertSame(expected, PsiService.getReferenceElement(whitespace))
    }

    @Test
    fun getReferenceElement_leadingWhitespaceWithoutPreviousSiblingReturnsNull() {
        val file = configureCwt("  a = 1")
        val whitespace = file.findElementAt(0)!!
        assertTrue(whitespace is PsiWhiteSpace)
        if (whitespace.prevSibling == null) {
            assertNull(PsiService.getReferenceElement(whitespace))
        }
    }

    // endregion

    // region getSpaceExtendedTextRange

    @Test
    fun getSpaceExtendedTextRange_expandsAcrossSurroundingWhitespace() {
        val text = "key = { a = 1   b = 2   c = 3 }"
        val block = configureCwt(text).firstBlock()
        val b = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java)[1]
        val range = PsiService.getSpaceExtendedTextRange(b)
        assertEquals(text.indexOf("a = 1") + "a = 1".length, range.startOffset)
        assertEquals(text.indexOf("c = 3"), range.endOffset)
    }

    @Test
    fun getSpaceExtendedTextRange_withoutSurroundingWhitespaceKeepsElementRange() {
        val block = configureCwt("key = {a = 1}").firstBlock()
        val a = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java).single()
        assertEquals(a.textRange, PsiService.getSpaceExtendedTextRange(a))
    }

    // endregion

    // region Presentable Text

    @Test
    fun getDefaultPresentableText_fileUsesFileName() {
        val file = configureCwt("key = value")
        assertEquals("test.cwt", PsiService.getDefaultPresentableText(file))
    }

    @Test
    fun getDefaultPresentableText_nonNavigatableElementReturnsNull() {
        val file = configureCwt("a = 1\nb = 2")
        assertNull(PsiService.getDefaultPresentableText(file.findElementAt(5)!!))
    }

    @Test
    fun toDefaultPresentableString_appendsNameForNamedElement() {
        val file = configureCwt("key = value")
        val property = PsiTreeUtil.findChildOfType(file, CwtProperty::class.java)!!
        assertEquals("CwtProperty: key", PsiService.toDefaultPresentableString(property))
    }

    @Test
    fun toDefaultPresentableString_omitsNameForUnnamedElement() {
        val file = configureCwt("a = 1\nb = 2")
        assertEquals("PsiWhiteSpace", PsiService.toDefaultPresentableString(file.findElementAt(5)!!))
    }

    // endregion
}
