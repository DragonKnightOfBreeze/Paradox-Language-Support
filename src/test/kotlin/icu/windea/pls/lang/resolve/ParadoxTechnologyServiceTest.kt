package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
import icu.windea.pls.lang.util.ParadoxTechnologyManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxTechnologyService
 * @see ParadoxTechnologyManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxTechnologyServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Prerequisites, Pre & Post Technologies

    @Test
    fun resolvePrerequisites_preAndPostTechnologies_traverseDependencyGraph() {
        markFileInfo(gameType, "common/technology/tier/00_tiers.txt")
        myFixture.configureByText("00_tiers.txt", "1 = { cost = 100 }\n2 = { cost = 200 }")
        markFileInfo(gameType, "common/technology/category/00_cats.txt")
        myFixture.configureByText("00_cats.txt", "computing = {}\nindustry = {}")
        markFileInfo(gameType, "common/technology/00_techs.txt")
        val techFile = myFixture.configureByText(
            "00_techs.txt",
            """
            tech_base = {
                area = physics
                tier = 1
                category = { computing }
                start_tech = yes
            }
            tech_helper = {
                area = engineering
                tier = 1
                category = { industry }
            }
            tech_mid = {
                area = physics
                tier = 2
                category = { computing industry }
                is_rare = yes
                prerequisites = { "tech_base" "tech_helper" }
            }
            tech_end = {
                area = physics
                tier = 2
                category = { computing }
                prerequisites = { "tech_mid" }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val techs = techFile.block!!.propertyList.associateBy { it.name }
        val techBase = techs["tech_base"]!!
        val techMid = techs["tech_mid"]!!
        val techEnd = techs["tech_end"]!!

        // Prerequisites
        assertEquals(emptySet<String>(), ParadoxTechnologyService.Stellaris.resolvePrerequisites(techBase))
        assertEquals(setOf("tech_base", "tech_helper"), ParadoxTechnologyService.Stellaris.resolvePrerequisites(techMid))

        // Pre technologies
        val selector = ParadoxDefinitionSearch.selector(project, techFile)
        assertEquals(emptyList<Any>(), ParadoxTechnologyService.Stellaris.resolvePreTechnologies(techBase, selector))
        val preOfMid = ParadoxTechnologyService.Stellaris.resolvePreTechnologies(techMid, ParadoxDefinitionSearch.selector(project, techFile))
        assertEquals(setOf("tech_base", "tech_helper"), preOfMid.map { it.name }.toSet())

        // Post technologies
        val postOfBase = ParadoxTechnologyService.Stellaris.resolvePostTechnologies(techBase, ParadoxDefinitionSearch.selector(project, techFile))
        assertEquals(listOf("tech_mid"), postOfBase.map { it.name })
        val postOfMid = ParadoxTechnologyService.Stellaris.resolvePostTechnologies(techMid, ParadoxDefinitionSearch.selector(project, techFile))
        assertEquals(listOf("tech_end"), postOfMid.map { it.name })
        val postOfEnd = ParadoxTechnologyService.Stellaris.resolvePostTechnologies(techEnd, ParadoxDefinitionSearch.selector(project, techFile))
        assertEquals(emptyList<Any>(), postOfEnd)
    }

    // endregion

    // region Area, Tier, Categories & Attributes

    @Test
    fun technologyMetadata_readsAreaTierCategoriesAndAttributes() {
        markFileInfo(gameType, "common/technology/01_meta.txt")
        val techFile = myFixture.configureByText(
            "01_meta.txt",
            """
            tech_meta = {
                area = society
                tier = 2
                category = { computing industry }
                start_tech = yes
                is_rare = yes
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val tech = techFile.block!!.propertyList[0]

        assertEquals("society", ParadoxTechnologyManager.Stellaris.getArea(tech))
        assertEquals("2", ParadoxTechnologyManager.Stellaris.getTier(tech))
        assertEquals(setOf("computing", "industry"), ParadoxTechnologyManager.Stellaris.getCategories(tech))
        assertEquals(setOf("start", "rare"), ParadoxTechnologyManager.Stellaris.getAttributes(tech.definitionInfo!!))
        assertTrue(ParadoxTechnologyManager.Stellaris.getAllResearchAreas().containsAll(setOf("physics", "society", "engineering")))
    }

    // endregion
}
