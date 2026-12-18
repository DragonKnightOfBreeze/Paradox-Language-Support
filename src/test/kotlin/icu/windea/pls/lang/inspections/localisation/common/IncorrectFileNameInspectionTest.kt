package icu.windea.pls.lang.inspections.localisation.common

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
 * @see IncorrectFileNameInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectFileNameInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: IncorrectFileNameInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        inspection = IncorrectFileNameInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun matchingFileNameAndLocale_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "value"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun mismatchedFileName_reportsWarningAndAppliesRenameLocaleFix() {
        val m1 = ChronicleInspectionBundle.message("lang.incorrectFileName.desc", "test_l_english.yml", "l_french")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            ${warning(m1)}l_french:${warningEnd()}
             key: "value"
            """.trimIndent()
        }
        myFixture.checkHighlighting()

        val renameFileFixName = ChronicleInspectionBundle.message("lang.incorrectFileName.fix.1.name", "test_l_french.yml")
        val renameLocaleFixName = ChronicleInspectionBundle.message("lang.incorrectFileName.fix.2.name", "l_english")
        assertNotNull(myFixture.getAllQuickFixes().find { it.text == renameFileFixName })
        val renameLocaleFix = myFixture.getAllQuickFixes().find { it.text == renameLocaleFixName }
        assertNotNull(renameLocaleFix)

        myFixture.launchAction(renameLocaleFix!!)
        myFixture.checkResult("l_english:\n key: \"value\"")
    }

    @Test
    fun fileWithoutLocaleSuffix_registersRenameFileFixOnly() {
        val m1 = ChronicleInspectionBundle.message("lang.incorrectFileName.desc", "test.yml", "l_french")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test.yml")
        myFixture.configureByText("test.yml") {
            """
            ${warning(m1)}l_french:${warningEnd()}
             key: "value"
            """.trimIndent()
        }
        myFixture.checkHighlighting()

        val renameFileFixName = ChronicleInspectionBundle.message("lang.incorrectFileName.fix.1.name", "test_l_french.yml")
        assertNotNull(myFixture.getAllQuickFixes().find { it.text == renameFileFixName })
        assertTrue(myFixture.getAllQuickFixes().none { it.familyName == ChronicleInspectionBundle.message("lang.incorrectFileName.fix.2.familyName") })
    }

    @Test
    fun ignoredFilePaths_skipped() {
        inspection.ignoredFilePaths = "**/languages.yml;localisation/ignored/**"
        markFileInfo(ParadoxGameType.Stellaris, "localisation/ignored/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_french:
             key: "value"
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun syncedLocalisationFile_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation_synced/test.yml")
        val file = myFixture.configureByText("test.yml", "l_default:\n key: \"value\"")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
