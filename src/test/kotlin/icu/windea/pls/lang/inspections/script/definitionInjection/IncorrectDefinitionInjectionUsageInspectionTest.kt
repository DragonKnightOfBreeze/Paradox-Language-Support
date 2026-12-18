package icu.windea.pls.lang.inspections.script.definitionInjection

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
 * @see IncorrectDefinitionInjectionUsageInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectDefinitionInjectionUsageInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: IncorrectDefinitionInjectionUsageInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Vic3)
        inspection = IncorrectDefinitionInjectionUsageInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun existingTarget_noError() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/00_mechs.txt")
        myFixture.configureByText("00_mechs.txt", "mech_alpha = { hp = 50 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/01_inject.txt")
        myFixture.configureByText("01_inject.txt", "INJECT:mech_alpha = { hp = 100 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun missingTargetName_reportsError() {
        val m1 = ChronicleInspectionBundle.message("script.incorrectDefinitionInjectionUsage.desc.1")
        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/01_inject.txt")
        myFixture.configureByText("01_inject.txt") {
            "${error(m1)}INJECT:${errorEnd()} = { hp = 100 }"
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun strictModeMissingTarget_reportsError() {
        val m2 = ChronicleInspectionBundle.message("script.incorrectDefinitionInjectionUsage.desc.2", "missing_mech", "test_mech")
        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/01_inject.txt")
        myFixture.configureByText("01_inject.txt") {
            "${error(m2)}INJECT:missing_mech${errorEnd()} = { hp = 100 }"
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun lenientModeMissingTarget_disabledByDefault_noError() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/01_inject.txt")
        myFixture.configureByText("01_inject.txt", "TRY_INJECT:missing_mech = { hp = 100 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun lenientModeMissingTarget_whenEnabled_reportsWeakerWarning() {
        inspection.optionController.setOption("checkForLenientModes", true)
        val m3 = ChronicleInspectionBundle.message("script.incorrectDefinitionInjectionUsage.desc.3", "missing_mech", "test_mech")
        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/01_inject.txt")
        myFixture.configureByText("01_inject.txt") {
            "${weakWarning(m3)}TRY_INJECT:missing_mech${weakWarningEnd()} = { hp = 100 }"
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
