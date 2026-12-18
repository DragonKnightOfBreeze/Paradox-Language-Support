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
 * @see UnresolvedTextFormatInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnresolvedTextFormatInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: UnresolvedTextFormatInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        markConfigDirectory("features/inspections_localisation_csv/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Vic3, ParadoxGameType.Stellaris)
        inspection = UnresolvedTextFormatInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun resolvedTextFormat_noWarning() {
        markFileInfo(ParadoxGameType.Vic3, "gui/00_text_formats.gui")
        myFixture.configureByText(
            "00_text_formats.gui",
            """
            textformatting = {
                format = {
                    name = "known_fmt"
                    format = "color:yellow"
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "#known_fmt Formatted#!"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun defaultIgnoredTextFormat_noWarning() {
        markFileInfo(ParadoxGameType.Vic3, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "#bold Bold Text#!"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedTextFormat_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("localisation.unresolvedTextFormat.desc", "missing_fmt")
        markFileInfo(ParadoxGameType.Vic3, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "#${error(m1)}missing_fmt${errorEnd()} Unknown Format#!"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun ignoreByConfigs_skippedWhenExtendedDefinitionExists() {
        inspection.ignoreByConfigs = true
        markFileInfo(ParadoxGameType.Vic3, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "#extended_format Extended#!"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun stellarisFile_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        val file = myFixture.configureByText("test_l_english.yml", "l_english:\n key: \"#missing_fmt Text#!\"")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
