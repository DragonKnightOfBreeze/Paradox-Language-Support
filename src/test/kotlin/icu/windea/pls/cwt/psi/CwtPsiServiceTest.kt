package icu.windea.pls.cwt.psi

import com.intellij.psi.PsiComment
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.commentText
import icu.windea.pls.core.psi.PsiService
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.test.assertNotEquals

/**
 * @see CwtPsiService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtPsiServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region getOwnedDocComments

    @Test
    fun getOwnedDocComments_filtersToDocCommentsOnly() {
        val property = configureProperty(
            """
            # line comment
            ### attached doc
            key = <caret>value
            """.trimIndent(),
        )
        val comments = CwtPsiService.getOwnedDocComments(property)
        assertEquals(1, comments.size)
        assertTrue(comments[0] is CwtDocComment)
        assertEquals("attached doc", comments[0].commentText)
    }

    @Test
    fun getOwnedDocComments_onlyLineCommentReturnsEmpty() {
        val property = configureProperty(
            """
            # line comment
            key = <caret>value
            """.trimIndent(),
        )
        assertTrue(CwtPsiService.getOwnedDocComments(property).isEmpty())
    }

    @Test
    fun getOwnedDocComments_noAttachedCommentReturnsEmpty() {
        val property = configureProperty("key = <caret>value")
        assertTrue(CwtPsiService.getOwnedDocComments(property).isEmpty())
    }

    @Test
    fun getOwnedDocComments_keepsOnlyLastConsecutiveDocSegment() {
        val property = configureProperty(
            """
            ### first doc
            # line comment
            ### second doc
            key = <caret>value
            """.trimIndent(),
        )
        val comments = CwtPsiService.getOwnedDocComments(property)
        assertEquals(listOf("second doc"), comments.map { it.commentText })
    }

    // endregion

    // region getDocCommentText

    @Test
    fun getDocCommentText_plainLinesRenderedAsHtml() {
        val comments = configureSiblingComments(
            """
            # <caret>line 1
            # line 2
            """.trimIndent(),
        )
        assertEquals("line 1<br> line 2<br>", CwtPsiService.getDocCommentText(comments))
    }

    @Test
    fun getDocCommentText_markdownHeadingRenderedToHtml() {
        val comments = configureSiblingComments(
            """
            #### <caret>heading
            # line 2
            """.trimIndent(),
        )
        val result = CwtPsiService.getDocCommentText(comments)
        assertNotNull(result)
        assertTrue(result!!.contains("heading") || result.contains("line 2"))
    }

    @Test
    fun getDocCommentText_emptyListReturnsNull() {
        assertNull(CwtPsiService.getDocCommentText(emptyList()))
    }

    // endregion

    // region findStartElementToExtract + findEndElementToExtract

    @Test
    fun findElementsToExtract_adjacentBracesEmptyBlockReturnsNull() {
        val block = configureBlock("trigger_name = <caret>{}")
        assertNull(CwtPsiService.findStartElementToExtract(block))
        assertNull(CwtPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_multilineEmptyBlockReturnsNull() {
        val block = configureBlock(
            """
            trigger_name = <caret>{
            }
            """.trimIndent(),
        )
        assertNull(CwtPsiService.findStartElementToExtract(block))
        assertNull(CwtPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_multiElementBlockReturnsBoundaryElements() {
        val block = configureBlock(
            """
            trigger_name = <caret>{
                key1 = value1
                key2 = value2
            }
            """.trimIndent(),
        )
        val start = CwtPsiService.findStartElementToExtract(block)
        val end = CwtPsiService.findEndElementToExtract(block)
        assertNotNull(start)
        assertNotNull(end)
        assertNotEquals(start, end)
    }

    @Test
    fun findElementsToExtract_singleElementBlockReturnsSameStartAndEnd() {
        val block = configureBlock(
            """
            trigger_name = <caret>{
                only_key = value
            }
            """.trimIndent(),
        )
        val start = CwtPsiService.findStartElementToExtract(block)
        val end = CwtPsiService.findEndElementToExtract(block)
        assertNotNull(start)
        assertEquals(start, end)
    }

    @Test
    fun findElementsToExtract_skipsLeadingAndTrailingBlankLines() {
        val block = configureBlock(
            """
            trigger_name = <caret>{

                only_key = value


            }
            """.trimIndent(),
        )
        val start = CwtPsiService.findStartElementToExtract(block)
        val end = CwtPsiService.findEndElementToExtract(block)
        assertNotNull(start)
        assertEquals(start, end)
    }

    @Test
    fun findElementsToExtract_preservesLeadingAndTrailingComments() {
        val block = configureBlock(
            """
            trigger_name = <caret>{
                # comment1
                only_key = value
                # comment2
            }
            """.trimIndent(),
        )
        val start = CwtPsiService.findStartElementToExtract(block)
        val end = CwtPsiService.findEndElementToExtract(block)
        assertTrue(start is PsiComment && start.commentText == "comment1")
        assertTrue(end is PsiComment && end.commentText == "comment2")
    }

    // endregion

    private fun configureProperty(text: String): CwtProperty {
        myFixture.configureByText("test.cwt", text)
        return myFixture.findElementAtCaret()?.parentOfType<CwtProperty>()!!
    }

    private fun configureSiblingComments(text: String): List<PsiComment> {
        myFixture.configureByText("test.cwt", text)
        val comment = myFixture.findElementAtCaret()?.parentOfType<PsiComment>(withSelf = true)!!
        return PsiService.findSiblingComments(comment)
    }

    private fun configureBlock(text: String): CwtBlock {
        myFixture.configureByText("test.cwt", text)
        return myFixture.findElementAtCaret()?.parentOfType<CwtBlock>()!!
    }
}
