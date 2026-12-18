package icu.windea.pls.lang.actions

import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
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
 * @see CopySteamPageUrlProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CopySteamPageUrlProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = CopySteamPageUrlProvider()
    private val tempDirs = mutableListOf<Path>()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() {
        clearIntegrationTest()
        tempDirs.forEach { it.toFile().deleteRecursively() }
        tempDirs.clear()
    }

    private fun createRealDir(prefix: String): com.intellij.openapi.vfs.VirtualFile {
        val dir = Files.createTempDirectory(prefix)
        tempDirs.add(dir)
        addAdditionalAllowedRoots(dir)
        return VfsUtil.findFile(dir, true)!!
    }

    @Test
    fun testGetPathToElement_gameRootReturnsStoreUrlAndChildReturnsNull() {
        val gameRoot = createRealDir("steam_game_root")
        val metadata = testGameMetadata(gameRoot.toNioPath())
        val rootInfo = ParadoxRootInfo.Game(gameRoot, metadata)
        gameRoot.injectFileInfo(rootInfo, "")

        Assert.assertEquals(
            "https://store.steampowered.com/app/${ParadoxGameType.Stellaris.steamId}/",
            provider.getPathToElement(project, gameRoot, null),
        )

        val childFile = myFixture.configureByText("game_child.test.txt", "a = 1")
        childFile.virtualFile.injectFileInfo(rootInfo, "common/game_child.test.txt")
        Assert.assertNull(provider.getPathToElement(project, childFile.virtualFile, null))
    }

    @Test
    fun testGetPathToElement_steamModReturnsWorkshopUrlAndLocalModReturnsNull() {
        val steamModRoot = createRealDir("steam_mod_root")
        val steamMetadata = testModMetadata(steamModRoot.toNioPath(), ParadoxModSource.Steam)
        val steamRootInfo = ParadoxRootInfo.Mod(steamModRoot, steamMetadata)
        steamModRoot.injectFileInfo(steamRootInfo, "")

        Assert.assertEquals(
            "https://steamcommunity.com/sharedfiles/filedetails/?id=123456789",
            provider.getPathToElement(project, steamModRoot, null),
        )

        val localModRoot = createRealDir("local_mod_root")
        val localMetadata = testModMetadata(localModRoot.toNioPath(), ParadoxModSource.Local)
        val localRootInfo = ParadoxRootInfo.Mod(localModRoot, localMetadata)
        localModRoot.injectFileInfo(localRootInfo, "")

        Assert.assertNull(provider.getPathToElement(project, localModRoot, null))
    }

    @Test
    fun testGetPathToElement_injectedRootReturnsNull() {
        val injectedDir = myFixture.tempDirFixture.findOrCreateDir("injected_root")
        injectedDir.injectFileInfo(ParadoxGameType.Stellaris, "")
        Assert.assertNull(provider.getPathToElement(project, injectedDir, null))
    }

    private fun testGameMetadata(rootPath: Path) = object : ParadoxRootMetadata.Game {
        override val gameType: ParadoxGameType = ParadoxGameType.Stellaris
        override val name: String = ParadoxGameType.Stellaris.title
        override val version: String = "1.0.0"
        override val rootPath: Path = rootPath
        override val infoPath: Path? = null
        override val info: ParadoxRootMetadataInfo? = null
        override val infoPresentablePath: String? = null
    }

    private fun testModMetadata(
        rootPath: Path,
        source: ParadoxModSource,
    ) = object : ParadoxRootMetadata.Mod {
        override val gameTypeInfo: ParadoxGameTypeInfo = ParadoxGameTypeInfo(ParadoxGameType.Stellaris) { ParadoxGameType.Stellaris.gameId }
        override val supportedVersion: String = "*"
        override val picture: String? = null
        override val tags: Set<String> = emptySet()
        override val remoteId: String = "123456789"
        override val source: ParadoxModSource = source
        override val name: String = "Test Mod"
        override val version: String = "1.0.0"
        override val rootPath: Path = rootPath
        override val infoPath: Path? = null
        override val info: ParadoxRootMetadataInfo? = null
        override val infoPresentablePath: String? = null
    }
}
