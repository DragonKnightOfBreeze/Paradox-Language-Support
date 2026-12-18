package icu.windea.pls.lang.analysis

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.tools.SpecialPathService
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.io.path.isDirectory

/**
 * 仅用于格式化打印本地游戏元数据诊断信息，不包含断言；断言由 `ParadoxAnalysisServiceTest` 承担。
 *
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
        for (gameType in ParadoxGameType.getAllSpecific()) {
            val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)
            if (rootPath == null || !rootPath.isDirectory()) {
                println("Root path for ${gameType.title} [${gameType.id}]: (not found)")
                continue
            }
            printed++
            println("Root path for ${gameType.title} [${gameType.id}]: $rootPath")
            val rootMetadata = ParadoxAnalysisService.getRootMetadata(rootPath)
            println("Root metadata for ${gameType.title} [${gameType.id}]: $rootMetadata")
        }
        Assume.assumeTrue("No installed Paradox game found in local environment", printed > 0)
    }

    // endregion
}
