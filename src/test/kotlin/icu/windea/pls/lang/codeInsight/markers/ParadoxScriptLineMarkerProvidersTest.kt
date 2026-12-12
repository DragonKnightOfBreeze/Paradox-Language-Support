package icu.windea.pls.lang.codeInsight.markers

import com.intellij.codeInsight.daemon.LineMarkerInfo
import com.intellij.codeInsight.daemon.RelatedItemLineMarkerInfo
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxDefineVariableLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxDefinitionInjectionTargetsLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxDefinitionInjectionsLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxDefinitionLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxDefinitionRelatedImagesLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxDefinitionRelatedInjectionsLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxDefinitionRelatedLocalisationsLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxInlineScriptsLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxScriptedVariableLineMarkerProvider
import icu.windea.pls.lang.codeInsight.markers.script.ParadoxScriptedVariableRelatedLocalisationsLineMarkerProvider
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionLineMarkerProvider
 * @see ParadoxDefinitionRelatedLocalisationsLineMarkerProvider
 * @see ParadoxDefinitionRelatedImagesLineMarkerProvider
 * @see ParadoxDefinitionRelatedInjectionsLineMarkerProvider
 * @see ParadoxDefineVariableLineMarkerProvider
 * @see ParadoxDefinitionInjectionsLineMarkerProvider
 * @see ParadoxDefinitionInjectionTargetsLineMarkerProvider
 * @see ParadoxInlineScriptsLineMarkerProvider
 * @see ParadoxScriptedVariableLineMarkerProvider
 * @see ParadoxScriptedVariableRelatedLocalisationsLineMarkerProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptLineMarkerProvidersTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_markers")
        markConfigDirectory("features/codeInsight_markers/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region ScriptedVariable & DefineVariable

    @Test
    fun scriptedVariableMarkers_collectsVariableAndRelatedLocalisationMarkers() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_vars_l_english.yml")
        myFixture.configureByText("00_vars_l_english.yml", "l_english:\n my_var: \"Variable Label\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@<caret>my_var = 10")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val gutters = myFixture.findGuttersAtCaret()
        assertTrue(gutters.any { it.icon == ChronicleIcons.Gutter.ScriptedVariable && it.tooltipText!!.contains("@my_var") })
        assertTrue(gutters.any { it.icon == ChronicleIcons.Gutter.RelatedLocalisations && it.tooltipText!!.contains("my_var") })
    }

    @Test
    fun defineVariableMarker_collectsDefineVariableGutter() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText(
            "00_defines.txt",
            """
            NTest = {
                <caret>MAX_VALUE = 100
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val gutters = myFixture.findGuttersAtCaret()
        val defineGutter = gutters.find { it.icon == ChronicleIcons.Gutter.DefineVariable }
        assertNotNull(defineGutter)
        assertTrue(defineGutter!!.tooltipText!!.contains("NTest.MAX_VALUE"))
    }

    // endregion

    // region Definition & Related Items

    @Test
    fun definitionMarkers_collectsDefinitionRelatedLocalisationsAndRelatedImages() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_items_l_english.yml")
        myFixture.configureByText("00_items_l_english.yml", "l_english:\n my_item: \"My Item\"")
        myFixture.copyFileToProject("images/mod_unknown.dds", "gfx/test/my_item.dds")
            .injectFileInfo(ParadoxGameType.Stellaris, "gfx/test/my_item.dds")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "<caret>my_item = { hp = 5 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val gutters = myFixture.findGuttersAtCaret()
        val icons = gutters.map { it.icon }
        assertTrue(ChronicleIcons.Gutter.Definition in icons)
        assertTrue(ChronicleIcons.Gutter.RelatedLocalisations in icons)
        assertTrue(ChronicleIcons.Gutter.RelatedImages in icons)

        val defGutter = gutters.first { it.icon == ChronicleIcons.Gutter.Definition }
        assertTrue(defGutter.tooltipText!!.contains("my_item"))
        val locGutter = gutters.first { it.icon == ChronicleIcons.Gutter.RelatedLocalisations }
        assertTrue(locGutter.tooltipText!!.contains("name = my_item"))
        val imgGutter = gutters.first { it.icon == ChronicleIcons.Gutter.RelatedImages }
        assertTrue(imgGutter.tooltipText!!.contains("gfx/test/my_item.dds"))
    }

    // endregion

    // region Definition Injections & Inline Scripts

    @Test
    fun definitionInjectionMarkers_collectsTargetRelatedInjectionsAndInjectionNavigation() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_items/00_items.txt")
        val defFile = myFixture.configureByText("00_items.txt", "<caret>target_item = { hp = 5 }")
        markFileInfo(ParadoxGameType.Vic3, "common/test_items/01_inject.txt")
        myFixture.configureByText("01_inject.txt", "INJECT:target_item = { hp = 10 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        // Check injection gutters on injection declaration
        val injectGutters = myFixture.findAllGutters()
        assertTrue(injectGutters.any { it.icon == ChronicleIcons.Gutter.DefinitionInjections && it.tooltipText!!.contains("target_item") })
        assertTrue(injectGutters.any { it.icon == ChronicleIcons.Gutter.DefinitionInjectionTargets && it.tooltipText!!.contains("target_item") })
        val targetInfo = injectGutters
            .first { it.icon == ChronicleIcons.Gutter.DefinitionInjectionTargets }
            .let { (it as LineMarkerInfo.LineMarkerGutterIconRenderer<*>).lineMarkerInfo as RelatedItemLineMarkerInfo<*> }
        assertEquals(1, targetInfo.createGotoRelatedItems().size)

        // Check related injections gutter on target definition
        myFixture.openFileInEditor(defFile.virtualFile)
        val defGutters = myFixture.findGuttersAtCaret()
        assertTrue(defGutters.any { it.icon == ChronicleIcons.Gutter.RelatedDefinitionInjections && it.tooltipText!!.contains("target_item") })
    }

    @Test
    fun inlineScriptsMarker_collectsInlineScriptGutter() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test/my_inline.txt")
        myFixture.configureByText("my_inline.txt", "hp = 20")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText(
            "00_items.txt",
            """
            my_item = {
                <caret>inline_script = test/my_inline
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val gutters = myFixture.findGuttersAtCaret()
        val inlineGutter = gutters.find { it.icon == ChronicleIcons.Gutter.InlineScripts }
        assertNotNull(inlineGutter)
        assertTrue(inlineGutter!!.tooltipText!!.contains("test/my_inline"))
    }

    // endregion
}
