package icu.windea.pls.script.editor

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * Paradox Script 引号自动补全与跨过测试。
 *
 * 脚本语言允许多行引号字符串，因此不会自动补全成对的双引号，但跨过已存在的右引号仍然生效。
 *
 * @see ParadoxScriptQuoteHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptQuoteHandlerTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    @Test
    fun typeDoubleQuote_beforeClosingQuote_stepsOverClosingQuote() {
        myFixture.configureByText("quote_step.test.txt", """k = "abc<caret>"""")
        myFixture.type('"')
        myFixture.checkResult("""k = "abc"<caret>""")
    }
}
