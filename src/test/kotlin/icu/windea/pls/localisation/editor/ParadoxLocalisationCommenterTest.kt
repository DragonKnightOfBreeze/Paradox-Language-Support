package icu.windea.pls.localisation.editor

import com.intellij.codeInsight.generation.actions.CommentByLineCommentAction
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationElementTypes
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationCommenter
 */
@RunWith(Enclosed::class)
class ParadoxLocalisationCommenterTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        private val commenter = ParadoxLocalisationCommenter()

        @Test
        fun testCommentPrefixes() {
            Assert.assertEquals("#", commenter.lineCommentPrefix)
            Assert.assertNull(commenter.blockCommentPrefix)
            Assert.assertNull(commenter.blockCommentSuffix)
            Assert.assertNull(commenter.commentedBlockCommentPrefix)
            Assert.assertNull(commenter.commentedBlockCommentSuffix)
            // doc comment parts are not supported in Localisation
            Assert.assertNull(commenter.documentationCommentPrefix)
            Assert.assertNull(commenter.documentationCommentLinePrefix)
            Assert.assertNull(commenter.documentationCommentSuffix)
        }

        @Test
        fun testCommentTokenTypesAndDocDetection() {
            Assert.assertEquals(ParadoxLocalisationElementTypes.COMMENT, commenter.lineCommentTokenType)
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
            myFixture.configureByText(
                "commenter.test.yml",
                """
                l_simp_chinese:
                 <caret>KEY: "foo"
                """.trimIndent()
            )
            CommentByLineCommentAction().actionPerformedImpl(project, myFixture.editor)
            myFixture.checkResult(
                """
                l_simp_chinese:
                 # KEY: "foo"
                """.trimIndent()
            )
        }

        @Test
        fun testToggleComment_removesComment() {
            myFixture.configureByText(
                "commenter.test.yml",
                """
                l_simp_chinese:
                 <caret># KEY: "foo"
                """.trimIndent()
            )
            CommentByLineCommentAction().actionPerformedImpl(project, myFixture.editor)
            myFixture.checkResult(
                """
                l_simp_chinese:
                 KEY: "foo"
                """.trimIndent()
            )
        }
    }
}
