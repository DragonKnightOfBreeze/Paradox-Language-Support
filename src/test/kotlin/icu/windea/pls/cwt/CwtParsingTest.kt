package icu.windea.pls.cwt

import com.intellij.testFramework.ParsingTestCase
import com.intellij.testFramework.TestDataPath
import icu.windea.pls.cwt.parser.CwtParserUtil
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtParserDefinition
 * @see CwtParserUtil
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtParsingTest : ParsingTestCase("cwt/syntax", "test.cwt", CwtParserDefinition()) {
    override fun getTestDataPath() = "src/test/testData"

    override fun includeRanges() = true

    @Test
    fun example() = doTest(true)
    @Test
    fun escapes() = doTest(true)
    @Test
    fun property_separators() = doTest(true)
    @Test
    fun mixed_members() = doTest(true)
    @Test
    fun template_expression() = doTest(true)
    @Test
    fun option_comment_nested_eof() = doTest(true)
    @Test
    fun option_comments() = doTest(true)
    @Test
    fun option_value() = doTest(true)
    @Test
    fun option_value_on_value() = doTest(true)
    @Test
    fun nested() = doTest(true)
    @Test
    fun snippet_alias() = doTest(true)
    @Test
    fun snippet_triggers_has_flag() = doTest(true)

    @Test
    fun construct_boolean_literals() = doTest(true)
    @Test
    fun construct_number_literals() = doTest(true)
    @Test
    fun construct_options() = doTest(true)
    @Test
    fun construct_properties() = doTest(true)
    @Test
    fun construct_values() = doTest(true)

    @Test
    fun edge_empty() = doTest(true)
    @Test
    fun edge_only_comments() = doTest(true)
    @Test
    fun edge_one_comment() = doTest(true)
    @Test
    fun edge_one_option_comment() = doTest(true)
    @Test
    fun edge_one_doc_comment() = doTest(true)
    @Test
    fun edge_md_doc_comment() = doTest(true)
    @Test
    fun edge_one_property() = doTest(true)
    @Test
    fun edge_one_value() = doTest(true)
    @Test
    fun edge_one_block() = doTest(true)
    @Test
    fun edge_one_empty_block() = doTest(true)
    @Test
    fun edge_one_comment_and_one_member() = doTest(true)

    @Test
    fun error_missing_option_value() = doTest(true)
    @Test
    fun error_missing_property_value() = doTest(true)
    @Test
    fun error_unclosed_quotes() = doTest(true)
    @Test
    fun error_unclosed_braces() = doTest(true)
    @Test
    fun error_unclosed_braces_eof() = doTest(true)
}
