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
 * @see IncorrectDynamicValueExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectDynamicValueExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectDynamicValueExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validDynamicValue_noError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                dynamic_value_prop = "my_flag@root"
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedScopeInDynamicValue_reportsError() {
        val m1 = ChronicleBundle.message("complexExpression.unresolvedScopeLink", "unknown_scope")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                dynamic_value_prop = "my_flag@root.${error(m1)}unknown_scope${errorEnd()}"
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun malformedDynamicValue_reportsError() {
        val m1 = ChronicleBundle.message("complexExpression.malformedDynamicValueExpression", "my_flag@")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                dynamic_value_prop = "${error(m1)}my_flag@${errorEnd()}"
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }
}
