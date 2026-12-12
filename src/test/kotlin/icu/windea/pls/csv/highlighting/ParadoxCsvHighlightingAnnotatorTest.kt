package icu.windea.pls.csv.highlighting

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import icu.windea.pls.csv.highlighting.ParadoxCsvHighlighterColors as Colors

/**
 * CSV 语法高亮注解器测试。
 *
 * @see ParadoxCsvHighlightingAnnotator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvHighlightingAnnotatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun annotateHeaderColumns_highlightsHeaderCells() {
        myFixture.configureByText("csv_header_highlight.test.csv") {
            """
            ${info(Colors.HEADER)}name${infoEnd()};${info(Colors.HEADER)}flag${infoEnd()};${info(Colors.HEADER)}count${infoEnd()}
            foo;bar;baz
            """.trimIndent()
        }
        myFixture.checkHighlighting(false, true, false)
    }

    @Test
    fun annotateRowColumns_highlightsBooleanAndNumberCells() {
        myFixture.configureByText("csv_row_highlight.test.csv") {
            """
            ${info(Colors.HEADER)}name${infoEnd()};${info(Colors.HEADER)}flag${infoEnd()};${info(Colors.HEADER)}count${infoEnd()};${info(Colors.HEADER)}ratio${infoEnd()}
            alpha;${info(Colors.KEYWORD)}yes${infoEnd()};${info(Colors.NUMBER)}42${infoEnd()};${info(Colors.NUMBER)}3.14${infoEnd()}
            beta;${info(Colors.KEYWORD)}no${infoEnd()};;plain_text
            """.trimIndent()
        }
        myFixture.checkHighlighting(false, true, false)
    }
}
