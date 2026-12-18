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
class ParadoxGameManagerTest {
    // region compareGameVersion

    @Test
    fun compareGameVersion() {
        val cases = listOf(
            Triple("3.3", "3.3", 0),
            Triple("3.3", "3.4", -1),
            Triple("3.3", "3.2", 1),
            Triple("3.3", "3.3.", 0),
            Triple("3.3", "3.3.0", -1),
            Triple("3.3", "3.3.1", -1),
            Triple("3.3.0", "3.3.1", -1),
            Triple("3.3.0", "3.3.*", 0),
            Triple("3.3", "3.3.*", 0),
            Triple("3.3", "3.4.*", -1),
            Triple("3.3", "3.2.*", 1),
            Triple("3.14", "3.6", 1),
            Triple("3.14", "3.6.1", 1),
            Triple("3.99.1 beta", "3.99.1 beta", 0),
            Triple("3.99.1 beta", "3.99.1  beta", 0),
            Triple("3.99.1", "3.99.1 beta", 1),
            Triple("3.99.8 beta", "3.99.1 beta", 1),
        )
        collectMatrixFailures("compareGameVersion matrix") {
            for ((version1, version2, expectedSign) in cases) {
                runCase("$version1 vs $version2 -> $expectedSign") {
                    val actual = ParadoxGameManager.compareGameVersion(version1, version2)
                    when {
                        expectedSign == 0 -> Assert.assertEquals(0, actual)
                        expectedSign < 0 -> Assert.assertTrue("Expected $version1 < $version2, but was $actual", actual < 0)
                        else -> Assert.assertTrue("Expected $version1 > $version2, but was $actual", actual > 0)
                    }
                }
            }
        }
    }

    // endregion

    // region 本地游戏路径与分支文件

    @Test
    fun getExecutablePath_localEnv() {
        ChronicleAssume.includeLocalEnv()
        val service = SpecialPathServiceImpl()
        var checked = 0

        collectMatrixFailures("getExecutablePath localEnv matrix") {
            for (gameType in ParadoxGameType.getAllSpecific()) {
                val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)?.takeIf { it.isDirectory() } ?: continue
                checked++
                runCase(gameType.id) {
                    val executablePath = ParadoxGameManager.getExecutablePath(gameType, rootPath)
                    Assert.assertNotNull("Executable path for ${gameType.title} [${gameType.id}] at $rootPath: (unknown)", executablePath)
                    Assert.assertTrue(
                        "Executable path for ${gameType.title} [${gameType.id}] is not a regular file: $executablePath",
                        executablePath!!.isRegularFile(),
                    )
                }
            }
        }
        Assume.assumeTrue("No installed Paradox game found in local environment", checked > 0)
    }

    @Test
    fun getBranchPath_localEnv() {
        ChronicleAssume.includeLocalEnv()
        val service = SpecialPathServiceImpl()
        var checked = 0

        collectMatrixFailures("getBranchPath localEnv matrix") {
            for (gameType in ParadoxGameType.getAllSpecific()) {
                val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)?.takeIf { it.isDirectory() } ?: continue
                val branchPath = ParadoxGameManager.getBranchPath(gameType, rootPath) ?: continue
                checked++
                runCase(gameType.id) {
                    Assert.assertTrue(
                        "Branch path for ${gameType.title} [${gameType.id}] is not a regular file: $branchPath",
                        branchPath.isRegularFile(),
                    )
                }
            }
        }
        Assume.assumeTrue("No installed Paradox game with branch file found in local environment", checked > 0)
    }

    // endregion
}
