package icu.windea.pls.lang.resolve.util

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.delegated.CwtComplexEnumConfig
import icu.windea.pls.config.config.delegated.CwtTypeConfig
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.config.configExpression.CwtTemplateExpression
import icu.windea.pls.lang.resolve.complexExpression.ParadoxTemplateExpression
import icu.windea.pls.model.ParadoxEconomicCategoryInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxModifierSupportFactory
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxModifierSupportFactoryTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Config Processing & Economic Categories

    @Test
    fun processPredefinedAndGeneratedModifierConfigs_supportsEarlyTermination() {
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)

        val predefined = mutableListOf<String>()
        assertTrue(ParadoxModifierSupportFactory.processPredefinedModifierConfig(configGroup) {
            predefined += it.name
            true
        })
        assertTrue("predef_mod" in predefined)

        // Early stop returns false
        assertFalse(ParadoxModifierSupportFactory.processPredefinedModifierConfig(configGroup) { false })

        val generated = mutableListOf<String>()
        assertTrue(ParadoxModifierSupportFactory.processGeneratedModifierConfig(configGroup) {
            generated += it.template.expressionString
            true
        })
        assertTrue("mod_def_<test_item>" in generated)
        assertTrue("mod_enum_enum[test_enum]" in generated)
    }

    @Test
    fun processEconomicCategoryInfo_andOrdered_collectEconomicCategories() {
        markFileInfo(gameType, "common/strategic_resources/00_res.txt")
        myFixture.configureByText("00_res.txt", "minerals = {}")
        markFileInfo(gameType, "common/economic_categories/00_eco.txt")
        val ecoFile = myFixture.configureByText(
            "00_eco.txt",
            """
            eco_alpha = { generate_mult_modifiers = { cost } }
            eco_beta = { generate_mult_modifiers = { upkeep } }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = mutableListOf<ParadoxEconomicCategoryInfo>()
        assertTrue(ParadoxModifierSupportFactory.processEconomicCategoryInfo(ecoFile, ChronicleFacade.getConfigGroup(project, gameType)) {
            infos += it
            true
        })
        assertEquals(setOf("eco_alpha", "eco_beta"), infos.map { it.name }.toSet())

        val ordered = mutableListOf<String>()
        assertTrue(ParadoxModifierSupportFactory.processOrderedEconomicCategoryInfo(ecoFile, ChronicleFacade.getConfigGroup(project, gameType)) {
            ordered += it.name
            true
        })
        assertEquals(setOf("eco_alpha", "eco_beta"), ordered.toSet())
    }

    // endregion

    // region Template Expansion & Matching

    @Test
    fun processModifierTemplate_expandsDefinitionEnumComplexEnumAndDynamicValueSnippets() {
        markFileInfo(gameType, "common/test_items/00_items.txt")
        val hostFile = myFixture.configureByText("00_items.txt", "alpha_item = { dyn_set = dyn_indexed }") as ParadoxScriptFile
        markFileInfo(gameType, "common/ce_items/00_ce.txt")
        myFixture.configureByText("00_ce.txt", "ce_one = { value = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)

        val defTemplate = CwtTemplateExpression.resolve("mod_def_<test_item>")
        val defResults = mutableListOf<String>()
        ParadoxModifierSupportFactory.processModifierTemplate(hostFile, configGroup, defTemplate) { defResults += it; true }
        assertEquals(listOf("mod_def_alpha_item"), defResults)

        val enumTemplate = CwtTemplateExpression.resolve("mod_enum_enum[test_enum]")
        val enumResults = mutableListOf<String>()
        ParadoxModifierSupportFactory.processModifierTemplate(hostFile, configGroup, enumTemplate) { enumResults += it; true }
        assertEquals(listOf("mod_enum_alpha", "mod_enum_beta"), enumResults)

        val ceTemplate = CwtTemplateExpression.resolve("mod_ce_enum[test_complex_enum]")
        val ceResults = mutableListOf<String>()
        ParadoxModifierSupportFactory.processModifierTemplate(hostFile, configGroup, ceTemplate) { ceResults += it; true }
        assertEquals(listOf("mod_ce_ce_one"), ceResults)

        val valTemplate = CwtTemplateExpression.resolve("mod_val_value[test_dyn]")
        val valResults = mutableListOf<String>()
        ParadoxModifierSupportFactory.processModifierTemplate(hostFile, configGroup, valTemplate) { valResults += it; true }
        assertEquals(listOf("mod_val_dyn_one", "mod_val_dyn_indexed"), valResults)

        // Unsupported snippet type leaves template inert without throwing
        val unsupported = CwtDataExpression.resolve("int", CwtDataExpressionRole.Value)
        assertTrue(ParadoxModifierSupportFactory.processModifierTemplateSnippet(hostFile, configGroup, unsupported) { true })
    }

    @Test
    fun checkModifierTemplate_distinguishesStaticVsContextDependentCaseInsensitively() {
        markFileInfo(gameType, "common/test_items/00_tpl.txt")
        val hostFile = myFixture.configureByText("00_tpl.txt", "Alpha_Item = {}") as ParadoxScriptFile
        markFileInfo(gameType, "common/ce_items/00_ce_tpl.txt")
        myFixture.configureByText("00_ce_tpl.txt", "CE_Val = { value = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)

        val staticEnumExpr = ParadoxTemplateExpression.resolve("mod_enum_ALPHA", null, configGroup, configGroup.generatedModifiers["mod_enum_enum[test_enum]"]!!)!!
        val defExpr = ParadoxTemplateExpression.resolve("mod_def_alpha_item", null, configGroup, configGroup.generatedModifiers["mod_def_<test_item>"]!!)!!
        val ceExpr = ParadoxTemplateExpression.resolve("mod_ce_ce_val", null, configGroup, configGroup.generatedModifiers["mod_ce_enum[test_complex_enum]"]!!)!!
        val valExpr = ParadoxTemplateExpression.resolve("mod_val_anything", null, configGroup, configGroup.generatedModifiers["mod_val_value[test_dyn]"]!!)!!

        // Static check without element
        assertTrue(ParadoxModifierSupportFactory.checkModifierTemplate(staticEnumExpr))
        assertFalse(ParadoxModifierSupportFactory.checkModifierTemplate(defExpr))
        assertFalse(ParadoxModifierSupportFactory.checkModifierTemplate(ceExpr))
        assertTrue(ParadoxModifierSupportFactory.checkModifierTemplate(valExpr))

        // Context-aware check ignores case (#385)
        assertTrue(ParadoxModifierSupportFactory.checkModifierTemplate(staticEnumExpr, hostFile))
        assertTrue(ParadoxModifierSupportFactory.checkModifierTemplate(defExpr, hostFile))
        assertTrue(ParadoxModifierSupportFactory.checkModifierTemplate(ceExpr, hostFile))

        val missingDefExpr = ParadoxTemplateExpression.resolve("mod_def_missing", null, configGroup, configGroup.generatedModifiers["mod_def_<test_item>"]!!)!!
        assertFalse(ParadoxModifierSupportFactory.checkModifierTemplate(missingDefExpr, hostFile))

        // Reference configs extraction
        val defRefConfigs = ParadoxModifierSupportFactory.getReferenceConfigsFromModifierTemplate(configGroup, configGroup.generatedModifiers["mod_def_<test_item>"]!!.template)
        assertTrue(defRefConfigs.single() is CwtTypeConfig)
        val ceRefConfigs = ParadoxModifierSupportFactory.getReferenceConfigsFromModifierTemplate(configGroup, configGroup.generatedModifiers["mod_ce_enum[test_complex_enum]"]!!.template)
        assertTrue(ceRefConfigs.single() is CwtComplexEnumConfig)
    }

    // endregion
}
