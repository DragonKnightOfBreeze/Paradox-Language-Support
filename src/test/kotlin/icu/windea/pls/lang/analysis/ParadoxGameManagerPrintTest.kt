package icu.windea.pls.lang.analysis

import icu.windea.pls.lang.tools.SpecialPathServiceImpl
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import org.junit.Assume
import org.junit.Test
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile

/**
 * 仅用于格式化打印本地游戏路径与分支文件诊断信息，不包含断言；断言由 `ParadoxGameManagerTest` 承担。
 *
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
        for (gameType in ParadoxGameType.getAllSpecific()) {
            val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)
            if (rootPath == null || !rootPath.isDirectory()) {
                println("Root path for ${gameType.title} [${gameType.id}]: (not found)")
                continue
            }
            printed++
            println("Root path for ${gameType.title} [${gameType.id}]: $rootPath")
            val executablePath = ParadoxGameManager.getExecutablePath(gameType, rootPath)
            val regularFile = executablePath?.isRegularFile() == true
            println("Executable path for ${gameType.title} [${gameType.id}]: $executablePath (regular file: $regularFile)")
        }
        Assume.assumeTrue("No installed Paradox game found in local environment", printed > 0)
    }

    @Test
    fun getBranchPath() {
        ChronicleAssume.includeLocalEnv()
        val service = SpecialPathServiceImpl()
        var printed = 0

        println("=== Game Branch Paths ===")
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
            println("Branch path for ${gameType.title} [${gameType.id}]: $branchPath (regular file: ${branchPath.isRegularFile()})")
        }
        Assume.assumeTrue("No installed Paradox game with branch file found in local environment", printed > 0)
    }

    // endregion
}
