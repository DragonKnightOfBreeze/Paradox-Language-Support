package icu.windea.pls.lang.overrides

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleProfilesSettings
import icu.windea.pls.base.settings.ParadoxModDependencySettingsState
import icu.windea.pls.base.settings.ParadoxModSettingsState
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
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
 * @see ParadoxOverrideComparator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxOverrideComparatorTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Null / Identity / Missing FileInfo Fallbacks

    @Test
    fun compare_nullFilesAndSameFile_returnsExpectedFallbacks() {
        markFileInfo(gameType, "common/test_entities_core/01_test.txt")
        val file1 = myFixture.configureByText("01_test.txt", "a = { a = 1 }")
        val comparator = createDefinitionComparator("test_entity_core", file1)

        Assert.assertEquals(1, comparator.compare(null, file1))
        Assert.assertEquals(-1, comparator.compare(file1, null))
        Assert.assertEquals(0, comparator.compare(file1, file1))
    }

    @Test
    fun compare_missingFileInfo_returnsExpectedFallbacks() {
        markFileInfo(gameType, "common/test_entities_core/01_with_info.txt")
        val withInfo = myFixture.configureByText("01_with_info.txt", "a = { a = 1 }")
        // 明确不注入 fileInfo
        val withoutInfo = myFixture.configureByText("02_no_info.cwt", "a = 1")
        val comparator = createDefinitionComparator("test_entity_core", withInfo)

        Assert.assertEquals(1, comparator.compare(withoutInfo, withInfo))
        Assert.assertEquals(-1, comparator.compare(withInfo, withoutInfo))
    }

    // endregion

    // region Same Relative Path Ordering

    @Test
    fun compare_sameRelativePath_sortsByReverseOrderInContext() {
        val gameDir = myFixture.tempDirFixture.findOrCreateDir("game_root")
        val depDir = myFixture.tempDirFixture.findOrCreateDir("dep_root")
        val modDir = myFixture.tempDirFixture.findOrCreateDir("mod_root")
        val unknownDir = myFixture.tempDirFixture.findOrCreateDir("unknown_root")

        val gameRoot = createGameRootInfo(gameDir)
        val depRoot = createModRootInfo(depDir, "dep")
        val modRoot = createModRootInfo(modDir, "mod")
        val unknownRoot = createModRootInfo(unknownDir, "unknown")
        ParadoxAnalysisInjectionManager.injectFileInfo(modDir, modRoot, "", "", null)

        val relPath = "common/test_entities_core/01_same.txt"
        val gameFile = createInjectedPsiFile("game_01.txt", gameRoot, relPath)
        val depFile = createInjectedPsiFile("dep_01.txt", depRoot, relPath)
        val modFile = createInjectedPsiFile("mod_01.txt", modRoot, relPath)
        val unknownFile = createInjectedPsiFile("unknown_01.txt", unknownRoot, relPath)

        val settings = ParadoxModSettingsState().apply {
            gameDirectory = gameDir.path
            modDirectory = modDir.path
            modDependencies = mutableListOf(
                ParadoxModDependencySettingsState().apply { modDirectory = depDir.path },
            )
        }
        ChronicleProfilesSettings.getInstance().state.modSettings[modDir.path] = settings
        registeredModSettingsKeys.add(modDir.path)

        val comparator = createDefinitionComparator("test_entity_core", modFile)
        // order: mod(MAX) > dep(1) > game(0) > unknown(-1)，因此逆序为 mod < dep < game < unknown
        Assert.assertTrue(comparator.compare(modFile, depFile) < 0)
        Assert.assertTrue(comparator.compare(depFile, gameFile) < 0)
        Assert.assertTrue(comparator.compare(gameFile, unknownFile) < 0)
        Assert.assertTrue(comparator.compare(gameFile, modFile) > 0)
        Assert.assertEquals(0, comparator.compare(modFile, createInjectedPsiFile("mod_02.txt", modRoot, relPath)))
    }

    @Test
    fun compare_sameRelativePathWithoutSettings_returnsZero() {
        val gameDir = myFixture.tempDirFixture.findOrCreateDir("game_no_settings")
        val modDir = myFixture.tempDirFixture.findOrCreateDir("mod_no_settings")
        val relPath = "common/test_entities_core/01_same.txt"
        val gameFile = createInjectedPsiFile("g_no_settings.txt", createGameRootInfo(gameDir), relPath)
        val modFile = createInjectedPsiFile("m_no_settings.txt", createModRootInfo(modDir, "mod"), relPath)

        val comparator = createDefinitionComparator("test_entity_core", modFile)
        Assert.assertEquals(0, comparator.compare(modFile, gameFile))
    }

    // endregion

    // region Different Relative Path Ordering by Override Strategy

    @Test
    fun compare_differentPaths_fiosAndOrderedSortAscending() {
        val fileA = createInjectedPsiFile("fios_a.txt", createRootInfo(gameType), "common/test_entities_core/01_a.txt")
        val fileB = createInjectedPsiFile("fios_b.txt", createRootInfo(gameType), "common/test_entities_core/99_b.txt")
        val fiosComparator = createDefinitionComparator("test_entity_core", fileA)
        Assert.assertTrue(fiosComparator.compare(fileA.virtualFile, fileB.virtualFile) < 0)
        Assert.assertTrue(fiosComparator.compare(fileB.virtualFile, fileA.virtualFile) > 0)

        val ordA = createInjectedPsiFile("ord_a.txt", createRootInfo(gameType), "common/test_entities_ordered/01_a.txt")
        val ordB = createInjectedPsiFile("ord_b.txt", createRootInfo(gameType), "common/test_entities_ordered/99_b.txt")
        val orderedComparator = createDefinitionComparator("test_entity_ordered", ordA)
        Assert.assertTrue(orderedComparator.compare(ordA.virtualFile, ordB.virtualFile) < 0)
        Assert.assertTrue(orderedComparator.compare(ordB.virtualFile, ordA.virtualFile) > 0)
    }

    @Test
    fun compare_differentPaths_liosAndDuplSortDescending() {
        val liosA = createInjectedPsiFile("lios_a.txt", createRootInfo(gameType), "common/test_entities_default/01_a.txt")
        val liosB = createInjectedPsiFile("lios_b.txt", createRootInfo(gameType), "common/test_entities_default/99_b.txt")
        val liosComparator = createDefinitionComparator("test_entity_default", liosA)
        Assert.assertTrue(liosComparator.compare(liosA.virtualFile, liosB.virtualFile) > 0)
        Assert.assertTrue(liosComparator.compare(liosB.virtualFile, liosA.virtualFile) < 0)

        val duplA = createInjectedPsiFile("dupl_a.txt", createRootInfo(gameType), "common/test_entities_game/01_a.txt")
        val duplB = createInjectedPsiFile("dupl_b.txt", createRootInfo(gameType), "common/test_entities_game/99_b.txt")
        val duplComparator = createDefinitionComparator("test_entity_game", duplA)
        Assert.assertTrue(duplComparator.compare(duplA.virtualFile, duplB.virtualFile) > 0)
        Assert.assertTrue(duplComparator.compare(duplB.virtualFile, duplA.virtualFile) < 0)
    }

    // endregion

    // region Helpers

    private fun createDefinitionComparator(type: String, contextFile: PsiFile): ParadoxOverrideComparator<Any> {
        val selector = ParadoxDefinitionSearch.selector(project, contextFile)
        val params = ParadoxDefinitionSearch.Parameters("entity", type, selector)
        @Suppress("UNCHECKED_CAST")
        return ParadoxOverrideComparator(params) as ParadoxOverrideComparator<Any>
    }

    private fun createInjectedPsiFile(fileName: String, rootInfo: ParadoxRootInfo, relPath: String): PsiFile {
        val psiFile = myFixture.configureByText(fileName, "entity = { a = 1 }")
        ParadoxAnalysisInjectionManager.injectFileInfo(psiFile.virtualFile, rootInfo, relPath, "", null)
        return psiFile
    }

    private fun createGameRootInfo(rootDir: VirtualFile): ParadoxRootInfo.Game {
        val metadata = object : ParadoxRootMetadata.Game {
            override val gameType: ParadoxGameType = this@ParadoxOverrideComparatorTest.gameType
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
            override val gameTypeInfo: ParadoxGameTypeInfo = ParadoxGameTypeInfo(this@ParadoxOverrideComparatorTest.gameType) { "test" }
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

    // endregion
}
