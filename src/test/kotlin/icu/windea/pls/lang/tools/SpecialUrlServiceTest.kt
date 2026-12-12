package icu.windea.pls.lang.tools

import com.intellij.execution.CommandLineUtil
import com.intellij.execution.util.ExecUtil
import com.intellij.openapi.util.SystemInfo
import com.intellij.platform.util.coroutines.mapConcurrent
import icu.windea.pls.core.util.tupleOf
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.ParallelMethodRunner
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URI

/**
 * @see SpecialUrlService
 * @see SpecialUrlServiceImpl
 */
@RunWith(Enclosed::class)
@Suppress("UnstableApiUsage")
class SpecialUrlServiceTest {
    class OfflineTests {
        private val service = SpecialUrlServiceImpl()
        private val gameTypes = ParadoxGameType.getAllSpecific()
        private val testWorkshopItemId = "1623423360"

        // region Steam 与 SteamDB URL 拼接

        @Test
        fun getSteamGameStoreUrl() {
            for (gameType in gameTypes) {
                Assert.assertEquals(
                    "https://store.steampowered.com/app/${gameType.steamId}/",
                    service.getSteamGameStoreUrl(gameType.steamId),
                )
            }
        }

        @Test
        fun getSteamGameWorkshopUrl() {
            for (gameType in gameTypes) {
                Assert.assertEquals(
                    "https://steamcommunity.com/app/${gameType.steamId}/workshop/",
                    service.getSteamGameWorkshopUrl(gameType.steamId),
                )
            }
        }

        @Test
        fun getSteamWorkshopUrl() {
            Assert.assertEquals(
                "https://steamcommunity.com/sharedfiles/filedetails/?id=$testWorkshopItemId",
                service.getSteamWorkshopUrl(testWorkshopItemId),
            )
        }

        @Test
        fun getSteamGameStoreUrlInSteam() {
            for (gameType in gameTypes) {
                val url = service.getSteamGameStoreUrlInSteam(gameType.steamId)
                Assert.assertEquals("steam://store/${gameType.steamId}", url)
                Assert.assertTrue(service.isSteamUrl(url))
            }
        }

        @Test
        fun getSteamGameWorkshopUrlInSteam() {
            for (gameType in gameTypes) {
                val url = service.getSteamGameWorkshopUrlInSteam(gameType.steamId)
                Assert.assertEquals("steam://openurl/https://steamcommunity.com/app/${gameType.steamId}/workshop/", url)
                Assert.assertTrue(service.isSteamUrl(url))
            }
        }

        @Test
        fun getSteamWorkshopUrlInSteam() {
            val url = service.getSteamWorkshopUrlInSteam(testWorkshopItemId)
            Assert.assertEquals("steam://openurl/https://steamcommunity.com/sharedfiles/filedetails/?id=$testWorkshopItemId", url)
            Assert.assertTrue(service.isSteamUrl(url))
        }

        @Test
        fun getSteamGameLaunchUrl() {
            for (gameType in gameTypes) {
                val url = service.getSteamGameLaunchUrl(gameType.steamId)
                Assert.assertEquals("steam://launch/${gameType.steamId}", url)
                Assert.assertTrue(service.isSteamUrl(url))
            }
        }

        @Test
        fun getSteamDbAppUrl() {
            for (gameType in gameTypes) {
                Assert.assertEquals(
                    "https://steamdb.info/app/${gameType.steamId}/",
                    service.getSteamDbAppUrl(gameType.steamId),
                )
            }
        }

        // endregion

        // region Paradox Mods 与官网 URL 拼接

        @Test
        fun getParadoxModsGameUrl() {
            for (gameType in gameTypes) {
                val gameId = gameType.gameId.takeIf { it.isNotEmpty() } ?: continue
                Assert.assertEquals(
                    "https://mods.paradoxplaza.com/games/$gameId",
                    service.getParadoxModsGameUrl(gameId),
                )
            }
        }

        @Test
        fun getParadoxModsModUrl() {
            Assert.assertEquals(
                "https://mods.paradoxplaza.com/mods/4519",
                service.getParadoxModsModUrl("4519"),
            )
        }

        @Test
        fun getGameForumUrl() {
            val expected = mapOf(
                ParadoxGameType.Stellaris to "https://forum.paradoxplaza.com/forum/forums/stellaris.900/",
                ParadoxGameType.Ck3 to "https://forum.paradoxplaza.com/forum/forums/crusader-kings-iii.1059/",
                ParadoxGameType.Eu4 to "https://forum.paradoxplaza.com/forum/forums/europa-universalis-iv.731/",
                ParadoxGameType.Eu5 to "https://forum.paradoxplaza.com/forum/forums/europa-universalis-v.1171/",
                ParadoxGameType.Hoi4 to "https://forum.paradoxplaza.com/forum/forums/hearts-of-iron-iv.844/",
                ParadoxGameType.Ir to "https://forum.paradoxplaza.com/forum/forums/imperator-rome.1008/",
                ParadoxGameType.Vic3 to "https://forum.paradoxplaza.com/forum/forums/victoria-3.1095/",
            )
            for ((gameType, expectedUrl) in expected) {
                Assert.assertEquals(expectedUrl, service.getGameForumUrl(gameType))
            }
            Assert.assertThrows(UnsupportedOperationException::class.java) {
                service.getGameForumUrl(ParadoxGameType.Core)
            }
        }

        @Test
        fun getGameWikiUrl() {
            for (gameType in gameTypes) {
                val expected = when (gameType) {
                    ParadoxGameType.Ir -> "https://imperator.paradoxwikis.com"
                    else -> "https://${gameType.id}.paradoxwikis.com"
                }
                Assert.assertEquals(expected, service.getGameWikiUrl(gameType))
            }
            Assert.assertThrows(UnsupportedOperationException::class.java) {
                service.getGameWikiUrl(ParadoxGameType.Core)
            }
        }

        // endregion

        // region 自定义协议判断与系统命令构建

        @Test
        fun isSteamUrl_and_isCustomUrl() {
            Assert.assertTrue(service.isSteamUrl("steam://store/281990"))
            Assert.assertTrue(service.isSteamUrl("steam://openurl/https://steamcommunity.com/sharedfiles/filedetails/?id=1623423360"))
            Assert.assertTrue(service.isSteamUrl("steam://launch/281990"))
            Assert.assertTrue(service.isSteamUrl("STEAM://store/281990"))
            Assert.assertTrue(service.isSteamUrl("  Steam://Launch/281990  "))

            Assert.assertTrue(service.isCustomUrl("steam://store/281990"))
            Assert.assertTrue(service.isCustomUrl("  STEAM://openurl/https://steamcommunity.com/app/281990/workshop/"))

            Assert.assertFalse(service.isSteamUrl("https://store.steampowered.com/app/281990/"))
            Assert.assertFalse(service.isSteamUrl("mailto:test@example.com"))
            Assert.assertFalse(service.isSteamUrl("steam:store/281990"))
            Assert.assertFalse(service.isSteamUrl(""))
            Assert.assertFalse(service.isSteamUrl("   "))

            Assert.assertFalse(service.isCustomUrl("https://store.steampowered.com/app/281990/"))
            Assert.assertFalse(service.isCustomUrl(""))
        }

        @Test
        fun createSystemCommandLine() {
            val urls = listOf(
                "steam://store/281990",
                "steam://openurl/https://steamcommunity.com/sharedfiles/filedetails/?id=1623423360",
                "steam://launch/281990",
            )
            for (url in urls) {
                val commandLine = service.createSystemCommandLine(url)
                if (SystemInfo.isWindows) {
                    Assert.assertNotNull(commandLine)
                    Assert.assertEquals(CommandLineUtil.getWinShellName(), commandLine!!.exePath)
                    Assert.assertTrue(commandLine.parametersList.list.containsAll(listOf("/c", "start", url)))
                } else if (SystemInfo.isMac) {
                    Assert.assertNotNull(commandLine)
                    Assert.assertEquals(ExecUtil.openCommandPath, commandLine!!.exePath)
                    Assert.assertEquals(listOf(url), commandLine.parametersList.list)
                } else if (commandLine != null) {
                    Assert.assertEquals("xdg-open", commandLine.exePath)
                    Assert.assertEquals(listOf(url), commandLine.parametersList.list)
                }
            }
        }

        // endregion
    }

    @RunWith(ParallelMethodRunner::class)
    class RemoteTests {
        private val service = SpecialUrlServiceImpl()
        private val gameTypes = ParadoxGameType.getAllSpecific()
        private val testWorkshopItemId = "1623423360"

        // region 辅助方法

        private fun checkUrl(url: String): Int {
            if (service.isSteamUrl(url)) return -1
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

        private fun checkAccessibleOrTolerated(code: Int): Boolean {
            return code in 200..299 || code < 0 || code in toleratedStatusCodes
        }

        private companion object {
            /**
             * 可容忍的 HTTP 状态码：站点可达，但对自动化请求进行了拦截或限流。
             */
            private val toleratedStatusCodes = setOf(403, 427, 429, 503)
        }

        // endregion

        // region 远端可达性探测

        @Test
        fun steamGameStoreUrl_reachable() {
            ChronicleAssume.includeRemote()

            val failed = mutableListOf<String>()
            val tuple = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val url = service.getSteamGameStoreUrl(gameType.steamId)
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }
            }
            for ((gameType, url, code) in tuple) {
                if (!checkAccessibleOrTolerated(code)) failed += "${gameType.id}: $url (HTTP $code)"
            }
            if (failed.isNotEmpty()) Assert.fail("Some Steam game store URLs are inaccessible:\n${failed.joinToString("\n")}")
        }

        @Test
        fun steamGameWorkshopUrl_reachable() {
            ChronicleAssume.includeRemote()

            val failed = mutableListOf<String>()
            val tuple = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val url = service.getSteamGameWorkshopUrl(gameType.steamId)
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }
            }
            for ((gameType, url, code) in tuple) {
                if (!checkAccessibleOrTolerated(code)) failed += "${gameType.id}: $url (HTTP $code)"
            }
            if (failed.isNotEmpty()) Assert.fail("Some Steam game workshop URLs are inaccessible:\n${failed.joinToString("\n")}")
        }

        @Test
        fun steamWorkshopUrl_reachable() {
            ChronicleAssume.includeRemote()

            val url = service.getSteamWorkshopUrl(testWorkshopItemId)
            val code = checkUrl(url)
            Assert.assertTrue("Steam workshop item URL is inaccessible: $url (HTTP $code)", checkAccessibleOrTolerated(code))
        }

        @Test
        fun paradoxModsGameUrl_reachable() {
            ChronicleAssume.includeRemote()

            val failed = mutableListOf<String>()
            val tuple = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val gameId = gameType.gameId.takeIf { it.isNotEmpty() } ?: return@mapConcurrent null
                    val url = service.getParadoxModsGameUrl(gameId)
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }.filterNotNull()
            }
            for ((gameType, url, code) in tuple) {
                if (!checkAccessibleOrTolerated(code)) failed += "${gameType.id}: $url (HTTP $code)"
            }
            if (failed.isNotEmpty()) Assert.fail("Some Paradox Mods game URLs are inaccessible:\n${failed.joinToString("\n")}")
        }

        @Test
        fun paradoxModsModUrl_reachable() {
            ChronicleAssume.includeRemote()

            val url = service.getParadoxModsModUrl("4519")
            val code = checkUrl(url)
            Assert.assertTrue("Paradox Mods mod URL is inaccessible: $url (HTTP $code)", checkAccessibleOrTolerated(code))
        }

        @Test
        fun gameForumUrl_reachable() {
            ChronicleAssume.includeRemote()

            val failed = mutableListOf<String>()
            val tuple = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val url = service.getGameForumUrl(gameType) ?: return@mapConcurrent null
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }.filterNotNull()
            }
            for ((gameType, url, code) in tuple) {
                if (!checkAccessibleOrTolerated(code)) failed += "${gameType.id}: $url (HTTP $code)"
            }
            if (failed.isNotEmpty()) Assert.fail("Some game forum URLs are inaccessible:\n${failed.joinToString("\n")}")
        }

        @Test
        fun gameWikiUrl_reachable() {
            ChronicleAssume.includeRemote()

            val failed = mutableListOf<String>()
            val tuple = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val url = service.getGameWikiUrl(gameType)
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }
            }
            for ((gameType, url, code) in tuple) {
                if (!checkAccessibleOrTolerated(code)) failed += "${gameType.id}: $url (HTTP $code)"
            }
            if (failed.isNotEmpty()) Assert.fail("Some game wiki URLs are inaccessible:\n${failed.joinToString("\n")}")
        }

        // endregion
    }
}
