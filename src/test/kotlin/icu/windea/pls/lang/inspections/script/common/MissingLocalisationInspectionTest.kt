package icu.windea.pls.lang.inspections.script.common

import com.intellij.testFramework.IndexingTestUtil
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
 * @see MissingLocalisationInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class MissingLocalisationInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight")
        markConfigDirectory("features/codeInsight/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun enableInspection(configure: MissingLocalisationInspection.() -> Unit) {
        val inspection = MissingLocalisationInspection().apply {
            checkForPreferredLocale = false
            checkForSpecificLocales = true
            locales = "l_english"
            configure()
        }
        myFixture.enableInspections(inspection)
    }

    // region Definition and Modifier Checks

    @Test
    fun checkPrimaryForDefinitions_disabled_doesNotReportPrimary() {
        enableInspection {
            checkForDefinitions = true
            checkPrimaryForDefinitions = false
            checkOptionalForDefinitions = false
            checkForModifiers = false
        }

        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_a = {}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkPrimaryForDefinitions_enabled_reportsMissingPrimary() {
        enableInspection {
            checkForDefinitions = true
            checkPrimaryForDefinitions = true
            checkOptionalForDefinitions = false
            checkForModifiers = false
        }

        val m1 = ChronicleInspectionBundle.message("script.missingLocalisation.desc.1", "l_english", "item_a")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            ${weakWarning(m1)}item_a${weakWarningEnd()} = {}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkForModifiers_enabled_reportsMissingModifierName() {
        enableInspection {
            checkForDefinitions = false
            checkForModifiers = true
            checkModifierNames = true
            checkModifierDescriptions = false
        }

        val m1 = ChronicleInspectionBundle.message("script.missingLocalisation.desc.1", "l_english", "mod_pop_happiness")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_a = {
                mod_ref = ${weakWarning(m1)}pop_happiness${weakWarningEnd()}
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkForModifiers_presentModifierLocalisation_noWarning() {
        enableInspection {
            checkForDefinitions = false
            checkForModifiers = true
            checkModifierNames = true
            checkModifierDescriptions = true
        }

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            "l_english:\n mod_pop_happiness:0 \"Pop Happiness\"\n mod_pop_happiness_desc:0 \"Desc\"",
        )

        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_a = {
                mod_ref = pop_happiness
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkForModifiers_doesNotMisreportNormalLocalisationReference() {
        enableInspection {
            checkForDefinitions = false
            checkForModifiers = true
            checkModifierNames = true
            checkModifierDescriptions = true
        }

        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_a = {
                title = MISSING_TITLE
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // endregion
}
