package icu.windea.pls.lang.inspections.script.complexExpression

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
 * @see IncorrectTagsExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectTagsExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectTagsExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validTags_noError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                tags_prop = "tag_a,tag_b"
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun negatedTagInNonCondition_reportsError() {
        val m1 = ChronicleBundle.message("complexExpression.notCondition")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                tags_prop = "${error(m1)}not(tag_a)${errorEnd()}"
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun malformedTags_reportsError() {
        val m1 = ChronicleBundle.message("complexExpression.malformedTagsExpression", "tag_a,???")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                tags_prop = "${error(m1)}tag_a,???${errorEnd()}"
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }
}
