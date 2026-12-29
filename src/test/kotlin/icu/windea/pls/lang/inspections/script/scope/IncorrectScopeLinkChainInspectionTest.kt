package icu.windea.pls.lang.inspections.script.scope

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.lang.util.ParadoxScopeManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IncorrectScopeLinkChainInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectScopeLinkChainInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectScopeLinkChainInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun withinLimit_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                scope_field_prop = root.owner.capital_scope
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun exceedsLimit_reportsWeakWarning() {
        val max = ParadoxScopeManager.maxScopeLinkSize
        val actual = max + 1
        val chain = List(actual) { "root" }.joinToString(".")
        val m1 = ChronicleInspectionBundle.message("script.incorrectScopeLinkChain.desc.1", max, actual)
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                scope_field_prop = ${weakWarning(m1)}$chain${weakWarningEnd()}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun exactlyAtLimit_noWarning() {
        val chain = List(ParadoxScopeManager.maxScopeLinkSize) { "root" }.joinToString(".")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                scope_field_prop = $chain
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun nonScopeProperty_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_mechs/test.txt")
        myFixture.configureByText("test.txt") {
            """
            mech_1 = {
                hp = 10
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }
}
