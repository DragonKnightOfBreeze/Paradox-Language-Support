package icu.windea.pls.lang.tools

import com.intellij.openapi.util.SystemInfo
import icu.windea.pls.core.util.io.clean
import icu.windea.pls.lang.analysis.ParadoxGameManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.ParallelMethodRunner
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Assume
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

            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString(), steamPathOverride = steamRoot)
            val libraries = service.resolveLibraryFolders(steamRoot)

            Assert.assertEquals(listOf(steamRoot, extraLib), libraries)
        }

        @Test
        fun resolveLibraryFolders_missingVdf_returnsMainSteamPathOnly() {
            val steamRoot = tempFolder.newFolder("steam_no_vdf").toPath().clean()
            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString(), steamPathOverride = steamRoot)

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

            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString(), steamPathOverride = steamRoot)

            Assert.assertEquals(gameDir, service.getSteamGamePath("281990", "Stellaris"))
            Assert.assertNull(service.getSteamGamePath("", "Stellaris"))
            Assert.assertNull(service.getSteamGamePath("281990", ""))
        }

        @Test
        fun getSteamGameWorkshopPath_findsWorkshopInVdfLibrary() {
            val steamRoot = tempFolder.newFolder("steam").toPath().clean()
            val workshopDir = steamRoot.resolve("steamapps").resolve("workshop").resolve("content").resolve("281990")
            Files.createDirectories(workshopDir)

            val service = SpecialPathServiceImpl(userHome = tempFolder.root.toString(), steamPathOverride = steamRoot)

            Assert.assertEquals(workshopDir, service.getSteamGameWorkshopPath("281990"))
            Assert.assertNull(service.getSteamGameWorkshopPath(""))
        }

        // endregion

        // region 游戏数据路径

        @Test
        fun getGameDataPath_resolvesExpectedDirectoryUnderUserHome() {
            val fakeHome = tempFolder.newFolder("home").toPath().clean()
            val service = SpecialPathServiceImpl(userHome = fakeHome.toString())

            collectMatrixFailures("getGameDataPath matrix") {
                for (gameType in ParadoxGameType.getAllSpecific()) {
                    runCase(gameType.id) {
                        val expected = if (SystemInfo.isWindows) {
                            fakeHome.resolve("Documents").resolve("Paradox Interactive").resolve(gameType.title).clean()
                        } else {
                            fakeHome.resolve(".local").resolve("share").resolve("Paradox Interactive").resolve(gameType.title).clean()
                        }
                        Assert.assertEquals(expected, service.getGameDataPath(gameType))
                    }
                }
            }
        }

        @Test
        fun getGameDataPath_linux_prefersExistingCandidateDirectory() {
            Assume.assumeFalse("Linux-only candidate preference check", SystemInfo.isWindows)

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

        // 测试用模组信息：UI Overhaul Dynamic
        private val testModName = "UI Overhaul Dynamic"
        private val testModSteamId = "1623423360"
        // private val testModLocalPath = "${System.getProperty("user.home")}/Documents/Paradox Interactive/Stellaris/mod/ugc_${testModSteamId}.mod"
        // private val testModWorkshopPath = "D:/Program Files/Steam/steamapps/workshop/content/281990/$testModSteamId"

        // region Steam 与游戏数据路径（本地环境）

        @Test
        fun getSteamPath_localEnv() {
            ChronicleAssume.includeLocalEnv()

            val path = service.getSteamPath()
            Assume.assumeTrue("No Steam path found in local environment", path != null)
            Assert.assertTrue("Expected absolute Steam path: $path", path!!.isAbsolute)
        }

        @Test
        fun getSteamGamePath_localEnv() {
            ChronicleAssume.includeLocalEnv()
            var checked = 0

            collectMatrixFailures("getSteamGamePath localEnv matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        val path = service.getSteamGamePath(gameType.steamId, gameType.title)
                        if (path != null) {
                            checked++
                            Assert.assertTrue("Expected absolute game path for ${gameType.id}: $path", path.isAbsolute)
                            Assert.assertTrue("Expected directory for ${gameType.id}: $path", path.isDirectory())
                        }
                    }
                }
            }
            Assume.assumeTrue("No installed Paradox game found in local environment", checked > 0)
        }

        @Test
        fun getSteamGameWorkshopPath_localEnv() {
            ChronicleAssume.includeLocalEnv()
            var checked = 0

            collectMatrixFailures("getSteamGameWorkshopPath localEnv matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        val path = service.getSteamGameWorkshopPath(gameType.steamId)
                        if (path != null) {
                            checked++
                            Assert.assertTrue("Expected absolute workshop path for ${gameType.id}: $path", path.isAbsolute)
                            Assert.assertTrue("Expected directory for ${gameType.id}: $path", path.isDirectory())
                        }
                    }
                }
            }
            Assume.assumeTrue("No installed Paradox game workshop found in local environment", checked > 0)
        }

        @Test
        fun getGameDataPath_localEnv() {
            ChronicleAssume.includeLocalEnv()

            collectMatrixFailures("getGameDataPath localEnv matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        val path = service.getGameDataPath(gameType)
                        Assert.assertNotNull("Expected non-null game data path for ${gameType.id}", path)
                        Assert.assertTrue("Expected absolute game data path for ${gameType.id}: $path", path!!.isAbsolute)
                        Assert.assertEquals(gameType.title, path.fileName.toString())
                    }
                }
            }
        }

        @Test
        fun getGameExecutablePath_localEnv() {
            ChronicleAssume.includeLocalEnv()
            var checked = 0

            collectMatrixFailures("getGameExecutablePath localEnv matrix") {
                for (gameType in gameTypes) {
                    val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)?.takeIf { it.isDirectory() } ?: continue
                    checked++
                    runCase(gameType.id) {
                        val exePath = ParadoxGameManager.getExecutablePath(gameType, rootPath)
                        if (exePath != null) {
                            Assert.assertTrue("Expected $exePath to be under $rootPath", exePath.startsWith(rootPath))
                        }
                    }
                }
            }
            Assume.assumeTrue("No installed Paradox game found in local environment", checked > 0)
        }

        @Test
        fun getModWorkshopPath_localEnv() {
            ChronicleAssume.includeLocalEnv()

            val path = service.getSteamGameWorkshopPath(ParadoxGameType.Stellaris.steamId)
            Assume.assumeTrue("No Steam workshop path found for Stellaris in local environment", path != null)
            val modPath = path!!.resolve(testModSteamId)
            // 本地路径不存在不断言失败，仅校验解析出的路径为绝对路径
            Assert.assertTrue("Expected absolute mod workshop path for $testModName [$testModSteamId]: $modPath", modPath.isAbsolute)
        }

        // endregion
    }
}
