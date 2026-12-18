package icu.windea.pls.cwt.editor

import com.intellij.codeInsight.generation.actions.CommentByLineCommentAction
import com.intellij.psi.PsiComment
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtElementTypes
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtCommenter
 */
@RunWith(Enclosed::class)
class CwtCommenterTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        private val commenter = CwtCommenter()

        @Test
        fun testCompanionConstants() {
            Assert.assertEquals("#", CwtCommenter.LINE_COMMENT_PREFIX)
            Assert.assertEquals("##", CwtCommenter.OPTION_COMMENT_PREFIX)
            Assert.assertEquals("###", CwtCommenter.DOC_COMMENT_PREFIX)
            Assert.assertEquals("####", CwtCommenter.MD_DOC_COMMENT_PREFIX)
        }

        @Test
        fun testCommentPrefixes() {
            Assert.assertEquals(CwtCommenter.LINE_COMMENT_PREFIX, commenter.lineCommentPrefix)
            Assert.assertEquals(CwtCommenter.DOC_COMMENT_PREFIX, commenter.documentationCommentPrefix)
            Assert.assertEquals(CwtCommenter.DOC_COMMENT_PREFIX, commenter.documentationCommentLinePrefix)
            Assert.assertNull(commenter.documentationCommentSuffix)
            Assert.assertNull(commenter.blockCommentPrefix)
            Assert.assertNull(commenter.blockCommentSuffix)
            Assert.assertNull(commenter.commentedBlockCommentPrefix)
            Assert.assertNull(commenter.commentedBlockCommentSuffix)
        }

        @Test
        fun testCommentTokenTypes() {
            Assert.assertEquals(CwtElementTypes.COMMENT, commenter.lineCommentTokenType)
            Assert.assertEquals(CwtElementTypes.DOC_COMMENT, commenter.documentationCommentTokenType)
            Assert.assertNull(commenter.blockCommentTokenType)
        }
    }

    @RunWith(JUnit4::class)
    @TestDataPath("\$CONTENT_ROOT/testData")
    class PlatformTests : BasePlatformTestCase() {
        override fun getTestDataPath() = "src/test/testData"

        @Test
        fun testIsDocumentationComment() {
            val commenter = CwtCommenter()
            myFixture.configureByText(
                "commenter_tokens.test.cwt",
                """
                # comment
                ## option=1
                ### doc comment
                """.trimIndent()
            )
            val comments = PsiTreeUtil.collectElementsOfType(myFixture.file, PsiComment::class.java).toList()
            assertEquals(3, comments.size)
            val (line, option, doc) = comments
            assertFalse(commenter.isDocumentationComment(line))
            assertFalse(commenter.isDocumentationComment(option))
            assertTrue(commenter.isDocumentationComment(doc))
        }

        @Test
        fun testIsDocumentationCommentText() {
            val commenter = CwtCommenter()
            myFixture.configureByText(
                "commenter_doc_text.test.cwt",
                """
                ### doc comment
                """.trimIndent()
            )
            val doc = PsiTreeUtil.findChildOfType(myFixture.file, PsiComment::class.java)
            assertNotNull(doc)
            val docFirstChild = doc!!.firstChild
            assertNotNull(docFirstChild)
            assertTrue(commenter.isDocumentationCommentText(docFirstChild!!))
        }

        @Test
        fun testToggleComment_addsComment() {
            myFixture.configureByText("commenter.test.cwt", "<caret>k = v")
            CommentByLineCommentAction().actionPerformedImpl(project, myFixture.editor)
            myFixture.checkResult("# k = v")
        }

        @Test
        fun testToggleComment_removesComment() {
            myFixture.configureByText("commenter.test.cwt", "<caret># k = v")
            CommentByLineCommentAction().actionPerformedImpl(project, myFixture.editor)
            myFixture.checkResult("k = v")
        }
    }
}
