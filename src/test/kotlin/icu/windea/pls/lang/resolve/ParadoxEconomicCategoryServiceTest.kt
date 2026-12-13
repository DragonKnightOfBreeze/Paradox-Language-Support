package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ep.util.data.StellarisEconomicCategoryData
import icu.windea.pls.lang.getDefinitionData
import icu.windea.pls.model.ParadoxEconomicCategoryModifierInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxEconomicCategoryService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxEconomicCategoryServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Resolve Info & Modifier Cartesian Product

    @Test
    fun resolveInfo_computesCartesianProductAndGeneratedModifierNamesAndIconFlags() {
        markFileInfo(gameType, "common/strategic_resources/00_res.txt")
        myFixture.configureByText(
            "00_res.txt",
            """
            res_a = { cost = 1 }
            res_b = { cost = 2 }
            """.trimIndent(),
        )
        markFileInfo(gameType, "common/economic_categories/00_cats.txt")
        val catFile = myFixture.configureByText(
            "00_cats.txt",
            """
            cat_base = {
                use_for_ai_budget = yes
                modifier_category = ship
            }
            cat_child = {
                parent = cat_base
                generate_add_modifiers = { cost produces }
                generate_mult_modifiers = { upkeep }
                triggered_cost_modifier = {
                    key = trig_cost
                    use_parent_icon = yes
                    modifier_types = { add mult }
                }
                triggered_produces_modifier = {
                    key = ""
                    modifier_types = { add }
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val childProp = catFile.block!!.propertyList[1]
        val info = ParadoxEconomicCategoryService.resolveInfo(childProp)!!

        assertEquals("cat_child", info.name)
        assertEquals("cat_base", info.parent)
        assertEquals(false, info.useForAiBudget)
        assertNull(info.modifierCategory)

        val modifiers = info.modifiers
        // 2 resources * (2 add + 1 mult + 2 triggered) + 1 null-resource * (1 mult + 1 triggered mult) = 12
        assertEquals(12, modifiers.size)

        // Check generated modifier names & resource-less mult rule
        val names = modifiers.map { it.name }.toSet()
        assertTrue("cat_child_res_a_cost_add" in names)
        assertTrue("cat_child_res_b_produces_add" in names)
        assertTrue("cat_child_res_a_upkeep_mult" in names)
        assertTrue("cat_child_upkeep_mult" in names)
        assertFalse("cat_child_cost_add" in names)
        assertTrue("trig_cost_res_a_cost_add" in names)
        assertTrue("trig_cost_cost_mult" in names)
        assertFalse("trig_cost_cost_add" in names)

        // Check triggered & useParentIcon flags
        val trigInfo = modifiers.first { it.key == "trig_cost" && it.resource == "res_a" && it.type == "add" }
        assertTrue(trigInfo.triggered)
        assertTrue(trigInfo.useParentIcon)

        val genInfo = modifiers.first { it.key == "cat_child" && it.resource == null && it.category == "upkeep" }
        assertFalse(genInfo.triggered)
        assertFalse(genInfo.useParentIcon)
        assertEquals(ParadoxEconomicCategoryModifierInfo("cat_child", null, "upkeep", "mult", false, false), genInfo)
    }

    @Test
    fun resolveInfo_returnsNullForNonStellarisOrNonEconomicCategory() {
        markFileInfo(ParadoxGameType.Vic3, "common/economic_categories/00_vic3.txt")
        val vic3File = myFixture.configureByText("00_vic3.txt", "cat_v = {}") as ParadoxScriptFile
        markFileInfo(gameType, "common/test_items/00_non_eco.txt")
        val nonEcoFile = myFixture.configureByText("00_non_eco.txt", "item_x = {}") as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        assertNull(ParadoxEconomicCategoryService.resolveInfo(vic3File.block!!.propertyList[0]))
        assertNull(ParadoxEconomicCategoryService.resolveInfo(nonEcoFile.block!!.propertyList[0]))
    }

    // endregion

    // region Resources & Parent Chain

    @Test
    fun getResources_and_processParentData_handleChainAndCycleGuard() {
        markFileInfo(gameType, "common/strategic_resources/01_res.txt")
        myFixture.configureByText("01_res.txt", "minerals = {}\nalloys = {}")
        markFileInfo(gameType, "common/economic_categories/01_chain.txt")
        val catFile = myFixture.configureByText(
            "01_chain.txt",
            """
            cat_root = {
                use_for_ai_budget = yes
            }
            cat_mid = {
                parent = cat_root
            }
            cat_leaf = {
                parent = cat_mid
            }
            cat_cycle_a = {
                parent = cat_cycle_b
            }
            cat_cycle_b = {
                parent = cat_cycle_a
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val resources = ParadoxEconomicCategoryService.getResources(catFile)
        assertEquals(setOf("minerals", "alloys"), resources)

        val leafProp = catFile.block!!.propertyList[2]
        val leafData = leafProp.getDefinitionData<StellarisEconomicCategoryData>()!!
        val visited = mutableListOf<String>()
        ParadoxEconomicCategoryService.processParentData(leafProp, leafData) { data ->
            visited += data.parent.orEmpty()
            true
        }
        assertEquals(listOf("cat_root", ""), visited)

        // Cyclic parent must terminate via recursion guard without StackOverflowError
        val cycleAProp = catFile.block!!.propertyList[3]
        val cycleAData = cycleAProp.getDefinitionData<StellarisEconomicCategoryData>()!!
        val cycleVisited = mutableListOf<String?>()
        ParadoxEconomicCategoryService.processParentData(cycleAProp, cycleAData) { data ->
            cycleVisited += data.parent
            true
        }
        assertEquals(listOf("cat_cycle_a", "cat_cycle_b"), cycleVisited)
    }

    // endregion
}
