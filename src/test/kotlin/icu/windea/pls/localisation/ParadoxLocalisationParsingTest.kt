package icu.windea.pls.localisation

import com.intellij.testFramework.ParsingTestCase
import com.intellij.testFramework.TestDataPath
import icu.windea.pls.localisation.parser.ParadoxLocalisationParserUtil
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationParserDefinition
 * @see ParadoxLocalisationParserUtil
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationParsingTest : ParsingTestCase("localisation/syntax", "test.yml", ParadoxLocalisationParserDefinition()), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    override fun includeRanges() = true

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun example() = doTest(true)
    @Test
    fun escapes() = doTest(true)
    @Test
    fun with_or_without_number() = doTest(true)
    @Test
    fun combined() = doTest(true)
    @Test
    fun header_as_key() = doTest(true)
    @Test
    fun value_trailing_comment() = doTest(true)
    @Test
    fun value_multi_quotes_trailing_comment() = doTest(true)
    @Test
    fun multiple_headers() = doTest(true)
    @Test
    fun header_with_trailing_spaces() = doTest(true)

    @Test
    fun construct_icons() = doTest(true)
    @Test
    fun construct_commands() = doTest(true)
    @Test
    fun construct_concept_commands_vic3() = doTest(true)
    @Test
    fun construct_concept_commands_stellaris() = doTest(true)
    @Test
    fun construct_text_icons_vic3() = doTest(true)
    @Test
    fun construct_text_icons_stellaris() = doTest(true)
    @Test
    fun construct_text_formats_vic3() = doTest(true)
    @Test
    fun construct_text_formats_stellaris() = doTest(true)
    @Test
    fun construct_tag_sensitive_text() = doTest(true)
    // TODO 3.1.0+ constructs involves grammatical syntax

    @Test
    fun edge_empty() = doTest(true)
    @Test
    fun edge_only_comments() = doTest(true)
    @Test
    fun edge_only_header() = doTest(true)
    @Test
    fun edge_only_header_eof() = doTest(true)
    @Test
    fun edge_only_properties() = doTest(true)
    @Test
    fun edge_only_properties_eof() = doTest(true)
    @Test
    fun edge_one_comment() = doTest(true)
    @Test
    fun edge_chars_of_properties() = doTest(true)
    @Test
    fun edge_chars_of_scripted_variable_references() = doTest(true)
    @Test
    fun edge_chars_of_parameters() = doTest(true)
    @Test
    fun edge_dangling_markers() = doTest(true)
    @Test
    fun edge_fallback_markers() = doTest(true)

    @Test
    fun error_unclosed_quotes() = doTest(true)
    @Test
    fun error_incomplete_property_lines() = doTest(true)
}
