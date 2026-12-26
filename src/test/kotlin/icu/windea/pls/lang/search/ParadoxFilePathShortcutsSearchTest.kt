package icu.windea.pls.lang.search

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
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
 * [ParadoxFilePathSearch] 快捷方法（`searchImage`、`searchModifierIcon`、`searchInlineScript`）测试。
 *
 * @see ParadoxFilePathSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFilePathShortcutsSearchTest : BasePlatformTestCase(), ChronicleTestScope {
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

    @Test
    fun testSearchImage_filtersToImageExtensions() {
        val pngFile = myFixture.copyFileToProject("features/index/gfx/interface/icons/my_icon.png", "gfx/interface/icons/my_icon.png")
            .injectFileInfo(gameType, "gfx/interface/icons/my_icon.png")
        markFileInfo(gameType, "gfx/interface/icons/my_icon.txt")
        myFixture.configureByText("my_icon.txt", "not an image")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxFilePathSearch.selector(project, pngFile)
            .withSearchScope(GlobalSearchScope.projectScope(project))

        val exact = ParadoxFilePathSearch.searchImage("gfx/interface/icons/my_icon.png", selector = selector).findAll()
        Assert.assertEquals(listOf("my_icon.png"), exact.map { it.name })

        val ignoreExt = ParadoxFilePathSearch.searchImage("gfx/interface/icons/my_icon", selector = selector, ignoreExtension = true).findAll()
        Assert.assertEquals(listOf("my_icon.png"), ignoreExt.map { it.name })

        val txtOnly = ParadoxFilePathSearch.searchImage("gfx/interface/icons/my_icon.txt", selector = selector).findAll()
        Assert.assertTrue(txtOnly.isEmpty())
    }

    @Test
    fun testSearchModifierIcon_ignoresCaseAndExtension() {
        val pngFile = myFixture.copyFileToProject("features/index/gfx/interface/icons/my_icon.png", "gfx/interface/icons/my_icon.png")
            .injectFileInfo(gameType, "gfx/interface/icons/my_icon.png")
        markFileInfo(gameType, "gfx/interface/icons/my_icon.txt")
        myFixture.configureByText("my_icon.txt", "not an image")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxFilePathSearch.selector(project, pngFile)
            .withSearchScope(GlobalSearchScope.projectScope(project))

        val matched = ParadoxFilePathSearch.searchModifierIcon("gfx/interface/icons/MY_ICON", selector).findAll()
        Assert.assertEquals(listOf("my_icon.png"), matched.map { it.name })
    }

    @Test
    fun testSearchInlineScript_resolvesExpressionAndRestrictsToTxt() {
        markFileInfo(gameType, "common/inline_scripts/solved_mystery_entry.txt")
        val scriptFile = myFixture.configureByFile("features/index/common/inline_scripts/solved_mystery_entry.txt")
        markFileInfo(gameType, "common/inline_scripts/solved_mystery_entry.yml")
        myFixture.configureByText("solved_mystery_entry.yml", "l_english:\n a:0 \"b\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxFilePathSearch.selector(project, scriptFile)
            .withSearchScope(GlobalSearchScope.projectScope(project))

        val matched = ParadoxFilePathSearch.searchInlineScript("solved_mystery_entry", selector).findAll()
        Assert.assertEquals(listOf("solved_mystery_entry.txt"), matched.map { it.name })

        val missing = ParadoxFilePathSearch.searchInlineScript("does_not_exist", selector).findAll()
        Assert.assertTrue(missing.isEmpty())
    }
}
