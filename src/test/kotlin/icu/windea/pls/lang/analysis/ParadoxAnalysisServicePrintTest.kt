package icu.windea.pls.lang.analysis

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.tools.SpecialPathService
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.io.path.isDirectory

/**
 * @see ParadoxAnalysisService
 */
@RunWith(JUnit4::class)
class ParadoxAnalysisServicePrintTest : BasePlatformTestCase() {
    // region 本地游戏元数据打印

    @Test
    fun getRootMetadata() {
        ChronicleAssume.includeLocalEnv()
        val service = SpecialPathService.getInstance()
        var printed = 0

        println("=== Root Metadata ===")
        collectMatrixFailures("getRootMetadata print matrix") {
            for (gameType in ParadoxGameType.getAllSpecific()) {
                val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)
                if (rootPath == null || !rootPath.isDirectory()) {
                    println("Root path for ${gameType.title} [${gameType.id}]: (not found)")
                    continue
                }
                printed++
                println("Root path for ${gameType.title} [${gameType.id}]: $rootPath")
                runCase(gameType.id) {
                    val rootMetadata = ParadoxAnalysisService.getRootMetadata(rootPath)
                    println("Root metadata for ${gameType.title} [${gameType.id}]: $rootMetadata")
                    Assert.assertNotNull("Root metadata for ${gameType.title} [${gameType.id}] at $rootPath: (unknown)", rootMetadata)
                }
            }
        }
        Assume.assumeTrue("No installed Paradox game found in local environment", printed > 0)
    }

    // endregion
}
