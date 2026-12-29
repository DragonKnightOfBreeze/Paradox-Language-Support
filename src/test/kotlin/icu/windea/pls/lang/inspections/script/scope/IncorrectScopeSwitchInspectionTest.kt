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
 * @see IncorrectScopeSwitchInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectScopeSwitchInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: IncorrectScopeSwitchInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        inspection = IncorrectScopeSwitchInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validScopeSwitch_noWarning() {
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
    fun invalidStaticScopeSwitch_reportsWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        myFixture.configureByText("test_events.txt") {
            """
            namespace = test
            country_event = {
                id = test.1
                immediate = {
                    controller = {
                        test_country_effect = yes
                    }
                }
            }
            """.trimIndent()
        }
        val highlights = myFixture.doHighlighting()
        val matched = highlights.find { it.description?.startsWith("Scope switch from scope `controller` is incorrect") == true }
        assertNotNull("Expected IncorrectScopeSwitch warning for `controller` from `country`", matched)
        assertTrue(matched!!.description!!.endsWith("current scope: country)"))
    }

    @Test
    fun systemScopeCheckEnabled_unknownSystemScope_reportsWarning() {
        inspection.optionController.setOption("checkForSystemScopes", true)
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                from = {
                    country_only = yes
                }
            }
            """.trimIndent()
        }
        val expected = ChronicleInspectionBundle.message("script.incorrectScopeSwitch.desc.3", "from")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.description == expected })
    }

    @Test
    fun systemScopeCheckDisabled_unknownSystemScope_noWarning() {
        // 默认 `checkForSystemScopes = false` 时，不应针对未知系统作用域 `from` 报错
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                from = {
                    country_only = yes
                }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }
}
