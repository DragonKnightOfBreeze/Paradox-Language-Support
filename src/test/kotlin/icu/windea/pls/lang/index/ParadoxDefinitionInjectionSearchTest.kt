package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.search.ParadoxDefinitionInjectionSearch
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
 * @see ParadoxDefinitionInjectionSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionInjectionSearchTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Vic3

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

    // region Search All

    @Test
    fun test_All() {
        // Arrange: 加载所有注入文件
        configureMarkedFile("features/index/common/ai_strategies/00_default.txt")
        configureMarkedFile("features/index/common/ai_strategies/01_inject.txt")
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        configureMarkedFile("features/index/common/empty_tome/glyphs/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionInjectionSearch.search(null, null, null, selector).findAll()

        // Assert: ai_strategy(1) + l_cluster_vessel(4) + glyph_seal(2) = 7
        Assert.assertEquals(7, results.size)
        Assert.assertTrue(results.any { it.target == "ai_strategy_default" && it.type == "ai_strategy" && it.mode == "INJECT" })
        Assert.assertTrue(results.any { it.target == "nanite_scout" && it.type == "l_cluster_vessel" && it.mode == "INJECT" })
        Assert.assertTrue(results.any { it.target == "gray_mothership" && it.type == "l_cluster_vessel" && it.mode == "REPLACE" })
        Assert.assertTrue(results.any { it.target == "dessanu_courier" && it.type == "l_cluster_vessel" && it.mode == "REPLACE_OR_CREATE" })
        Assert.assertTrue(results.any { it.target == "shared_name" && it.type == "l_cluster_vessel" && it.mode == "TRY_INJECT" })
        Assert.assertTrue(results.any { it.target == "shared_name" && it.type == "glyph_seal" && it.mode == "INJECT" })
        Assert.assertTrue(results.any { it.target == "confiscate" && it.type == "glyph_seal" && it.mode == "INJECT" })
    }

    // endregion

    // region Search By Target

    @Test
    fun test_ByTarget() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionInjectionSearch.search(null, "nanite_scout", null, selector).findFirst()

        // Assert
        Assert.assertNotNull(result)
        result!!
        Assert.assertEquals("nanite_scout", result.target)
        Assert.assertEquals("l_cluster_vessel", result.type)
        Assert.assertEquals("INJECT", result.mode)
    }

    @Test
    fun test_ByTarget_AcrossTypes() {
        // Arrange: 同一 target 出现在不同类型中
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        configureMarkedFile("features/index/common/empty_tome/glyphs/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionInjectionSearch.search(null, "shared_name", null, selector).findAll()

        // Assert: 两种类型均包含
        Assert.assertEquals(2, results.size)
        Assert.assertEquals(setOf("l_cluster_vessel", "glyph_seal"), results.map { it.type }.toSet())
    }

    @Test
    fun test_ByTarget_NotFound() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act: 搜索不存在的 target
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionInjectionSearch.search(null, "nonexistent_target", null, selector).findFirst()

        // Assert
        Assert.assertNull(result)
    }

    // endregion

    // region Search By Type

    @Test
    fun test_ByType() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionInjectionSearch.search(null, null, "l_cluster_vessel", selector).findAll()

        // Assert
        Assert.assertEquals(4, results.size)
        Assert.assertTrue(results.all { it.type == "l_cluster_vessel" })
        Assert.assertEquals(
            setOf("nanite_scout", "gray_mothership", "dessanu_courier", "shared_name"),
            results.map { it.target }.toSet()
        )
    }

    // endregion

    // region Search By Target And Type

    @Test
    fun test_ByTargetAndType() {
        // Arrange
        configureMarkedFile("features/index/common/empty_tome/glyphs/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionInjectionSearch.search(null, "shared_name", "glyph_seal", selector).findFirst()

        // Assert
        Assert.assertNotNull(result)
        result!!
        Assert.assertEquals("shared_name", result.target)
        Assert.assertEquals("glyph_seal", result.type)
        Assert.assertEquals("INJECT", result.mode)
    }

    @Test
    fun test_ByTargetAndType_Mismatch() {
        // Arrange: target 存在但类型不匹配
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionInjectionSearch.search(null, "nanite_scout", "glyph_seal", selector).findFirst()

        // Assert
        Assert.assertNull(result)
    }

    // endregion

    // region Search By Mode

    @Test
    fun test_ByMode_CaseInsensitive() {
        // Arrange: mode 参数大小写不敏感
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionInjectionSearch.search("replace", "gray_mothership", "l_cluster_vessel", selector).findFirst()

        // Assert
        Assert.assertNotNull(result)
        Assert.assertEquals("REPLACE", result!!.mode)
    }

    @Test
    fun test_ByMode_FilterResults() {
        // Arrange: 同一类型中不同 mode 的结果应被过滤
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act: 仅搜索 INJECT 模式
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionInjectionSearch.search("INJECT", null, "l_cluster_vessel", selector).findAll()

        // Assert: 仅返回 INJECT 模式的结果（nanite_scout），排除 REPLACE 和 TRY_INJECT
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("nanite_scout", results.single().target)
        Assert.assertEquals("INJECT", results.single().mode)
    }

    @Test
    fun test_ByMode_AllSixModes() {
        // Arrange: 覆盖全部 6 种模式及大小写不敏感查询
        configureMarkedFile("features/index/common/l_cluster/vessels/02_all_modes_inject.txt")
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file)
            .withSearchScope(GlobalSearchScope.projectScope(project))

        val expectedByMode = mapOf(
            "INJECT" to "nanite_scout",
            "REPLACE" to "gray_mothership",
            "TRY_INJECT" to "shared_name",
            "TRY_REPLACE" to "cluster_cruiser",
            "INJECT_OR_CREATE" to "dessanu_escort",
            "REPLACE_OR_CREATE" to "dessanu_courier",
        )

        expectedByMode.forEach { (mode, target) ->
            val results = ParadoxDefinitionInjectionSearch.search(mode.lowercase(), null, "l_cluster_vessel", selector).findAll()
            Assert.assertEquals("Mode `$mode` should match exactly one entry", 1, results.size)
            Assert.assertEquals(mode, results.single().mode)
            Assert.assertEquals(target, results.single().target)

            val elements = ParadoxDefinitionInjectionSearch.searchElement(mode, target, "l_cluster_vessel", selector).findAll()
            Assert.assertEquals(1, elements.size)
            Assert.assertEquals("$mode:$target", elements.single().name)
        }

        // 未知模式不应匹配任何条目
        Assert.assertTrue(ParadoxDefinitionInjectionSearch.search("UNKNOWN_MODE", null, "l_cluster_vessel", selector).findAll().isEmpty())
    }

    // endregion

    // region Search Element

    @Test
    fun test_SearchElement() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val elements = ParadoxDefinitionInjectionSearch.searchElement(null, "nanite_scout", "l_cluster_vessel", selector).findAll()

        // Assert: PSI 属性名包含 mode 前缀
        Assert.assertEquals(1, elements.size)
        Assert.assertEquals("INJECT:nanite_scout", elements.single().name)
    }

    @Test
    fun test_SearchElement_Replace() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act: 搜索 REPLACE 模式的元素
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val elements = ParadoxDefinitionInjectionSearch.searchElement("REPLACE", "gray_mothership", "l_cluster_vessel", selector).findAll()

        // Assert
        Assert.assertEquals(1, elements.size)
        Assert.assertEquals("REPLACE:gray_mothership", elements.single().name)
    }

    // endregion

    // region Search with File Scope

    @Test
    fun test_WithFileScope() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        val vesselsFile = myFixture.file.virtualFile
        configureMarkedFile("features/index/common/empty_tome/glyphs/01_inject.txt")

        // Act: 仅搜索 vessels 文件
        val searchScope = GlobalSearchScope.fileScope(project, vesselsFile)
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(searchScope)
        val results = ParadoxDefinitionInjectionSearch.search(null, "shared_name", null, selector).findAll()

        // Assert: 仅包含 l_cluster_vessel 类型的结果
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("l_cluster_vessel", results.single().type)
    }

    @Test
    fun test_WithFileScope_MultiFile() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        val vesselsFile = myFixture.file.virtualFile
        configureMarkedFile("features/index/common/empty_tome/glyphs/01_inject.txt")
        val glyphsFile = myFixture.file.virtualFile
        configureMarkedFile("features/index/common/ai_strategies/01_inject.txt")

        // Act: 仅搜索 vessels + glyphs 两个文件
        val searchScope = GlobalSearchScope.filesScope(project, listOf(vesselsFile, glyphsFile))
        val selector = ParadoxDefinitionInjectionSearch.selector(project, myFixture.file).withSearchScope(searchScope)
        val results = ParadoxDefinitionInjectionSearch.search(null, null, null, selector).findAll()

        // Assert: l_cluster_vessel(4) + glyph_seal(2) = 6（排除 ai_strategy）
        Assert.assertEquals(6, results.size)
        Assert.assertEquals(setOf("l_cluster_vessel", "glyph_seal"), results.map { it.type }.toSet())
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
