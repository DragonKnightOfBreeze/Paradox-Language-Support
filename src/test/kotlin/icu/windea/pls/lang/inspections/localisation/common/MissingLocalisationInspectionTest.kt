package icu.windea.pls.lang.inspections.localisation.common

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

    private lateinit var inspection: MissingLocalisationInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        inspection = MissingLocalisationInspection().apply {
            checkForPreferredLocale = false
            checkForSpecificLocales = true
            locales = "l_simp_chinese"
        }
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun allLocalesPresent_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/test_l_simp_chinese.yml")
        myFixture.configureByText("test_l_simp_chinese.yml", "l_simp_chinese:\n KEY_1: \"文本\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n KEY_1: \"Text\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun missingSpecificLocale_reportsWeakWarningAndRegistersFixes() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/test_l_simp_chinese.yml")
        myFixture.configureByText("test_l_simp_chinese.yml", "l_simp_chinese:\n KEY_1: \"文本\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val m1 = ChronicleInspectionBundle.message("localisation.missingLocalisation.desc.1", "l_simp_chinese", "KEY_2")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             KEY_1: "Text"
             ${weakWarning(m1)}KEY_2${weakWarningEnd()}: "Missing in Chinese"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()

        val fix1 = ChronicleInspectionBundle.message("fix.generateLocalisations.name.5", "KEY_2")
        val fix2 = ChronicleInspectionBundle.message("fix.generateLocalisationsInFile.name", "test_l_english.yml")
        val fixNames = myFixture.getAllQuickFixes().map { it.text }
        assertTrue(fix1 in fixNames)
        assertTrue(fix2 in fixNames)
    }

    @Test
    fun ignoredFileName_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/languages.yml")
        val file = myFixture.configureByText("languages.yml", "l_english:\n KEY_1: \"Text\"")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
