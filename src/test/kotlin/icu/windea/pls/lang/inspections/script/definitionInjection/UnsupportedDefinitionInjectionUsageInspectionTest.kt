package icu.windea.pls.lang.inspections.script.definitionInjection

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
 * @see UnsupportedDefinitionInjectionUsageInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnsupportedDefinitionInjectionUsageInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: UnsupportedDefinitionInjectionUsageInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Vic3, ParadoxGameType.Stellaris)
        inspection = UnsupportedDefinitionInjectionUsageInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun supportedType_noError() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/01_inject.txt")
        myFixture.configureByText("01_inject.txt") {
            "INJECT:mech_1 = { hp = 100 }"
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unmatchedType_reportsError() {
        val m1 = ChronicleInspectionBundle.message("script.unsupportedDefinitionInjectionUsage.desc.1")
        markFileInfo(ParadoxGameType.Vic3, "common/unknown_types/01_inject.txt")
        myFixture.configureByText("01_inject.txt") {
            "${error(m1)}INJECT:target_1${errorEnd()} = { hp = 100 }"
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun missingTarget_ignoredHere() {
        markFileInfo(ParadoxGameType.Vic3, "common/unknown_types/01_inject.txt")
        myFixture.configureByText("01_inject.txt") {
            "INJECT: = {}"
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unsupportedGameType_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_mechs/01_inject.txt")
        val file = myFixture.configureByText("01_inject.txt", "INJECT:mech_1 = {}")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
