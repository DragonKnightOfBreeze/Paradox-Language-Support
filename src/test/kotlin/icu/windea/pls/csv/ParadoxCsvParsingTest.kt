package icu.windea.pls.csv

import com.intellij.testFramework.ParsingTestCase
import com.intellij.testFramework.TestDataPath
import icu.windea.pls.csv.parser.ParadoxCsvParserUtil
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxCsvParserDefinition
 * @see ParadoxCsvParserUtil
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvParsingTest : ParsingTestCase("csv/syntax", "test.csv", ParadoxCsvParserDefinition()), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    override fun includeRanges() = true

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun example() = doTest(true)
    @Test
    fun empty_columns() = doTest(true)
    @Test
    fun header_and_rows() = doTest(true)
    @Test
    fun header_only() = doTest(true)
    @Test
    fun header_and_rows_crlf() = doTest(true)
    @Test
    fun header_trailing_separator() = doTest(true)
    @Test
    fun quoted() = doTest(true)
    @Test
    fun quoted_with_newline() = doTest(true)
    @Test
    fun quoted_escapes() = doTest(true)

    @Test
    fun edge_empty() = doTest(true)
    @Test
    fun edge_only_comments() = doTest(true)

    @Test
    fun error_unclosed_quotes() = doTest(true)
}
