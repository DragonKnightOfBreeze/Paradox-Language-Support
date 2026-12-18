package icu.windea.pls.cwt.editor

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * CWT 回车处理器测试。
 *
 * @see CwtEnterHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtEnterHandlerTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    @Test
    fun enterInsideDocComment_insertsDocCommentPrefix() {
        myFixture.configureByText(
            "enter_doc_comment.test.cwt",
            """
            ### first line<caret>
            k = 1
            """.trimIndent(),
        )
        myFixture.type('\n')
        myFixture.checkResult(
            """
            ### first line
            ### <caret>
            k = 1
            """.trimIndent(),
        )
    }

    @Test
    fun enterInsideMarkdownDocComment_insertsMarkdownDocPrefix() {
        myFixture.configureByText(
            "enter_md_doc_comment.test.cwt",
            """
            #### first line<caret>
            k = 1
            """.trimIndent(),
        )
        myFixture.type('\n')
        myFixture.checkResult(
            """
            #### first line
            #### <caret>
            k = 1
            """.trimIndent(),
        )
    }

    @Test
    fun enterInsideRegularLineComment_doesNotInsertDocPrefix() {
        myFixture.configureByText(
            "enter_line_comment.test.cwt",
            """
            # regular comment<caret>
            """.trimIndent(),
        )
        myFixture.type('\n')
        myFixture.checkResult(
            """
            # regular comment
            <caret>
            """.trimIndent(),
        )
    }
}
