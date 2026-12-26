package icu.windea.pls.lang.search.util

import com.intellij.codeInsight.completion.PlainPrefixMatcher
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.lang.index.constraints.ParadoxDefinitionIndexConstraint
import icu.windea.pls.lang.index.constraints.ParadoxLocalisationIndexConstraint
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
import icu.windea.pls.lang.search.ParadoxFilePathSearch
import icu.windea.pls.lang.search.ParadoxLocalisationSearch
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxGameTypeInfo
import icu.windea.pls.model.ParadoxLocalisationType
import icu.windea.pls.model.ParadoxModSource
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxRootMetadata
import icu.windea.pls.model.analysis.ParadoxRootMetadataInfo
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * [ParadoxSearchSelector] 与 [ParadoxQuery] 常用选项的系统测试。
 *
 * 覆盖 `distinct()`、`contextSensitive()`、`locale()`、`preferLocale()`、`withConstraint()`、
 * `onlyMostRelevant()`、`withFileExtensions()`、`withGameType()`、`filterBy()` 与 `processVariants()`。
 *
 * @see ParadoxSearchSelector
 * @see ParadoxQuery
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxSearchSelectorAndQueryTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/index")
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, gameType, ParadoxGameType.Ck3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region distinct()

    @Test
    fun testDistinct_deduplicatesDefinitionsAndFiles() {
        markFileInfo(gameType, "common/l_cluster/vessels/00_vessels.txt")
        myFixture.configureByFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        markFileInfo(gameType, "common/l_cluster/vessels/03_vessels_dup.txt")
        myFixture.configureByText("03_vessels_dup.txt", "nanite_scout = { hull = 200 }\n")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val allDefs = ParadoxDefinitionSearch.search("nanite_scout", "l_cluster_vessel", ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(scope)).findAll()
        Assert.assertEquals(2, allDefs.size)

        val distinctDefs = ParadoxDefinitionSearch.search("nanite_scout", "l_cluster_vessel", ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(scope).distinct()).findAll()
        Assert.assertEquals(1, distinctDefs.size)

        markFileInfo(gameType, "common/merchant_wolf/00_ledgers.txt")
        myFixture.configureByText("ledger_a.txt", "wheat = { unit = sack }")
        markFileInfo(gameType, "common/merchant_wolf/00_ledgers.txt")
        myFixture.configureByText("ledger_b.txt", "wheat = { unit = sack }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val allFiles = ParadoxFilePathSearch.search("common/merchant_wolf/00_ledgers.txt", selector = ParadoxFilePathSearch.selector(project, myFixture.file).withSearchScope(scope)).findAll()
        Assert.assertEquals(2, allFiles.size)

        val distinctFiles = ParadoxFilePathSearch.search("common/merchant_wolf/00_ledgers.txt", selector = ParadoxFilePathSearch.selector(project, myFixture.file).withSearchScope(scope).distinct()).findAll()
        Assert.assertEquals(1, distinctFiles.size)
    }

    // endregion

    // region contextSensitive()

    @Test
    fun testContextSensitive_prefersSameRootAndSameFile() {
        val rootDirA = myFixture.tempDirFixture.findOrCreateDir("ctx_root_a")
        val rootDirB = myFixture.tempDirFixture.findOrCreateDir("ctx_root_b")
        val rootA = createModRootInfo(rootDirA, "root_a")
        val rootB = createModRootInfo(rootDirB, "root_b")

        val otherRootFile = myFixture.configureByText("ctx_other.txt", "nanite_scout = { hull = 1 }")
        ParadoxAnalysisInjectionManager.injectFileInfo(otherRootFile.virtualFile, rootB, "common/l_cluster/vessels/01_other.txt", "", null)

        val sameRootFile = myFixture.configureByText("ctx_same_root.txt", "nanite_scout = { hull = 2 }")
        ParadoxAnalysisInjectionManager.injectFileInfo(sameRootFile.virtualFile, rootA, "common/l_cluster/vessels/02_same_root.txt", "", null)

        val contextFile = myFixture.configureByText("ctx_self.txt", "nanite_scout = { hull = 3 }")
        ParadoxAnalysisInjectionManager.injectFileInfo(contextFile.virtualFile, rootA, "common/l_cluster/vessels/03_self.txt", "", null)
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val selector = ParadoxDefinitionSearch.selector(project, contextFile)
            .withSearchScope(scope)
            .contextSensitive()

        val sorted = ParadoxDefinitionSearch.searchElement("nanite_scout", "l_cluster_vessel", selector).findAll()
        Assert.assertEquals(listOf("ctx_self.txt", "ctx_same_root.txt", "ctx_other.txt"), sorted.map { it.containingFile.name })

        val best = ParadoxDefinitionSearch.searchElement("nanite_scout", "l_cluster_vessel", selector).find()
        Assert.assertEquals("ctx_self.txt", best?.containingFile?.name)
    }

    // endregion

    // region locale() & preferLocale()

    @Test
    fun testLocale_filtersStrictly() {
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_english.test.yml")
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_simp_chinese.test.yml")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val enLocale = configGroup.locales.getValue("l_english")
        val zhLocale = configGroup.locales.getValue("l_simp_chinese")
        val scope = GlobalSearchScope.projectScope(project)

        val zhOnly = ParadoxLocalisationSearch.searchNormal(
            "briefest_history_of_time_desc",
            ParadoxLocalisationSearch.selector(project, myFixture.file).withSearchScope(scope).locale(zhLocale),
        ).findAll()
        Assert.assertTrue(zhOnly.isEmpty())

        val enOnly = ParadoxLocalisationSearch.searchNormal(
            "briefest_history_of_time_desc",
            ParadoxLocalisationSearch.selector(project, myFixture.file).withSearchScope(scope).locale(enLocale),
        ).findAll()
        Assert.assertEquals(1, enOnly.size)
        Assert.assertEquals("grimoires_l_english.test.yml", enOnly.single().containingFile.name)
    }

    @Test
    fun testPreferLocale_sortsPreferredFirstAndFallsBackWhenMissing() {
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_english.test.yml")
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_simp_chinese.test.yml")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val zhLocale = configGroup.locales.getValue("l_simp_chinese")
        val scope = GlobalSearchScope.projectScope(project)

        val both = ParadoxLocalisationSearch.searchNormal(
            "book_of_the_curtain",
            ParadoxLocalisationSearch.selector(project, myFixture.file).withSearchScope(scope).preferLocale(zhLocale),
        ).findAll()
        Assert.assertEquals(2, both.size)
        Assert.assertEquals("grimoires_l_simp_chinese.test.yml", both.first().containingFile.name)

        // 简中文件中刻意省略 briefest_history_of_time_desc，应回退到英文条目
        val fallback = ParadoxLocalisationSearch.searchNormal(
            "briefest_history_of_time_desc",
            ParadoxLocalisationSearch.selector(project, myFixture.file).withSearchScope(scope).preferLocale(zhLocale),
        ).find()
        Assert.assertNotNull(fallback)
        Assert.assertEquals("grimoires_l_english.test.yml", fallback!!.containingFile.name)
    }

    // endregion

    // region withConstraint()

    @Test
    fun testWithConstraint_definitionAndLocalisationConstraints() {
        configureMarkedFile("features/index/common/merchant_wolf/text_colors/00_text_colors.txt")
        configureMarkedFile("features/index/localisation/english/merchant_modifiers_l_english.test.yml")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)

        val textColors = ParadoxDefinitionSearch.search(
            "GoldWheat",
            "text_color",
            ParadoxDefinitionSearch.selector(project, myFixture.file)
                .withSearchScope(scope)
                .withConstraint(ParadoxDefinitionIndexConstraint.TextColor),
        ).findAll()
        Assert.assertEquals(1, textColors.size)
        Assert.assertEquals("GoldWheat", textColors.single().name)

        val modifiers = ParadoxLocalisationSearch.searchNormal(
            "mod_amber_trade_add",
            ParadoxLocalisationSearch.selector(project, myFixture.file)
                .withSearchScope(scope)
                .withConstraint(ParadoxLocalisationIndexConstraint.Modifier),
        ).findAll()
        Assert.assertEquals(1, modifiers.size)
        Assert.assertEquals("MOD_AMBER_TRADE_ADD", modifiers.single().name)
    }

    // endregion

    // region onlyMostRelevant()

    @Test
    fun testOnlyMostRelevant_limitsFindAllAndForEachToSingleBestMatch() {
        val rootDirA = myFixture.tempDirFixture.findOrCreateDir("rel_root_a")
        val rootDirB = myFixture.tempDirFixture.findOrCreateDir("rel_root_b")
        val rootA = createModRootInfo(rootDirA, "rel_a")
        val rootB = createModRootInfo(rootDirB, "rel_b")

        val otherFile = myFixture.configureByText("rel_other.txt", "nanite_scout = { hull = 1 }")
        ParadoxAnalysisInjectionManager.injectFileInfo(otherFile.virtualFile, rootB, "common/l_cluster/vessels/01_other.txt", "", null)

        val contextFile = myFixture.configureByText("rel_self.txt", "nanite_scout = { hull = 2 }")
        ParadoxAnalysisInjectionManager.injectFileInfo(contextFile.virtualFile, rootA, "common/l_cluster/vessels/02_self.txt", "", null)
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val selector = ParadoxDefinitionSearch.selector(project, contextFile)
            .withSearchScope(scope)
            .contextSensitive()

        val findAll = ParadoxDefinitionSearch.searchElement("nanite_scout", "l_cluster_vessel", selector)
            .onlyMostRelevant(true)
            .findAll()
        Assert.assertEquals(listOf("rel_self.txt"), findAll.map { it.containingFile.name })

        val collected = mutableListOf<String>()
        ParadoxDefinitionSearch.searchElement("nanite_scout", "l_cluster_vessel", selector)
            .onlyMostRelevant(true)
            .forEach {
                collected += it.containingFile.name
            }
        Assert.assertEquals(listOf("rel_self.txt"), collected)

        // 复用同一 selector 实例查询不存在的目标，回归验证默认回退值已在每次 find() 前重置
        val empty = ParadoxDefinitionSearch.searchElement("nonexistent_vessel", "l_cluster_vessel", selector)
            .onlyMostRelevant(true)
            .findAll()
        Assert.assertTrue(empty.isEmpty())
    }

    @Test
    fun testDefaultValue_atomicPrioritySelectionAndReset() {
        val selector = object : ParadoxSearchSelector<String>(project, null) {}
        selector.selectors += object : ParadoxSelector<String> {
            override fun selectOne(target: String) = target.contains("a")
            override fun select(target: String) = true
        }
        selector.selectors += object : ParadoxSelector<String> {
            override fun selectOne(target: String) = target.contains("b")
            override fun select(target: String) = true
        }

        Assert.assertNull(selector.getDefaultValue())

        Assert.assertFalse(selector.selectOne("none_first"))
        Assert.assertFalse(selector.selectOne("none_second"))
        Assert.assertEquals("none_first", selector.getDefaultValue())

        Assert.assertFalse(selector.selectOne("only_a_first"))
        Assert.assertFalse(selector.selectOne("only_b_second"))
        Assert.assertEquals("only_a_first", selector.getDefaultValue())

        selector.resetDefaultValue()
        Assert.assertNull(selector.getDefaultValue())
    }

    // endregion

    // region withFileExtensions()

    @Test
    fun testWithFileExtensions_restrictsMatchedFiles() {
        val pngFile = myFixture.copyFileToProject("features/index/gfx/interface/icons/my_icon.png", "gfx/interface/icons/my_icon.png")
            .injectFileInfo(gameType, "gfx/interface/icons/my_icon.png")
        markFileInfo(gameType, "gfx/interface/icons/my_icon.txt")
        myFixture.configureByText("my_icon.txt", "placeholder")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val pngOnly = ParadoxFilePathSearch.search(
            "gfx/interface/icons/my_icon",
            selector = ParadoxFilePathSearch.selector(project, pngFile)
                .withSearchScope(scope)
                .withFileExtensions("png"),
            ignoreExtension = true,
        ).findAll()
        Assert.assertEquals(listOf("my_icon.png"), pngOnly.map { it.name })

        val txtOnly = ParadoxFilePathSearch.search(
            "gfx/interface/icons/my_icon",
            selector = ParadoxFilePathSearch.selector(project, pngFile)
                .withSearchScope(scope)
                .withFileExtensions("txt"),
            ignoreExtension = true,
        ).findAll()
        Assert.assertEquals(listOf("my_icon.txt"), txtOnly.map { it.name })
    }

    // endregion

    // region withGameType()

    @Test
    fun testWithGameType_filtersByExplicitGameType() {
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val stellarisMatch = ParadoxDefinitionSearch.search(
            "nanite_scout",
            "l_cluster_vessel",
            ParadoxDefinitionSearch.selector(project, null)
                .withSearchScope(scope)
                .withGameType(ParadoxGameType.Stellaris),
        ).findAll()
        Assert.assertEquals(1, stellarisMatch.size)

        val ck3Mismatch = ParadoxDefinitionSearch.search(
            "nanite_scout",
            "l_cluster_vessel",
            ParadoxDefinitionSearch.selector(project, null)
                .withSearchScope(scope)
                .withGameType(ParadoxGameType.Ck3),
        ).findAll()
        Assert.assertTrue(ck3Mismatch.isEmpty())
    }

    // endregion

    // region filterBy()

    @Test
    fun testFilterBy_appliesPredicateAcrossQueryOperations() {
        configureMarkedFile("features/index/common/grimoires/00_grimoires.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file)
            .withSearchScope(scope)
            .filterBy { it.name.startsWith("book_of_") }

        val query = ParadoxDefinitionSearch.search(null, "grimoire", selector)
        val allNames = query.findAll().map { it.name }.toSet()
        Assert.assertEquals(setOf("book_of_breeze", "book_of_explosion", "book_of_ripples", "book_of_the_curtain"), allNames)

        val first = query.findFirst()
        Assert.assertNotNull(first)
        Assert.assertTrue(first!!.name.startsWith("book_of_"))

        val found = query.find()
        Assert.assertNotNull(found)
        Assert.assertTrue(found!!.name.startsWith("book_of_"))
    }

    // endregion

    // region processVariants()

    @Test
    fun testProcessVariants_normalAndSyncedLocalisations() {
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_english.test.yml")
        configureMarkedFile("features/index/localisation_synced/merchant_ledger/merchant_ledger_l_english.test.yml")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val selector = ParadoxLocalisationSearch.selector(project, myFixture.file).withSearchScope(scope)

        val normalNames = mutableListOf<String>()
        ParadoxLocalisationSearch.processVariants(
            PlainPrefixMatcher("book_of_"),
            selector,
            ParadoxLocalisationType.Normal,
        ) { p: ParadoxLocalisationProperty ->
            normalNames += p.name
            true
        }
        Assert.assertTrue(normalNames.contains("book_of_breeze"))
        Assert.assertTrue(normalNames.contains("book_of_the_curtain"))
        Assert.assertFalse(normalNames.contains("the_changing_earth"))

        val syncedNames = mutableListOf<String>()
        ParadoxLocalisationSearch.processVariants(
            PlainPrefixMatcher("SYNC_"),
            selector,
            ParadoxLocalisationType.Synced,
        ) { p: ParadoxLocalisationProperty ->
            syncedNames += p.name
            true
        }
        Assert.assertTrue(syncedNames.contains("SYNC_LEDGER_TITLE"))
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }

    private fun createModRootInfo(rootDir: VirtualFile, modName: String): ParadoxRootInfo.Mod {
        val metadata = object : ParadoxRootMetadata.Mod {
            override val gameTypeInfo: ParadoxGameTypeInfo = ParadoxGameTypeInfo(this@ParadoxSearchSelectorAndQueryTest.gameType) { "test" }
            override val supportedVersion: String? = null
            override val picture: String? = null
            override val tags: Set<String> = emptySet()
            override val remoteId: String? = null
            override val source: ParadoxModSource = ParadoxModSource.Local
            override val name: String = modName
            override val version: String? = "1.0"
            override val rootPath: Path = Path.of("/test_roots", rootDir.name)
            override val infoPath: Path? = null
            override val info: ParadoxRootMetadataInfo? = null
            override val infoPresentablePath: String? = null
        }
        return ParadoxRootInfo.Mod(rootDir, metadata)
    }
}
