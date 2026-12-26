package icu.windea.pls.lang.search.scope

import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleProfilesSettings
import icu.windea.pls.base.settings.ParadoxGameSettingsState
import icu.windea.pls.base.settings.ParadoxModDependencySettingsState
import icu.windea.pls.base.settings.ParadoxModSettingsState
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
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
import java.nio.file.Files
import java.nio.file.Path

/**
 * [ParadoxSearchScope] 作用域构建与配置读取回归测试。
 *
 * @see ParadoxSearchScope
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxSearchScopeTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris
    private val registeredGameKeys = mutableListOf<String>()
    private val registeredModKeys = mutableListOf<String>()
    private val tempDirs = mutableListOf<Path>()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
    }

    @After
    fun doTearDown() {
        val state = ChronicleProfilesSettings.getInstance().state
        registeredGameKeys.forEach { state.gameSettings.remove(it) }
        registeredModKeys.forEach { state.modSettings.remove(it) }
        registeredGameKeys.clear()
        registeredModKeys.clear()
        tempDirs.forEach { it.toFile().deleteRecursively() }
        tempDirs.clear()
        clearIntegrationTest()
    }

    @Test
    fun testModWithDependenciesScope_readsModSettings() {
        val gameDir = createRealTempDir("scope_mod_game")
        val depDir = createRealTempDir("scope_mod_dep")
        val disabledDepDir = createRealTempDir("scope_mod_disabled_dep")
        val modDir = myFixture.tempDirFixture.findOrCreateDir("scope_mod_root")
        val modRoot = createModRootInfo(modDir, "test_mod")
        ParadoxAnalysisInjectionManager.injectFileInfo(modDir, modRoot, "", "", null)

        val modFile = myFixture.configureByText("scope_mod_file.txt", "a = 1").virtualFile
        ParadoxAnalysisInjectionManager.injectFileInfo(modFile, modRoot, "common/test/00_test.txt", "", null)

        val modSettings = ParadoxModSettingsState().apply {
            gameDirectory = gameDir.path
            modDirectory = modDir.path
            modDependencies = mutableListOf(
                ParadoxModDependencySettingsState().apply { modDirectory = depDir.path; enabled = true },
                ParadoxModDependencySettingsState().apply { modDirectory = disabledDepDir.path; enabled = false },
            )
        }
        ChronicleProfilesSettings.getInstance().state.modSettings[modDir.path] = modSettings
        registeredModKeys += modDir.path

        val scope = ParadoxSearchScope.modWithDependenciesScope(project, modFile)
        Assert.assertTrue(scope is ParadoxModWithDependenciesSearchScope)
        scope as ParadoxModWithDependenciesSearchScope
        Assert.assertEquals(modDir, scope.modDirectory)
        Assert.assertEquals(gameDir, scope.gameDirectory)
        Assert.assertEquals(setOf(depDir), scope.dependencyDirectories)
    }

    @Test
    fun testGameWithDependenciesScope_readsGameSettings() {
        val depDir = createRealTempDir("scope_game_dep")
        val disabledDepDir = createRealTempDir("scope_game_disabled_dep")
        val gameDir = myFixture.tempDirFixture.findOrCreateDir("scope_game_root")
        val gameRoot = createGameRootInfo(gameDir)
        ParadoxAnalysisInjectionManager.injectFileInfo(gameDir, gameRoot, "", "", null)

        val gameFile = myFixture.configureByText("scope_game_file.txt", "a = 1").virtualFile
        ParadoxAnalysisInjectionManager.injectFileInfo(gameFile, gameRoot, "common/test/00_test.txt", "", null)

        val gameSettings = ParadoxGameSettingsState().apply {
            gameDirectory = gameDir.path
            modDependencies = mutableListOf(
                ParadoxModDependencySettingsState().apply { modDirectory = depDir.path; enabled = true },
                ParadoxModDependencySettingsState().apply { modDirectory = disabledDepDir.path; enabled = false },
            )
        }
        ChronicleProfilesSettings.getInstance().state.gameSettings[gameDir.path] = gameSettings
        registeredGameKeys += gameDir.path

        val scope = ParadoxSearchScope.gameWithDependenciesScope(project, gameFile)
        Assert.assertTrue(scope is ParadoxGameWithDependenciesSearchScope)
        scope as ParadoxGameWithDependenciesSearchScope
        Assert.assertEquals(gameDir, scope.gameDirectory)
        Assert.assertEquals(setOf(depDir), scope.dependencyDirectories)
    }

    private fun createRealTempDir(prefix: String): VirtualFile {
        val dir = Files.createTempDirectory(prefix)
        tempDirs.add(dir)
        addAdditionalAllowedRoots(dir.toString())
        return VfsUtil.findFile(dir, true)!!
    }

    private fun createGameRootInfo(rootDir: VirtualFile): ParadoxRootInfo.Game {
        val metadata = object : ParadoxRootMetadata.Game {
            override val gameType: ParadoxGameType = this@ParadoxSearchScopeTest.gameType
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
            override val gameTypeInfo: ParadoxGameTypeInfo = ParadoxGameTypeInfo(this@ParadoxSearchScopeTest.gameType) { "test" }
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
