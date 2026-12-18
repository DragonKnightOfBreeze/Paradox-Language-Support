package icu.windea.pls.script.editor

import com.intellij.codeInsight.generation.actions.CommentByLineCommentAction
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.script.psi.ParadoxScriptElementTypes
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptCommenter
 */
@RunWith(Enclosed::class)
class ParadoxScriptCommenterTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        private val commenter = ParadoxScriptCommenter()

        @Test
        fun testCommentPrefixes() {
            Assert.assertEquals("#", commenter.lineCommentPrefix)
            Assert.assertNull(commenter.blockCommentPrefix)
            Assert.assertNull(commenter.blockCommentSuffix)
            Assert.assertNull(commenter.commentedBlockCommentPrefix)
            Assert.assertNull(commenter.commentedBlockCommentSuffix)
            // doc comment parts are not supported in Script
            Assert.assertNull(commenter.documentationCommentPrefix)
            Assert.assertNull(commenter.documentationCommentLinePrefix)
            Assert.assertNull(commenter.documentationCommentSuffix)
        }

        @Test
        fun testCommentTokenTypesAndDocDetection() {
            Assert.assertEquals(ParadoxScriptElementTypes.COMMENT, commenter.lineCommentTokenType)
            Assert.assertNull(commenter.blockCommentTokenType)
            Assert.assertNull(commenter.documentationCommentTokenType)
            Assert.assertFalse(commenter.isDocumentationComment(null))
        }
    }

    @RunWith(JUnit4::class)
    @TestDataPath("\$CONTENT_ROOT/testData")
    class PlatformTests : BasePlatformTestCase(), ChronicleTestScope {
        override fun getTestDataPath() = "src/test/testData"

        @Before
        fun doSetUp() = markIntegrationTest()

        @After
        fun doTearDown() = clearIntegrationTest()

        @Test
        fun testToggleComment_addsComment() {
            myFixture.configureByText("commenter.test.txt", "<caret>k = v")
            CommentByLineCommentAction().actionPerformedImpl(project, myFixture.editor)
            myFixture.checkResult("# k = v")
        }

        @Test
        fun testToggleComment_removesComment() {
            myFixture.configureByText("commenter.test.txt", "<caret># k = v")
            CommentByLineCommentAction().actionPerformedImpl(project, myFixture.editor)
            myFixture.checkResult("k = v")
        }
    }
}
