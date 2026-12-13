package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.lang.psi.light.ParadoxModifierLightElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.support
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxModifierService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxModifierServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Match, Resolve & Process

    @Test
    fun matchesResolveAndProcessModifier_coverPredefinedTemplateAndEconomicCategory() {
        markFileInfo(gameType, "common/strategic_resources/00_res.txt")
        myFixture.configureByText("00_res.txt", "minerals = {}")
        markFileInfo(gameType, "common/economic_categories/00_eco.txt")
        myFixture.configureByText("00_eco.txt", "eco_ship = { generate_mult_modifiers = { cost } }")
        markFileInfo(gameType, "common/test_items/00_host.txt")
        val hostFile = myFixture.configureByText("00_host.txt", "alpha_item = {}") as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)

        assertTrue(ParadoxModifierService.matchesModifier("predef_mod", hostFile, configGroup))
        assertTrue(ParadoxModifierService.matchesModifier("PREDEF_MOD", hostFile, configGroup))
        assertTrue(ParadoxModifierService.matchesModifier("mod_def_alpha_item", hostFile, configGroup))
        assertTrue(ParadoxModifierService.matchesModifier("eco_ship_cost_mult", hostFile, configGroup))
        assertFalse(ParadoxModifierService.matchesModifier("nonexistent_mod", hostFile, configGroup))

        val resolved = ParadoxModifierService.resolveModifier("mod_def_alpha_item", hostFile, configGroup)!!
        assertEquals("mod_def_alpha_item", resolved.name)
        assertNotNull(resolved.support)

        val collected = mutableListOf<ParadoxModifierLightElement>()
        ParadoxModifierService.processModifier(hostFile, configGroup) {
            collected += it
            true
        }
        val names = collected.map { it.name }.toSet()
        assertTrue("predef_mod" in names)
        assertTrue("mod_def_alpha_item" in names)
        assertTrue("eco_ship_cost_mult" in names)
    }

    // endregion

    // region Icon Paths, Name/Desc Keys & Related Items

    @Test
    fun getModifierKeysAndRelatedItems_resolveFirstMatchingLocalisationAndImages() {
        markFileInfo(gameType, "common/test_items/00_rel.txt")
        val hostFile = myFixture.configureByText("00_rel.txt", "alpha_item = {}") as ParadoxScriptFile
        markFileInfo(gameType, "localisation/00_l_english.yml")
        myFixture.configureByText(
            "00_l_english.yml",
            """
            l_english:
             mod_predef_mod: "Predefined Modifier"
             mod_predef_mod_desc: "Predefined Desc"
             fallback_name: "Fallback Name"
            """.trimIndent(),
        )
        myFixture.createFile("mod_predef_mod.dds", "").injectFileInfo(gameType, "gfx/interface/icons/modifiers/mod_predef_mod.dds")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val info = ParadoxModifierService.resolveModifier("predef_mod", hostFile, configGroup)!!

        val nameKeys = ParadoxModifierService.getModifierNameKeys(hostFile, info)
        val descKeys = ParadoxModifierService.getModifierDescKeys(hostFile, info)
        val iconPaths = ParadoxModifierService.getModifierIconPaths(hostFile, info)
        assertTrue(nameKeys.isNotEmpty())
        assertTrue(descKeys.isNotEmpty())
        assertTrue(iconPaths.isNotEmpty())

        // First resolving key wins
        val locs = ParadoxModifierService.resolveRelatedLocalisations(
            nameKeys = setOf("missing_key", "mod_predef_mod", "fallback_name"),
            descKeys = setOf("mod_predef_mod_desc"),
            contextElement = hostFile,
        )
        assertEquals(listOf("mod_predef_mod", "mod_predef_mod_desc"), locs.map { it.name })
        assertEquals(emptyList<Any>(), ParadoxModifierService.resolveRelatedLocalisations(emptySet(), emptySet(), hostFile))

        val imgs = ParadoxModifierService.resolveRelatedImages(setOf("gfx/interface/icons/modifiers/mod_predef_mod"), hostFile, onlyOne = true)
        assertEquals(1, imgs.size)
        assertEquals(emptyList<Any>(), ParadoxModifierService.resolveRelatedImages(emptySet(), hostFile))
    }

    // endregion
}
