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
 * @see MultipleLocalesInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class MultipleLocalesInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: MultipleLocalesInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        inspection = MultipleLocalesInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun singleLocale_noWarning() {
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
    fun multipleLocales_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("localisation.multipleLocales.desc")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            ${warning(m1)}l_english:
             key1: "value1"
            l_french:
             key2: "value2"${warningEnd()}
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun ignoredFileName_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/languages.yml")
        val file = myFixture.configureByText("languages.yml", "l_english:\n key1: \"v1\"\nl_french:\n key2: \"v2\"")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
