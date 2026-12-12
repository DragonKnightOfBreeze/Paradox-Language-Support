package icu.windea.pls.lang.highlighting

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import icu.windea.pls.csv.highlighting.ParadoxCsvHighlighterColors as Colors

/**
 * @see ParadoxCsvSemanticHighlightingAnnotator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvSemanticHighlightingAnnotatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/highlighting")
        markConfigDirectory("features/highlighting/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun annotate_csvColumns_skipsHeaderAndHighlightsSemanticColumnTypes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/items.txt")
        myFixture.configureByText(
            "items.txt",
            """
            item_one = {
                item_name = "Item One"
            }
            """.trimIndent(),
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/enums.txt")
        myFixture.configureByText(
            "enums.txt",
            """
            custom_val = {}
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/table.csv")
        myFixture.configureByText("table.csv") {
            """
            ${info(Colors.HEADER)}id${infoEnd()};${info(Colors.HEADER)}item${infoEnd()};${info(Colors.HEADER)}kind${infoEnd()};${info(Colors.HEADER)}complex_val${infoEnd()}
            row_1;${info(Colors.DEFINITION_REFERENCE)}item_one${infoEnd()};${info(Colors.ENUM_VALUE)}alpha${infoEnd()};${info(Colors.COMPLEX_ENUM_VALUE)}custom_val${infoEnd()}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting(false, true, false)
    }
}
