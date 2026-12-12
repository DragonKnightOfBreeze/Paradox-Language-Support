package icu.windea.pls.core.psi

import com.intellij.psi.PsiComment
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.commentText
import icu.windea.pls.cwt.psi.CwtDocComment
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see PsiService
 */
@RunWith(JUnit4::class)
class PsiServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region getAttachedComments

    @Test
    fun getAttachedComments_none() {
        val property = configurePropertyAtCaret("key = <caret>value")
        assertTrue(PsiService.getAttachedComments(property).toList().isEmpty())
    }

    @Test
    fun getAttachedComments_singleLine() {
        val property = configurePropertyAtCaret(
            """
            # attached comment
            key = <caret>value
            """.trimIndent(),
        )
        val comments = PsiService.getAttachedComments(property).toList()
        assertEquals(1, comments.size)
        assertEquals("attached comment", comments[0].commentText)
    }

    @Test
    fun getAttachedComments_multiLineReversedOrder() {
        val property = configurePropertyAtCaret(
            """
            # first attached
            # second attached
            key = <caret>value
            """.trimIndent(),
        )
        val comments = PsiService.getAttachedComments(property).toList()
        assertEquals(listOf("second attached", "first attached"), comments.map { it.commentText })
    }

    @Test
    fun getAttachedComments_separatedByBlankLine() {
        val property = configurePropertyAtCaret(
            """
            # detached comment

            key = <caret>value
            """.trimIndent(),
        )
        assertTrue(PsiService.getAttachedComments(property).toList().isEmpty())
    }

    @Test
    fun getAttachedComments_onlyLastGroupAfterBlankLine() {
        val property = configurePropertyAtCaret(
            """
            # first group

            # second attached
            key = <caret>value
            """.trimIndent(),
        )
        val comments = PsiService.getAttachedComments(property).toList()
        assertEquals(listOf("second attached"), comments.map { it.commentText })
    }

    @Test
    fun getAttachedComments_insideBlock() {
        val property = configurePropertyAtCaret(
            """
            root = {
                # attached comment
                inner_key = <caret>value
            }
            """.trimIndent(),
        )
        val comments = PsiService.getAttachedComments(property).toList()
        assertEquals(listOf("attached comment"), comments.map { it.commentText })
    }

    // endregion

    // region getAttachingElement

    @Test
    fun getAttachingElement_immediatelyFollowingProperty() {
        val comment = configureCommentAtCaret(
            """
            # <caret>attached comment
            key = value
            """.trimIndent(),
        )
        val attaching = PsiService.getAttachingElement(comment)
        assertTrue(attaching is CwtProperty)
        assertEquals("key", (attaching as CwtProperty).name)
    }

    @Test
    fun getAttachingElement_trailingCommentReturnsNull() {
        val comment = configureCommentAtCaret(
            """
            key = value
            # <caret>trailing comment
            """.trimIndent(),
        )
        assertNull(PsiService.getAttachingElement(comment))
    }

    @Test
    fun getAttachingElement_separatedByBlankLineReturnsNull() {
        val comment = configureCommentAtCaret(
            """
            # <caret>detached comment

            key = value
            """.trimIndent(),
        )
        assertNull(PsiService.getAttachingElement(comment))
    }

    @Test
    fun getAttachingElement_insideBlock() {
        val comment = configureCommentAtCaret(
            """
            root = {
                # <caret>inner comment
                inner_key = value
            }
            """.trimIndent(),
        )
        val attaching = PsiService.getAttachingElement(comment)
        assertTrue(attaching is CwtProperty)
        assertEquals("inner_key", (attaching as CwtProperty).name)
    }

    @Test
    fun getAttachingElement_onlyLastConsecutiveCommentAttaches() {
        val comment = configureCommentAtCaret(
            """
            # first
            # <caret>second
            key = value
            """.trimIndent(),
        )
        val attaching = PsiService.getAttachingElement(comment)
        assertTrue(attaching is CwtProperty)
        assertEquals("key", (attaching as CwtProperty).name)
    }

    // endregion

    // region findSiblingComments

    @Test
    fun findSiblingComments_single() {
        val comment = configureCommentAtCaret("# <caret>comment")
        val comments = PsiService.findSiblingComments(comment)
        assertEquals(listOf("comment"), comments.map { it.commentText })
    }

    @Test
    fun findSiblingComments_middleOfConsecutiveGroup() {
        val comment = configureCommentAtCaret(
            """
            # comment_a
            # <caret>comment_b
            # comment_c
            """.trimIndent(),
        )
        val comments = PsiService.findSiblingComments(comment)
        assertEquals(listOf("comment_a", "comment_b", "comment_c"), comments.map { it.commentText })
    }

    @Test
    fun findSiblingComments_fromFirstComment() {
        val comment = configureCommentAtCaret(
            """
            # <caret>first
            # second
            # third
            """.trimIndent(),
        )
        assertEquals(3, PsiService.findSiblingComments(comment).size)
    }

    @Test
    fun findSiblingComments_fromLastComment() {
        val comment = configureCommentAtCaret(
            """
            # first
            # second
            # <caret>third
            """.trimIndent(),
        )
        assertEquals(3, PsiService.findSiblingComments(comment).size)
    }

    @Test
    fun findSiblingComments_boundedByBlankLines() {
        val comment = configureCommentAtCaret(
            """
            # comment

            # <caret>comment
            # comment

            # comment
            """.trimIndent(),
        )
        assertEquals(2, PsiService.findSiblingComments(comment).size)
    }

    @Test
    fun findSiblingComments_filteredByDocComment() {
        val comment = configureCommentAtCaret(
            """
            # comment

            # comment
            ### <caret>doc comment
            ### doc comment
            # comment
            ### comment
            """.trimIndent(),
        )
        val comments = PsiService.findSiblingComments(comment) { it is CwtDocComment }
        assertEquals(listOf("doc comment", "doc comment"), comments.map { it.commentText })
    }

    @Test
    fun findSiblingComments_defaultPredicateIncludesMixedCommentTypes() {
        val comment = configureCommentAtCaret(
            """
            # line comment
            ### <caret>doc comment
            # line comment
            """.trimIndent(),
        )
        assertEquals(3, PsiService.findSiblingComments(comment).size)
    }

    @Test
    fun findSiblingComments_returnsEmptyWhenCurrentDoesNotMatchPredicate() {
        val comment = configureCommentAtCaret(
            """
            # <caret>line comment
            ### doc comment
            """.trimIndent(),
        )
        assertTrue(PsiService.findSiblingComments(comment) { it is CwtDocComment }.isEmpty())
    }

    // endregion

    // region findAllSiblingCommentsIn

    @Test
    fun findAllSiblingCommentsIn_none() {
        val property = configurePropertyAtCaret("key = <caret>value")
        assertTrue(PsiService.findAllSiblingCommentsIn(property.parent).isEmpty())
    }

    @Test
    fun findAllSiblingCommentsIn_singleGroup() {
        val property = configurePropertyAtCaret(
            """
            # comment 1
            # comment 2
            key = <caret>value
            """.trimIndent(),
        )
        val groups = PsiService.findAllSiblingCommentsIn(property.parent)
        assertEquals(1, groups.size)
        assertEquals(2, groups[0].size)
    }

    @Test
    fun findAllSiblingCommentsIn_multipleGroupsSeparatedByProperties() {
        val property = configurePropertyAtCaret(
            """
            # group A1
            # group A2
            key_a = value

            # group B1
            key_b = <caret>value
            """.trimIndent(),
        )
        assertEquals(2, PsiService.findAllSiblingCommentsIn(property.parent).size)
    }

    @Test
    fun findAllSiblingCommentsIn_multipleGroupsSeparatedByBlankLines() {
        val comment = configureCommentAtCaret(
            """
            # group 1

            # group 2
            # <caret>group 2 continues
            """.trimIndent(),
        )
        assertEquals(2, PsiService.findAllSiblingCommentsIn(comment.parent).size)
    }

    @Test
    fun findAllSiblingCommentsIn_filteredByPredicate() {
        val comment = configureCommentAtCaret(
            """
            # line comment
            ### <caret>doc comment
            """.trimIndent(),
        )
        val groups = PsiService.findAllSiblingCommentsIn(comment.parent) { it is CwtDocComment }
        assertEquals(1, groups.size)
        assertTrue(groups[0].all { it is CwtDocComment })
    }

    // endregion

    // region getOwnedComments

    @Test
    fun getOwnedComments_allMatchInForwardOrder() {
        val property = configurePropertyAtCaret(
            """
            # first
            # second
            key = <caret>value
            """.trimIndent(),
        )
        val comments = PsiService.getOwnedComments(property)
        assertEquals(listOf("first", "second"), comments.map { it.commentText })
    }

    @Test
    fun getOwnedComments_truncatesLeadingNonMatchingComments() {
        val property = configurePropertyAtCaret(
            """
            # first
            # second
            key = <caret>value
            """.trimIndent(),
        )
        val comments = PsiService.getOwnedComments(property) { it.commentText == "second" }
        assertEquals(listOf("second"), comments.map { it.commentText })
    }

    @Test
    fun getOwnedComments_noAttachedCommentsReturnsEmpty() {
        val property = configurePropertyAtCaret("key = <caret>value")
        assertTrue(PsiService.getOwnedComments(property).isEmpty())
    }

    @Test
    fun getOwnedComments_noMatchingCommentsReturnsEmpty() {
        val property = configurePropertyAtCaret(
            """
            # comment
            key = <caret>value
            """.trimIndent(),
        )
        assertTrue(PsiService.getOwnedComments(property) { it.commentText == "other" }.isEmpty())
    }

    @Test
    fun getOwnedComments_keepsOnlyLastConsecutiveMatchingSegment() {
        val property = configurePropertyAtCaret(
            """
            ### first doc
            # line comment
            ### second doc
            key = <caret>value
            """.trimIndent(),
        )
        val comments = PsiService.getOwnedComments(property) { it is CwtDocComment }
        assertEquals(listOf("second doc"), comments.map { it.commentText })
    }

    // endregion

    // region getLineCommentText

    @Test
    fun getLineCommentText_emptyListReturnsNull() {
        assertNull(PsiService.getLineCommentText(emptyList()))
    }

    @Test
    fun getLineCommentText_singleComment() {
        val comment = configureCommentAtCaret("# <caret>hello world")
        assertEquals("hello world<br>", PsiService.getLineCommentText(listOf(comment)))
    }

    @Test
    fun getLineCommentText_multiLineJoinedWithBr() {
        val comment = configureCommentAtCaret(
            """
            # <caret>line 1
            # line 2
            """.trimIndent(),
        )
        val comments = PsiService.findSiblingComments(comment)
        assertEquals("line 1<br> line 2<br>", PsiService.getLineCommentText(comments))
    }

    @Test
    fun getLineCommentText_trailingSlashJoinsWithoutBr() {
        val comment = configureCommentAtCaret(
            """
            # <caret>continued/
            # next line
            """.trimIndent(),
        )
        val comments = PsiService.findSiblingComments(comment)
        assertEquals("continued next line<br>", PsiService.getLineCommentText(comments))
    }

    @Test
    fun getLineCommentText_trailingFullwidthCommaJoinsWithoutBr() {
        val comment = configureCommentAtCaret(
            """
            # <caret>line 1，
            # line 2
            """.trimIndent(),
        )
        val comments = PsiService.findSiblingComments(comment)
        assertEquals("line 1， line 2<br>", PsiService.getLineCommentText(comments))
    }

    // endregion

    // region getDocCommentText

    @Test
    fun getDocCommentText_emptyListReturnsNull() {
        assertNull(PsiService.getDocCommentText(emptyList()) { false })
    }

    @Test
    fun getDocCommentText_plainLinesRenderedAsHtml() {
        val comment = configureCommentAtCaret(
            """
            # <caret>line 1
            # line 2
            """.trimIndent(),
        )
        val comments = PsiService.findSiblingComments(comment)
        assertEquals("line 1<br> line 2<br>", PsiService.getDocCommentText(comments) { it.startsWith("####") })
    }

    @Test
    fun getDocCommentText_markdownLinesRenderedToHtml() {
        val comment = configureCommentAtCaret(
            """
            #### <caret>heading
            # content
            """.trimIndent(),
        )
        val comments = PsiService.findSiblingComments(comment)
        val result = PsiService.getDocCommentText(comments) { it.startsWith("####") }
        assertNotNull(result)
        assertTrue(result!!.contains("heading"))
    }

    @Test
    fun getDocCommentText_singlePlainLine() {
        val comment = configureCommentAtCaret("# <caret>single line")
        assertEquals("single line<br>", PsiService.getDocCommentText(listOf(comment)) { it.startsWith("####") })
    }

    // endregion

    private fun configurePropertyAtCaret(text: String): CwtProperty {
        myFixture.configureByText("test.cwt", text)
        return myFixture.findElementAtCaret()?.parentOfType<CwtProperty>()!!
    }

    private fun configureCommentAtCaret(text: String): PsiComment {
        myFixture.configureByText("test.cwt", text)
        return myFixture.findElementAtCaret()?.parentOfType<PsiComment>(withSelf = true)!!
    }
}
