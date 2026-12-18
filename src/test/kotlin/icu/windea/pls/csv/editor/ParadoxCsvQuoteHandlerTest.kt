package icu.windea.pls.csv.editor

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * CSV 引号自动补全与跨过测试。
 *
 * @see ParadoxCsvQuoteHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvQuoteHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun typeDoubleQuote_insertsClosingQuote() {
        myFixture.configureByText(
            "quote_insert.test.csv",
            """
            name;note
            alpha;<caret>
            """.trimIndent(),
        )
        myFixture.type('"')
        myFixture.checkResult(
            """
            name;note
            alpha;"<caret>"
            """.trimIndent(),
        )
    }

    @Test
    fun typeDoubleQuoteBeforeClosingQuote_stepsOverClosingQuote() {
        myFixture.configureByText(
            "quote_step.test.csv",
            """
            name;note
            alpha;"abc<caret>"
            """.trimIndent(),
        )
        myFixture.type('"')
        myFixture.checkResult(
            """
            name;note
            alpha;"abc"<caret>
            """.trimIndent(),
        )
    }
}
