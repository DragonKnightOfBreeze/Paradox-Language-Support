package icu.windea.pls.lang.inspections.localisation.scope

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IncorrectScopeSwitchInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectScopeSwitchInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        markConfigDirectory("features/inspections_localisation_csv/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectScopeSwitchInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validScopeSwitch_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[test_fleet_scope.test_fleet_only_scope.GetName]"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun invalidScopeSwitch_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("localisation.incorrectScopeSwitch.desc.1", "test_fleet_only_scope", "fleet", "country")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[test_country_scope.${warning(m1)}test_fleet_only_scope${warningEnd()}.GetName]"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun chainedAnyInputScopeSwitch_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[test_country_scope.test_fleet_scope.test_fleet_only_scope.GetName]"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun chainedScopeSwitch_reportsPreSwitchScopeFromPreviousStep() {
        val m1 = ChronicleInspectionBundle.message("localisation.incorrectScopeSwitch.desc.1", "test_fleet_only_scope", "fleet", "country")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[test_fleet_scope.test_country_scope.${warning(m1)}test_fleet_only_scope${warningEnd()}.GetName]"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun singleScopeLinkWithInitialAnyScope_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[test_fleet_only_scope.GetFleetStatus]"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }
}
