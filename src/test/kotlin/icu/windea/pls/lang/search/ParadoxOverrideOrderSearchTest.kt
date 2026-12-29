package icu.windea.pls.lang.search

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleProfilesSettings
import icu.windea.pls.base.settings.ParadoxModDependencySettingsState
import icu.windea.pls.base.settings.ParadoxModSettingsState
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxGameTypeInfo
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
 * 多文件覆盖优先级排序（`FIOS` / `LIOS` / `DUPL` / `ORDERED` 及同路径上下文逆序）集成测试。
 *
 * @see ParadoxDefinitionSearch
 * @see ParadoxFilePathSearch
 * @see icu.windea.pls.lang.overrides.ParadoxOverrideComparator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxOverrideOrderSearchTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris
    private val registeredModSettingsKeys = mutableListOf<String>()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/overrides")
        markConfigDirectory("features/overrides/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() {
        val modSettings = ChronicleProfilesSettings.getInstance().state.modSettings
        registeredModSettingsKeys.forEach { modSettings.remove(it) }
        registeredModSettingsKeys.clear()
        clearIntegrationTest()
    }

    @Test
    fun testDefinitionSearch_fiosAndOrdered_sortPathsAscending() {
        val fiosLate = createInjectedPsiFile("fios_99.txt", createRootInfo(gameType), "common/test_entities_core/99_late.txt")
        val fiosEarly = createInjectedPsiFile("fios_01.txt", createRootInfo(gameType), "common/test_entities_core/01_early.txt")
        val ordLate = createInjectedPsiFile("ord_99.txt", createRootInfo(gameType), "common/test_entities_ordered/99_late.txt")
        val ordEarly = createInjectedPsiFile("ord_01.txt", createRootInfo(gameType), "common/test_entities_ordered/01_early.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val fiosResults = ParadoxDefinitionSearch.searchElement(
            "shared_entity",
            "test_entity_core",
            ParadoxDefinitionSearch.selector(project, fiosEarly).withSearchScope(scope),
        ).findAll()
        Assert.assertEquals(listOf(fiosEarly.name, fiosLate.name), fiosResults.map { it.containingFile.name })

        val ordResults = ParadoxDefinitionSearch.searchElement(
            "shared_entity",
            "test_entity_ordered",
            ParadoxDefinitionSearch.selector(project, ordEarly).withSearchScope(scope),
        ).findAll()
        Assert.assertEquals(listOf(ordEarly.name, ordLate.name), ordResults.map { it.containingFile.name })
    }

    @Test
    fun testDefinitionSearch_liosAndDupl_sortPathsDescending() {
        val liosEarly = createInjectedPsiFile("lios_01.txt", createRootInfo(gameType), "common/test_entities_default/01_early.txt")
        val liosLate = createInjectedPsiFile("lios_99.txt", createRootInfo(gameType), "common/test_entities_default/99_late.txt")
        val duplEarly = createInjectedPsiFile("dupl_01.txt", createRootInfo(gameType), "common/test_entities_game/01_early.txt")
        val duplLate = createInjectedPsiFile("dupl_99.txt", createRootInfo(gameType), "common/test_entities_game/99_late.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val liosResults = ParadoxDefinitionSearch.searchElement(
            "shared_entity",
            "test_entity_default",
            ParadoxDefinitionSearch.selector(project, liosEarly).withSearchScope(scope),
        ).findAll()
        Assert.assertEquals(listOf(liosLate.name, liosEarly.name), liosResults.map { it.containingFile.name })

        val duplResults = ParadoxDefinitionSearch.searchElement(
            "shared_entity",
            "test_entity_game",
            ParadoxDefinitionSearch.selector(project, duplEarly).withSearchScope(scope),
        ).findAll()
        Assert.assertEquals(listOf(duplLate.name, duplEarly.name), duplResults.map { it.containingFile.name })
    }

    @Test
    fun testDefinitionAndFilePathSearch_sameRelativePath_sortsModBeforeDepBeforeGame() {
        val gameDir = myFixture.tempDirFixture.findOrCreateDir("ov_game_root")
        val depDir = myFixture.tempDirFixture.findOrCreateDir("ov_dep_root")
        val modDir = myFixture.tempDirFixture.findOrCreateDir("ov_mod_root")
        val gameRoot = createGameRootInfo(gameDir)
        val depRoot = createModRootInfo(depDir, "dep")
        val modRoot = createModRootInfo(modDir, "mod")
        ParadoxAnalysisInjectionManager.injectFileInfo(modDir, modRoot, "", "", null)

        val relPath = "common/test_entities_core/01_same.txt"
        val gameFile = createInjectedPsiFile("ov_game_01.txt", gameRoot, relPath)
        val depFile = createInjectedPsiFile("ov_dep_01.txt", depRoot, relPath)
        val modFile = createInjectedPsiFile("ov_mod_01.txt", modRoot, relPath)
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val settings = ParadoxModSettingsState().apply {
            gameDirectory = gameDir.path
            modDirectory = modDir.path
            modDependencies = mutableListOf(
                ParadoxModDependencySettingsState().apply { modDirectory = depDir.path },
            )
        }
        ChronicleProfilesSettings.getInstance().state.modSettings[modDir.path] = settings
        registeredModSettingsKeys += modDir.path

        val scope = GlobalSearchScope.projectScope(project)
        val defResults = ParadoxDefinitionSearch.searchElement(
            "shared_entity",
            "test_entity_core",
            ParadoxDefinitionSearch.selector(project, modFile).withSearchScope(scope),
        ).findAll()
        Assert.assertEquals(listOf(modFile.name, depFile.name, gameFile.name), defResults.map { it.containingFile.name })

        val fileResults = ParadoxFilePathSearch.search(
            relPath,
            selector = ParadoxFilePathSearch.selector(project, modFile).withSearchScope(scope),
        ).findAll()
        Assert.assertEquals(listOf(modFile.name, depFile.name, gameFile.name), fileResults.map { it.name })
    }

    private fun createInjectedPsiFile(fileName: String, rootInfo: ParadoxRootInfo, relPath: String): PsiFile {
        val psiFile = myFixture.configureByText(fileName, "shared_entity = { a = 1 }")
        ParadoxAnalysisInjectionManager.injectFileInfo(psiFile.virtualFile, rootInfo, relPath, "", null)
        return psiFile
    }

    private fun createGameRootInfo(rootDir: VirtualFile): ParadoxRootInfo.Game {
        val metadata = object : ParadoxRootMetadata.Game {
            override val gameType: ParadoxGameType = this@ParadoxOverrideOrderSearchTest.gameType
            override val name: String = gameType.title
            override val version: String? = "3.14"
            override val rootPath: Path = Path.of("/test_roots", rootDir.name)
            override val infoPath: Path? = null
            override val info: ParadoxRootMetadataInfo? = null
            override val infoPresentablePath: String? = null
        }
        return ParadoxRootInfo.Game(rootDir, metadata)
    }

    private fun createModRootInfo(rootDir: VirtualFile, modName: String): ParadoxRootInfo.Mod {
        val metadata = object : ParadoxRootMetadata.Mod {
            override val gameTypeInfo: ParadoxGameTypeInfo = ParadoxGameTypeInfo(this@ParadoxOverrideOrderSearchTest.gameType) { "test" }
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
