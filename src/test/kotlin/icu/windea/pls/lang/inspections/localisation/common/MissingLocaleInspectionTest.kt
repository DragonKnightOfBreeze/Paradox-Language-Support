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
 * @see MissingLocaleInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class MissingLocaleInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: MissingLocaleInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        inspection = MissingLocaleInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun presentLocale_noWarning() {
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
    fun missingLocale_reportsError() {
        val m1 = ChronicleInspectionBundle.message("localisation.missingLocale.desc")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            ${error(m1)}key: "value"${errorEnd()}
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun ignoredFileName_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/languages.yml")
        val file = myFixture.configureByText("languages.yml", "key: \"value\"")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
