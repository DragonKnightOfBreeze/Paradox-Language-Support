package icu.windea.pls.lang.tools

import com.intellij.openapi.util.SystemInfo
import icu.windea.pls.core.util.io.clean
import icu.windea.pls.lang.analysis.ParadoxGameManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.ParallelMethodRunner
import org.junit.Assert
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.nio.file.Files
import kotlin.io.path.isDirectory

/**
 * @see SpecialPathService
 * @see SpecialPathServiceImpl
 */
@RunWith(Enclosed::class)
class SpecialPathServiceTest {
    class UnitTests {
        @Rule
        @JvmField
        val tempFolder = TemporaryFolder()

        // region libraryfolders.vdf 与路径解析

        @Test
        fun resolveLibraryFolders_parsesAndDeduplicatesVdfEntries() {
            val steamRoot = tempFolder.newFolder("steam").toPath().clean()
            val extraLib = tempFolder.newFolder("extra_library").toPath().clean()
            val vdfDir = steamRoot.resolve("steamapps")
            Files.createDirectories(vdfDir)
            val escapedRoot = steamRoot.toString().replace("\\", "\\\\")
            val escapedExtra = extraLib.toString().replace("\\", "\\\\")
            Files.writeString(
                vdfDir.resolve("libraryfolders.vdf"),
                """
                "libraryfolders"
                {
                    "0"
                    {
                        "path"		"$escapedRoot"
                    }
                    "1"
                    {
                        "path"		"$escapedExtra"
                    }
                }
                """.trimIndent(),
            )

            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString(), steamPath = steamRoot)
            val libraries = service.resolveLibraryFolders(steamRoot)

            Assert.assertEquals(listOf(steamRoot, extraLib), libraries)
        }

        @Test
        fun resolveLibraryFolders_missingVdf_returnsMainSteamPathOnly() {
            val steamRoot = tempFolder.newFolder("steam_no_vdf").toPath().clean()
            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString(), steamPath = steamRoot)

            val libraries = service.resolveLibraryFolders(steamRoot)

            Assert.assertEquals(listOf(steamRoot), libraries)
        }

        @Test
        fun getSteamGamePath_findsGameInSecondaryVdfLibrary() {
            val steamRoot = tempFolder.newFolder("steam").toPath().clean()
            val extraLib = tempFolder.newFolder("library_b").toPath().clean()
            val gameDir = extraLib.resolve("steamapps").resolve("common").resolve("Stellaris")
            Files.createDirectories(gameDir)
            val vdfDir = steamRoot.resolve("steamapps")
            Files.createDirectories(vdfDir)
            Files.writeString(
                vdfDir.resolve("libraryfolders.vdf"),
                "\"libraryfolders\"\n{\n\t\"1\"\n\t{\n\t\t\"path\"\t\t\"${extraLib.toString().replace("\\", "\\\\")}\"\n\t}\n}\n",
            )

            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString(), steamPath = steamRoot)

            Assert.assertEquals(gameDir, service.getSteamGamePath("281990", "Stellaris"))
            Assert.assertNull(service.getSteamGamePath("", "Stellaris"))
            Assert.assertNull(service.getSteamGamePath("281990", ""))
        }

        @Test
        fun getSteamGameWorkshopPath_findsWorkshopInVdfLibrary() {
            val steamRoot = tempFolder.newFolder("steam").toPath().clean()
            val workshopDir = steamRoot.resolve("steamapps").resolve("workshop").resolve("content").resolve("281990")
            Files.createDirectories(workshopDir)

            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString(), steamPath = steamRoot)

            Assert.assertEquals(workshopDir, service.getSteamGameWorkshopPath("281990"))
            Assert.assertNull(service.getSteamGameWorkshopPath(""))
        }

        // endregion

        // region 游戏数据路径

        @Test
        fun getGameDataPath_resolvesExpectedDirectoryUnderUserHome() {
            val fakeHome = tempFolder.newFolder("home").toPath().clean()
            val service = SpecialPathServiceImpl(userHome = fakeHome.toString())

            for (gameType in ParadoxGameType.getAllSpecific()) {
                val expected = if (SystemInfo.isWindows) {
                    fakeHome.resolve("Documents").resolve("Paradox Interactive").resolve(gameType.title).clean()
                } else {
                    fakeHome.resolve(".local").resolve("share").resolve("Paradox Interactive").resolve(gameType.title).clean()
                }
                Assert.assertEquals(expected, service.getGameDataPath(gameType))
            }
        }

        @Test
        fun getGameDataPath_linux_prefersExistingCandidateDirectory() {
            if (SystemInfo.isWindows) return

            val fakeHome = tempFolder.newFolder("home_linux").toPath().clean()
            val documentsDir = fakeHome.resolve("Documents").resolve("Paradox Interactive").resolve("Stellaris").clean()
            Files.createDirectories(documentsDir)
            val service = SpecialPathServiceImpl(userHome = fakeHome.toString())

            Assert.assertEquals(documentsDir, service.getGameDataPath(ParadoxGameType.Stellaris))
        }

        @Test
        fun getGameDataPath_coreGameType_throwsUnsupportedOperationException() {
            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString())
            Assert.assertThrows(UnsupportedOperationException::class.java) {
                service.getGameDataPath(ParadoxGameType.Core)
            }
        }

        // endregion
    }

    @RunWith(ParallelMethodRunner::class)
    class LocalEnvTests {
        private val service = SpecialPathServiceImpl()
        private val gameTypes = ParadoxGameType.getAllSpecific()

        // region Steam 与游戏数据路径（本地环境）

        @Test
        fun getSteamPath_localEnv() {
            ChronicleAssume.includeLocalEnv()

            val path = service.getSteamPath()
            if (path != null) {
                Assert.assertTrue(path.isAbsolute)
            }
        }

        @Test
        fun getSteamGamePath_localEnv() {
            ChronicleAssume.includeLocalEnv()

            for (gameType in gameTypes) {
                val path = service.getSteamGamePath(gameType.steamId, gameType.title)
                if (path != null) {
                    Assert.assertTrue(path.isAbsolute)
                    Assert.assertTrue(path.isDirectory())
                }
            }
        }

        @Test
        fun getSteamGameWorkshopPath_localEnv() {
            ChronicleAssume.includeLocalEnv()

            for (gameType in gameTypes) {
                val path = service.getSteamGameWorkshopPath(gameType.steamId)
                if (path != null) {
                    Assert.assertTrue(path.isAbsolute)
                    Assert.assertTrue(path.isDirectory())
                }
            }
        }

        @Test
        fun getGameDataPath_localEnv() {
            ChronicleAssume.includeLocalEnv()

            for (gameType in gameTypes) {
                val path = service.getGameDataPath(gameType)
                Assert.assertNotNull(path)
                Assert.assertTrue(path!!.isAbsolute)
                Assert.assertEquals(gameType.title, path.fileName.toString())
            }
        }

        @Test
        fun getGameExecutablePath_localEnv() {
            ChronicleAssume.includeLocalEnv()

            for (gameType in gameTypes) {
                val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title) ?: continue
                val exePath = ParadoxGameManager.getExecutablePath(gameType, rootPath)
                if (exePath != null) {
                    Assert.assertTrue(exePath.startsWith(rootPath))
                }
            }
        }

        // endregion
    }
}
