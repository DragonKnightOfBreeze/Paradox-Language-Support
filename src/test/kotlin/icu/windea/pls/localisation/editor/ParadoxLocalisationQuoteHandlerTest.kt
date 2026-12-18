package icu.windea.pls.localisation.editor

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 本地化引号自动补全与跨过测试。
 *
 * @see ParadoxLocalisationQuoteHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationQuoteHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun typeDoubleQuote_insertsClosingQuote() {
        myFixture.configureByText(
            "quote_insert_l_english.test.yml",
            """
            l_english:
             k1:0 <caret>
            """.trimIndent(),
        )
        myFixture.type('"')
        myFixture.checkResult(
            """
            l_english:
             k1:0 "<caret>"
            """.trimIndent(),
        )
    }

    @Test
    fun typeDoubleQuoteBeforeClosingQuote_stepsOverClosingQuote() {
        myFixture.configureByText(
            "quote_step_l_english.test.yml",
            """
            l_english:
             k1:0 "abc<caret>"
            """.trimIndent(),
        )
        myFixture.type('"')
        myFixture.checkResult(
            """
            l_english:
             k1:0 "abc"<caret>
            """.trimIndent(),
        )
    }
}
