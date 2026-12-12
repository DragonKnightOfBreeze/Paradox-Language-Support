package icu.windea.pls.cwt.editor

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * CWT 引号自动补全与跨过测试。
 *
 * @see CwtQuoteHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtQuoteHandlerTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    @Test
    fun typeDoubleQuote_insertsClosingQuote() {
        myFixture.configureByText("quote_insert.test.cwt", "k = <caret>")
        myFixture.type('"')
        myFixture.checkResult("""k = "<caret>"""")
    }

    @Test
    fun typeDoubleQuoteBeforeClosingQuote_stepsOverClosingQuote() {
        myFixture.configureByText("quote_step.test.cwt", """k = "abc<caret>"""")
        myFixture.type('"')
        myFixture.checkResult("""k = "abc"<caret>""")
    }
}
