package icu.windea.pls.lang.codeInsight.markers

import com.intellij.codeInsight.daemon.LineMarkerInfo
import com.intellij.codeInsight.daemon.RelatedItemLineMarkerInfo
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.lang.codeInsight.markers.localisation.ParadoxLocalisationLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.localisation.ParadoxLocalisationRelatedDefinitionsLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.localisation.ParadoxLocalisationRelatedScriptedVariablesLineMarkerProvider
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationLineMarkerProvider
 * @see ParadoxLocalisationRelatedDefinitionsLineMarkerProvider
 * @see ParadoxLocalisationRelatedScriptedVariablesLineMarkerProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationLineMarkerProvidersTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_markers")
        markConfigDirectory("features/codeInsight_markers/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun localisationMarkers_collectsLocalisationRelatedDefinitionsAndRelatedScriptedVariables() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "shared_name = { hp = 10 }")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@shared_name = 42")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText(
            "00_test_l_english.yml",
            """
            l_english:
             <caret>shared_name: "Shared Text"
             only_loc: "Only Localisation"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val caretGutters = myFixture.findGuttersAtCaret()
        val icons = caretGutters.map { it.icon }
        assertTrue(ChronicleIcons.Gutter.Localisation in icons)
        assertTrue(ChronicleIcons.Gutter.RelatedDefinitions in icons)
        assertTrue(ChronicleIcons.Gutter.RelatedScriptedVariables in icons)

        val locGutter = caretGutters.first { it.icon == ChronicleIcons.Gutter.Localisation }
        assertTrue(locGutter.tooltipText!!.contains("shared_name"))
        val locInfo = (locGutter as LineMarkerInfo.LineMarkerGutterIconRenderer<*>).lineMarkerInfo as RelatedItemLineMarkerInfo<*>
        assertTrue(locInfo.createGotoRelatedItems().any { it is ParadoxGotoRelatedItem })

        val defGutter = caretGutters.first { it.icon == ChronicleIcons.Gutter.RelatedDefinitions }
        assertTrue(defGutter.tooltipText!!.contains("shared_name: test_item"))
        val defInfo = (defGutter as LineMarkerInfo.LineMarkerGutterIconRenderer<*>).lineMarkerInfo as RelatedItemLineMarkerInfo<*>
        assertEquals(1, defInfo.createGotoRelatedItems().size)

        val svGutter = caretGutters.first { it.icon == ChronicleIcons.Gutter.RelatedScriptedVariables }
        assertTrue(svGutter.tooltipText!!.contains("@shared_name"))
        val svInfo = (svGutter as LineMarkerInfo.LineMarkerGutterIconRenderer<*>).lineMarkerInfo as RelatedItemLineMarkerInfo<*>
        assertEquals(1, svInfo.createGotoRelatedItems().size)

        val allGutters = myFixture.findAllGutters()
        val onlyLocGutters = allGutters.filter { it.tooltipText?.contains("only_loc") == true }
        assertEquals(1, onlyLocGutters.size)
        assertEquals(ChronicleIcons.Gutter.Localisation, onlyLocGutters.single().icon)
    }
}
