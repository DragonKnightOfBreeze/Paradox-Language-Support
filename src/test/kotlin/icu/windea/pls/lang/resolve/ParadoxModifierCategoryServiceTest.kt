package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.util.ParadoxModifierManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxModifierCategoryService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxModifierCategoryServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Modifier Categories Resolution

    @Test
    fun getModifierCategoriesFromConfig_mapsEnumOptionMetadataToModifierCategories() {
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)

        val shipCats = ParadoxModifierCategoryService.getModifierCategoriesFromConfig("ship", configGroup)
        assertEquals(setOf("Ships", "AI Economy"), shipCats.keys)

        assertEquals(emptyMap<String, Any>(), ParadoxModifierCategoryService.getModifierCategoriesFromConfig(null, configGroup))
        assertEquals(emptyMap<String, Any>(), ParadoxModifierCategoryService.getModifierCategoriesFromConfig("", configGroup))
        assertEquals(emptyMap<String, Any>(), ParadoxModifierCategoryService.getModifierCategoriesFromConfig("unknown_cat", configGroup))
    }

    @Test
    fun getModifierCategories_resolvesForModifierElementInfoAndEconomicCategoryDefinition() {
        markFileInfo(gameType, "common/strategic_resources/00_res.txt")
        myFixture.configureByText("00_res.txt", "minerals = {}")
        markFileInfo(gameType, "common/economic_categories/00_eco.txt")
        myFixture.configureByText(
            "00_eco.txt",
            """
            eco_ship = {
                modifier_category = ship
                generate_mult_modifiers = { cost }
            }
            """.trimIndent(),
        )
        markFileInfo(gameType, "common/scripted_modifiers/00_sm.txt")
        val smFile = myFixture.configureByText(
            "00_sm.txt",
            """
            sm_ship = {
                category = ship
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val modInfo = ParadoxModifierService.resolveModifier("predef_mod", smFile, configGroup)!!
        val modLight = ParadoxModifierManager.resolveModifier("predef_mod", smFile, configGroup)!!

        assertEquals(setOf("Ships"), ParadoxModifierCategoryService.getModifierCategories(modInfo)?.keys)
        assertEquals(setOf("Ships"), ParadoxModifierCategoryService.getModifierCategories(modLight)?.keys)

        val ecoModInfo = ParadoxModifierService.resolveModifier("eco_ship_cost_mult", smFile, configGroup)!!
        assertEquals(setOf("Ships", "AI Economy"), ParadoxModifierCategoryService.getModifierCategories(ecoModInfo)?.keys)

        val smDef = smFile.block!!.propertyList[0]
        val smDefInfo = smDef.definitionInfo!!
        assertEquals(setOf("Ships", "AI Economy"), ParadoxModifierCategoryService.getModifierCategories(smDef)?.keys)
        assertEquals(setOf("Ships", "AI Economy"), ParadoxModifierCategoryService.getModifierCategories(smDefInfo)?.keys)
    }

    // endregion
}
