package icu.windea.pls.csv.annotator

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see icu.windea.pls.csv.codeInsight.ParadoxCsvSyntaxAnnotator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvSyntaxAnnotatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region MissingQuotes

    @Test
    fun testMissingQuotes_valid_noErrors() {
        myFixture.configureByText("annotator_missing_quotes.test.csv") {
            """
            name;status
            "value";yes
            value;yes
            # comment
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun testMissingQuotes_valid_noFixesAtOpeningQuote() {
        assertNoQuoteFixesAtCaret(
            """
            name;status
            <caret>"value";yes
            # comment
            """.trimIndent(),
        )
    }

    @Test
    fun testMissingQuotes_valid_noFixesAfterClosingQuote() {
        assertNoQuoteFixesAtCaret(
            """
            name;status
            "value"<caret>;yes
            # comment
            """.trimIndent(),
        )
    }

    @Test
    fun testMissingQuotes_valid_noFixesAtUnquotedColumnStart() {
        assertNoQuoteFixesAtCaret(
            """
            name;status
            <caret>value;yes
            # comment
            """.trimIndent(),
        )
    }

    @Test
    fun testMissingQuotes_valid_noFixesAtUnquotedColumnEnd() {
        assertNoQuoteFixesAtCaret(
            """
            name;status
            value<caret>;yes
            # comment
            """.trimIndent(),
        )
    }

    @Test
    fun testMissingQuotes_opening_errors() {
        // for missing closing quotes, not available at middle, but available at end
        myFixture.configureByText("annotator_missing_quotes.test.csv") {
            val m = ChronicleBundle.message("annotator.missing.opening.quote.message")
            """
            name;status
            ${error(m)}${errorEnd()}value";yes
            # comment
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun testMissingQuotes_closing_errors() {
        // NOTE 3.0.2 `# comment` here is required, or the eof error will be ignored
        // for missing closing quotes, not available at middle, but available at end
        myFixture.configureByText("annotator_missing_quotes.test.csv") {
            val m = ChronicleBundle.message("annotator.missing.closing.quote.message")
            """
            name;status
            "value;yes${error(m)}${errorEnd()}
            # comment
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun testMissingQuotes_opening_fixes() {
        assertQuoteFix(
            fixKey = "annotator.missing.opening.quote.fix",
            before = """
            name;status
            <caret>value";yes
            # comment
            """.trimIndent(),
            after = """
            name;status
            "value";yes
            # comment
            """.trimIndent(),
        )
    }

    @Test
    fun testMissingQuotes_closingFix_inMiddleOfRow() {
        // NOTE 3.0.2 `# comment` here is required, or the eof error will be ignored
        assertQuoteFix(
            fixKey = "annotator.missing.closing.quote.fix",
            before = """
            name;status
            "value<caret>;yes
            # comment
            """.trimIndent(),
            after = """
            name;status
            "value;yes"
            # comment
            """.trimIndent(),
        )
    }

    @Test
    fun testMissingQuotes_closingFix_atEndOfRow() {
        // NOTE 3.0.2 `# comment` here is required, or the eof error will be ignored
        assertQuoteFix(
            fixKey = "annotator.missing.closing.quote.fix",
            before = """
            name;status
            "value;yes<caret>
            # comment
            """.trimIndent(),
            after = """
            name;status
            "value;yes"
            # comment
            """.trimIndent(),
        )
    }

    // endregion

    private fun assertNoQuoteFixesAtCaret(text: String) {
        myFixture.configureByText("annotator_missing_quotes.test.csv", text)
        val available = myFixture.availableIntentions
        assertFalse(available.any { it.text == ChronicleBundle.message("annotator.missing.opening.quote.fix") })
        assertFalse(available.any { it.text == ChronicleBundle.message("annotator.missing.closing.quote.fix") })
    }

    private fun assertQuoteFix(fixKey: String, before: String, after: String) {
        myFixture.configureByText("annotator_missing_quotes.test.csv", before)
        val intention = myFixture.findSingleIntention(ChronicleBundle.message(fixKey))
        myFixture.launchAction(intention)
        myFixture.checkResult(after)
    }
}
