package icu.windea.pls.lang.tools

import com.intellij.platform.util.coroutines.mapConcurrent
import icu.windea.pls.core.util.tupleOf
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.ParallelMethodRunner
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URI

/**
 * 仅用于格式化打印 URL 诊断信息，不包含断言；URL 可达性断言由 `SpecialUrlServiceTest` 承担。
 *
 * @see SpecialUrlService
 * @see SpecialUrlServiceImpl
 */
@RunWith(ParallelMethodRunner::class)
@Suppress("UnstableApiUsage")
class SpecialUrlServicePrintTest {
    private val service = SpecialUrlServiceImpl()
    private val gameTypes = ParadoxGameType.getAllSpecific()

    // 测试用模组信息：UI Overhaul Dynamic
    // Steam 创意工坊 steamId 与本地 mod 路径
    private val testModName = "UI Overhaul Dynamic"
    private val testModSteamId = "1623423360"
    // private val testModLocalPath = "${System.getProperty("user.home")}/Documents/Paradox Interactive/Stellaris/mod/ugc_${testModSteamId}.mod"
    // private val testModWorkshopPath = "D:/Program Files/Steam/steamapps/workshop/content/281990/$testModSteamId"

    // region 辅助方法

    /**
     * 检查 HTTP(S) URL 的响应状态码，仅用于打印诊断信息。
     *
     * @return HTTP 状态码；steam:// 协议等无需校验的链接返回 `null`；请求失败或不可达返回 `-1`
     */
    private fun checkUrl(url: String): Int? {
        if (service.isSteamUrl(url)) return null // steam:// 协议，跳过 HTTP 校验
        var conn: HttpURLConnection? = null
        return try {
            conn = URI(url).toURL().openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.instanceFollowRedirects = true
            conn.connect()
            conn.responseCode
        } catch (_: Exception) {
            -1
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * 打印 URL 条目，格式化输出名称、辅助 ID、URL，以及可访问性状态。
     */
    private fun printUrlEntry(label: String, id: String?, url: String, statusCode: Int?) {
        val idPart = if (id != null) " [$id]" else ""
        val statusPart = when {
            statusCode == null -> " (steam:// or skipped)"
            statusCode in 200..299 -> " (accessible, $statusCode)"
            statusCode < 0 -> " (request failed or unreachable)"
            statusCode in toleratedStatusCodes -> " (blocked or rate-limited, $statusCode)"
            else -> " (inaccessible, $statusCode)"
        }
        println("  $label$idPart: $url$statusPart")
    }

    private companion object {
        /**
         * 用于打印诊断标签的 HTTP 状态码：站点可达，但对自动化请求进行了拦截或限流。
         *
         * - `403`：拒绝访问，可能由 WAF/反爬策略触发。
         * - `427`：Paradox Wikis 对自动化请求返回的非标准反爬状态码。
         * - `429`：请求过多。
         * - `503`：服务暂时不可用，可能包含反爬挑战。
         */
        private val toleratedStatusCodes = setOf(403, 427, 429, 503)
    }

    // endregion

    // region Steam 游戏链接（网页）

    @Test
    fun getSteamGameStoreUrl() {
        ChronicleAssume.includeRemote()

        println("=== Steam Game Store URLs (website) ===")
        val results = runBlocking {
            gameTypes.mapConcurrent { gameType ->
                val url = service.getSteamGameStoreUrl(gameType.steamId)
                tupleOf(gameType, url, checkUrl(url))
            }
        }
        for ((gameType, url, code) in results) {
            printUrlEntry(gameType.title, gameType.id, url, code)
        }
    }

    @Test
    fun getSteamGameWorkshopUrl() {
        ChronicleAssume.includeRemote()

        println("=== Steam Game Workshop URLs (website) ===")
        val results = runBlocking {
            gameTypes.mapConcurrent { gameType ->
                val url = service.getSteamGameWorkshopUrl(gameType.steamId)
                tupleOf(gameType, url, checkUrl(url))
            }
        }
        for ((gameType, url, code) in results) {
            printUrlEntry(gameType.title, gameType.id, url, code)
        }
    }

    @Test
    fun getSteamWorkshopUrl() {
        ChronicleAssume.includeRemote()

        println("=== Steam Workshop Item URLs (website) ===")
        val url = service.getSteamWorkshopUrl(testModSteamId)
        printUrlEntry(testModName, testModSteamId, url, checkUrl(url))
    }

    // endregion

    // region Steam 游戏链接（Steam 客户端协议）

    @Test
    fun getSteamGameStoreUrlInSteam() {
        println("=== Steam Game Store URLs (steam://) ===")
        for (gameType in gameTypes) {
            val url = service.getSteamGameStoreUrlInSteam(gameType.steamId)
            printUrlEntry(gameType.title, gameType.id, url, null)
        }
    }

    @Test
    fun getSteamGameWorkshopUrlInSteam() {
        println("=== Steam Game Workshop URLs (steam://) ===")
        for (gameType in gameTypes) {
            val url = service.getSteamGameWorkshopUrlInSteam(gameType.steamId)
            printUrlEntry(gameType.title, gameType.id, url, null)
        }
    }

    @Test
    fun getSteamWorkshopUrlInSteam() {
        println("=== Steam Workshop Item URLs (steam://) ===")
        val url = service.getSteamWorkshopUrlInSteam(testModSteamId)
        printUrlEntry(testModName, testModSteamId, url, null)
    }

    @Test
    fun getSteamGameLaunchUrl() {
        println("=== Steam Game Launch URLs (steam://) ===")
        for (gameType in gameTypes) {
            val url = service.getSteamGameLaunchUrl(gameType.steamId)
            printUrlEntry(gameType.title, gameType.id, url, null)
        }
    }

    // endregion

    // region SteamDB 链接

    @Test
    fun getSteamDbAppUrl() {
        ChronicleAssume.includeRemote()

        println("=== SteamDB App URLs ===")
        // SteamDB 对自动化请求返回 403，只打印、不拨测
        for (gameType in gameTypes) {
            val url = service.getSteamDbAppUrl(gameType.steamId)
            println("  ${gameType.title} [${gameType.id}]: $url (check skipped: SteamDB blocks automated requests)")
        }
    }

    // endregion

    // region Paradox Mods 链接

    @Test
    fun getParadoxModsGameUrl() {
        ChronicleAssume.includeRemote()

        println("=== Paradox Mods Game URLs ===")
        val results = runBlocking {
            gameTypes.mapConcurrent { gameType ->
                val gameId = gameType.gameId.takeIf { it.isNotEmpty() } ?: return@mapConcurrent null
                val url = service.getParadoxModsGameUrl(gameId)
                tupleOf(gameType, url, checkUrl(url))
            }.filterNotNull()
        }
        for ((gameType, url, code) in results) {
            printUrlEntry(gameType.title, gameType.id, url, code)
        }
    }

    @Test
    fun getParadoxModsModUrl() {
        ChronicleAssume.includeRemote()

        println("=== Paradox Mods Mod URLs ===")
        // 使用 UI Overhaul Dynamic 的 Paradox Mods ID（同 steamId 均为数字 ID，此处用 steamId 演示格式）
        // 实际 Paradox Mods 模组 ID 通常与 Steam remoteId 不同；此条目演示 URL 格式的可访问性
        val pdxModId = "4519" // 一个已知存在于 Paradox Mods 的模组 ID（来自之前验证）
        val pdxModName = "anime road to 56"
        val url = service.getParadoxModsModUrl(pdxModId)
        printUrlEntry(pdxModName, pdxModId, url, checkUrl(url))
    }

    // endregion

    // region 官网相关链接

    @Test
    fun getGameForumUrl() {
        ChronicleAssume.includeRemote()

        println("=== Game Forum URLs ===")
        val results = runBlocking {
            gameTypes.mapConcurrent { gameType ->
                val url = service.getGameForumUrl(gameType) ?: return@mapConcurrent null
                tupleOf(gameType, url, checkUrl(url))
            }.filterNotNull()
        }
        for ((gameType, url, code) in results) {
            printUrlEntry(gameType.title, gameType.id, url, code)
        }
    }

    @Test
    fun getGameWikiUrl() {
        ChronicleAssume.includeRemote()

        println("=== Game Wiki URLs ===")
        val results = runBlocking {
            gameTypes.mapConcurrent { gameType ->
                val url = service.getGameWikiUrl(gameType)
                tupleOf(gameType, url, checkUrl(url))
            }
        }
        for ((gameType, url, code) in results) {
            printUrlEntry(gameType.title, gameType.id, url, code)
        }
    }

    // endregion
}
