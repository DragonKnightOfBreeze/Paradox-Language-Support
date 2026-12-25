package icu.windea.pls.lang.inspections.script.scope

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
 * @see IncorrectScopeInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectScopeInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectScopeInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun matchingScope_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        myFixture.configureByText("test_events.txt") {
            """
            namespace = test
            country_event = {
                id = test.1
                immediate = {
                    test_country_effect = yes
                }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun mismatchedPropertyScope_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("script.incorrectScope.desc.1", "test_fleet_effect", "fleet", "country")
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        myFixture.configureByText("test_events.txt") {
            """
            namespace = test
            country_event = {
                id = test.1
                immediate = {
                    ${warning(m1)}test_fleet_effect${warningEnd()} = yes
                }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun validChainedScopeSwitch_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                capital_scope = {
                    owner = {
                        country_only = yes
                    }
                }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun nonScopeAwareDefinitionType_noWarning() {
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
