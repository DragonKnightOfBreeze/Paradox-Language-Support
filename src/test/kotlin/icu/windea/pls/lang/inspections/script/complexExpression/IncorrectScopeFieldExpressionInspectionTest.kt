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
 * @see IncorrectScopeFieldExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectScopeFieldExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectScopeFieldExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validScopeField_noError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                scope_field_prop = root.owner
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedScopeLink_reportsError() {
        val m1 = ChronicleBundle.message("complexExpression.unresolvedScopeLink", "unknown_scope")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                scope_field_prop = root.${error(m1)}unknown_scope${errorEnd()}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun malformedScopeField_reportsError() {
        val m1 = ChronicleBundle.message("complexExpression.malformedScopeFieldExpression", "root.")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                scope_field_prop = ${error(m1)}root.${errorEnd()}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }
}
