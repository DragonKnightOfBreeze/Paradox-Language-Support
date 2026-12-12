package icu.windea.pls.lang.analysis

import icu.windea.pls.lang.tools.SpecialPathServiceImpl
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Assume
import org.junit.Test
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile

/**
 * @see ParadoxGameManager
 */
class ParadoxGameManagerPrintTest {
    // region 本地游戏路径与分支文件打印

    @Test
    fun getExecutablePath() {
        ChronicleAssume.includeLocalEnv()
        val service = SpecialPathServiceImpl()
        var printed = 0

        println("=== Game Executable Paths ===")
        collectMatrixFailures("getExecutablePath print matrix") {
            for (gameType in ParadoxGameType.getAllSpecific()) {
                val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)
                if (rootPath == null || !rootPath.isDirectory()) {
                    println("Root path for ${gameType.title} [${gameType.id}]: (not found)")
                    continue
                }
                printed++
                println("Root path for ${gameType.title} [${gameType.id}]: $rootPath")
                runCase(gameType.id) {
                    val executablePath = ParadoxGameManager.getExecutablePath(gameType, rootPath)
                    println("Executable path for ${gameType.title} [${gameType.id}]: $executablePath")
                    Assert.assertNotNull("Executable path for ${gameType.title} [${gameType.id}] at $rootPath: (unknown)", executablePath)
                    Assert.assertTrue(
                        "Executable path for ${gameType.title} [${gameType.id}] is not a regular file: $executablePath",
                        executablePath!!.isRegularFile(),
                    )
                }
            }
        }
        Assume.assumeTrue("No installed Paradox game found in local environment", printed > 0)
    }

    @Test
    fun getBranchPath() {
        ChronicleAssume.includeLocalEnv()
        val service = SpecialPathServiceImpl()
        var printed = 0

        println("=== Game Branch Paths ===")
        collectMatrixFailures("getBranchPath print matrix") {
            for (gameType in ParadoxGameType.getAllSpecific()) {
                val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)
                if (rootPath == null || !rootPath.isDirectory()) {
                    println("Root path for ${gameType.title} [${gameType.id}]: (not found)")
                    continue
                }
                println("Root path for ${gameType.title} [${gameType.id}]: $rootPath")
                val branchPath = ParadoxGameManager.getBranchPath(gameType, rootPath)
                if (branchPath == null) {
                    println("Branch path for ${gameType.title} [${gameType.id}]: (not found)")
                    continue
                }
                printed++
                println("Branch path for ${gameType.title} [${gameType.id}]: $branchPath")
                runCase(gameType.id) {
                    Assert.assertTrue(
                        "Branch path for ${gameType.title} [${gameType.id}] is not a regular file: $branchPath",
                        branchPath.isRegularFile(),
                    )
                }
            }
        }
        Assume.assumeTrue("No installed Paradox game with branch file found in local environment", printed > 0)
    }

    // endregion
}
