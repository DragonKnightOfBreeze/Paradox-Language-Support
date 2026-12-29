package icu.windea.pls.lang.inspections.localisation.scope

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
        markRootDirectory("features/inspections_localisation_csv")
        markConfigDirectory("features/inspections_localisation_csv/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectScopeLinkChainInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun withinLimit_noWarning() {
        val chain = List(ParadoxScopeManager.maxScopeLinkSize) { "test_country_scope" }.joinToString(".")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[$chain.GetName]"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun exceedsLimit_reportsWeakWarning() {
        val max = ParadoxScopeManager.maxScopeLinkSize
        val actual = max + 1
        val chain = List(actual) { "test_country_scope" }.joinToString(".")
        val m1 = ChronicleInspectionBundle.message("localisation.incorrectScopeLinkChain.desc.1", max, actual)
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[${weakWarning(m1)}$chain${weakWarningEnd()}.GetName]"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun commandFieldWithoutScopeLink_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[GetName]"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun databaseObjectExpression_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "['civic:my_civic']"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }
}
