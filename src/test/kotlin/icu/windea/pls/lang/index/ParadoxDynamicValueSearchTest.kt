package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.search.ParadoxDynamicValueSearch
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDynamicValueSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDynamicValueSearchTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/index")
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Grimoires

    @Test
    fun testGrimoires_InDefinition() {
        configureMarkedFile("features/index/common/grimoires/00_grimoires.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxDynamicValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDynamicValueSearch.search("spirit_art", "grimoire_tag", selector).findAll()

        Assert.assertEquals(1, results.size)
        Assert.assertEquals("spirit_art", results.single().name)
        Assert.assertEquals("grimoire_tag", results.single().type)
    }

    @Test
    fun testGrimoires_InDefinition_FindAll() {
        configureMarkedFile("features/index/common/grimoires/00_grimoires.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxDynamicValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDynamicValueSearch.search(null, "grimoire_tag", selector).findAll()

        val names = results.map { it.name }.toSet()
        assertNotEmpty(names)

        val expected = setOf(
            "elemental_art",
            "spirit_art",
            "advanced",
            "high_tier",
            "thematic",
            "narrative",
            "guide",
            "chronicle",
            "sci_fi",
            "glyph",
            "trade",
            "science",
            "encyclopedia",
        )
        Assert.assertEquals(expected, names)
    }

    @Test
    fun testGrimoireMagics_InDefinition() {
        configureMarkedFile("features/index/common/grimoires/magics/00_grimoire_magics.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxDynamicValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDynamicValueSearch.search("attribute_thrust", "grimoire_magic_tag", selector).findAll()

        Assert.assertEquals(1, results.size)
        Assert.assertEquals("attribute_thrust", results.single().name)
        Assert.assertEquals("grimoire_magic_tag", results.single().type)
    }

    @Test
    fun testGrimoireMagics_InDefinition_FindAll() {
        configureMarkedFile("features/index/common/grimoires/magics/00_grimoire_magics.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxDynamicValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDynamicValueSearch.search(null, "grimoire_magic_tag", selector).findAll()

        val names = results.map { it.name }.toSet()
        assertNotEmpty(names)

        val expected = setOf(
            "elemental_art",
            "spirit_art",
            "attribute_wind",
            "attribute_slash",
            "attribute_thrust",
            "attribute_strike",
            "attribute_fire",
            "attribute_ice",
            "attribute_light",
            "type_attack",
            "type_control",
            "type_heal",
            "type_protection",
            "type_support",
            "type_utility",
            "type_summon",
        )
        Assert.assertEquals(expected, names)
    }

    @Test
    fun testGrimoireIndexes_FromColumn() {
        configureMarkedFile("features/index/common/grimoires/indexes/00_grimoire_indexes.csv")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxDynamicValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDynamicValueSearch.search("protection", "grimoire_index_tag", selector).findAll()

        Assert.assertEquals(1, results.size)
        Assert.assertEquals("protection", results.single().name)
        Assert.assertEquals("grimoire_index_tag", results.single().type)
    }

    @Test
    fun testGrimoireIndexes_FromColumn_FindAll() {
        configureMarkedFile("features/index/common/grimoires/indexes/00_grimoire_indexes.csv")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxDynamicValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDynamicValueSearch.search(null, "grimoire_index_tag", selector).findAll()

        val names = results.map { it.name }.toSet()
        assertNotEmpty(names)

        val expected = setOf(
            "common",
            "rare",
            "utility",
            "protection",
            "recovery",
            "level_e",
            "level_d",
            "level_a",
            "origin",
            "stasis",
            "motion",
            "practice",
            "truth",
            "summon",
            "attack",
            "support",
            "in_battle",
            "of_serenity",
            "traversal",
        )
        Assert.assertEquals(expected, names)
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
