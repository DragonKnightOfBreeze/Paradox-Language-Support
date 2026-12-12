package icu.windea.pls.lang.inspections.script.complexExpression

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IncorrectNameFormatExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectNameFormatExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectNameFormatExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validNameFormat_noError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/random_names/00_parts.txt")
        myFixture.configureByText("00_parts.txt") {
            """
            empire_name_parts_list = {
                key = "my_parts"
                parts = { "Alpha" = 1 }
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                name_format_prop = "{<my_parts>}"
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedNamePartsList_reportsError() {
        val m1 = ChronicleBundle.message("complexExpression.unresolvedNamePartsList", "missing_parts", "empire_name_parts_list")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                name_format_prop = "{<${error(m1)}missing_parts${errorEnd()}>}"
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun malformedNameFormat_reportsError() {
        val mParts = ChronicleBundle.message("complexExpression.unresolvedNamePartsList", "my_parts", "empire_name_parts_list")
        val m1 = ChronicleBundle.message("complexExpression.malformedNameFormatExpression", "{<my_parts>")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                name_format_prop = "${error(m1)}{<${error(mParts)}my_parts${errorEnd()}>${errorEnd()}"
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
