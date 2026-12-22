package icu.windea.pls.model.analysis

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxModSource
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories

/**
 * @see ParadoxLauncherSettingsJsonBasedGameMetadata
 * @see ParadoxExecutableFileBasedGameMetadata
 * @see ParadoxMetadataJsonBasedModMetadata
 */
@RunWith(Enclosed::class)
class ParadoxRootMetadataPresetsTest {
    class UnitTests {
        private val root = Path.of("build", "tmp", "root-metadata-presets-test").toAbsolutePath().normalize()

        @Before
        fun doSetUp() {
            root.deleteQuietly(recursive = true)
            root.createDirectories()
        }

        @After
        fun doTearDown() {
            root.deleteQuietly(recursive = true)
        }

        @Test
        fun launcherSettingsJsonBasedGameMetadata_derivesGameTypeVersionAndPath() {
            val infoPath = root.resolve("launcher/launcher-settings.json")
            val info = ParadoxLauncherSettingsJsonInfo(
                gameId = "stellaris",
                version = "3.14.1",
                rawVersion = "v3.14.1-raw",
                exePath = "stellaris.exe",
            )
            val metadata = ParadoxLauncherSettingsJsonBasedGameMetadata(root, infoPath, info)

            Assert.assertEquals(ParadoxGameType.Stellaris, metadata.gameType)
            Assert.assertEquals("Stellaris", metadata.name)
            Assert.assertEquals("v3.14.1-raw", metadata.version)
            Assert.assertEquals("launcher/launcher-settings.json", metadata.infoPresentablePath)
        }

        @Test
        fun launcherSettingsJsonBasedGameMetadata_throwsOnUnknownGameId() {
            val infoPath = root.resolve("launcher-settings.json")
            val info = ParadoxLauncherSettingsJsonInfo(gameId = "nonexistent_game", exePath = "game.exe")
            Assert.assertThrows(IllegalStateException::class.java) {
                ParadoxLauncherSettingsJsonBasedGameMetadata(root, infoPath, info)
            }
        }

        @Test
        fun executableFileBasedGameMetadata_readsVersionFromBranchFile() {
            val exePath = root.resolve("game.exe")
            val branchPath = root.resolve("clausewitz/branch.txt")
            branchPath.parent.createDirectories()
            Files.writeString(branchPath, "release/3.12.5\nother")

            val metadata = ParadoxExecutableFileBasedGameMetadata(ParadoxGameType.Stellaris, root, exePath, branchPath)
            Assert.assertEquals("3.12.5", metadata.version)
            Assert.assertEquals("Stellaris", metadata.name)
            Assert.assertNull(metadata.infoPath)

            val noBranch = ParadoxExecutableFileBasedGameMetadata(ParadoxGameType.Stellaris, root, exePath, null)
            Assert.assertNull(noBranch.version)
        }
    }

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase() {
        @Test
        fun metadataJsonBasedModMetadata_resolvesVic3AndPicturePrefix() {
            val root = Path.of("build", "tmp", "root-metadata-mod-test")
            val info = ParadoxMetadataJsonInfo(
                name = "Test Mod",
                id = "test_mod",
                version = "1.0",
                gameId = ParadoxGameType.Vic3.gameId,
                picture = "thumbnail.png",
                supportedGameVersion = "1.8.*",
                tags = setOf("Gameplay"),
            )
            val metadata = ParadoxMetadataJsonBasedModMetadata(root, root.resolve(".metadata/metadata.json"), info)

            Assert.assertEquals("Test Mod", metadata.name)
            Assert.assertEquals("1.0", metadata.version)
            Assert.assertEquals(ParadoxGameType.Vic3, metadata.gameTypeInfo?.gameType)
            Assert.assertEquals(".metadata/thumbnail.png", metadata.picture)
            Assert.assertEquals(".metadata/metadata.json", metadata.infoPresentablePath)
            Assert.assertEquals("1.8.*", metadata.supportedVersion)
            Assert.assertEquals(ParadoxModSource.Local, metadata.source)
            Assert.assertNull(metadata.remoteId)
        }
    }
}
