package icu.windea.pls.lang.tools

import com.intellij.execution.CommandLineUtil
import com.intellij.execution.util.ExecUtil
import com.intellij.openapi.util.SystemInfo
import com.intellij.platform.util.coroutines.mapConcurrent
import icu.windea.pls.core.util.tupleOf
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.ParallelMethodRunner
import icu.windea.pls.test.collectMatrixFailures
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

        // 测试用模组信息：UI Overhaul Dynamic
        // Steam 创意工坊 steamId 与本地 mod 路径
        private val testModName = "UI Overhaul Dynamic"
        private val testModSteamId = "1623423360"
        // private val testModLocalPath = "${System.getProperty("user.home")}/Documents/Paradox Interactive/Stellaris/mod/ugc_${testModSteamId}.mod"
        // private val testModWorkshopPath = "D:/Program Files/Steam/steamapps/workshop/content/281990/$testModSteamId"

        // region Steam 与 SteamDB URL 拼接

        @Test
        fun getSteamGameStoreUrl() {
            collectMatrixFailures("getSteamGameStoreUrl matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        Assert.assertEquals(
                            "https://store.steampowered.com/app/${gameType.steamId}/",
                            service.getSteamGameStoreUrl(gameType.steamId),
                        )
                    }
                }
            }
        }

        @Test
        fun getSteamGameWorkshopUrl() {
            collectMatrixFailures("getSteamGameWorkshopUrl matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        Assert.assertEquals(
                            "https://steamcommunity.com/app/${gameType.steamId}/workshop/",
                            service.getSteamGameWorkshopUrl(gameType.steamId),
                        )
                    }
                }
            }
        }

        @Test
        fun getSteamWorkshopUrl() {
            Assert.assertEquals(
                "Workshop URL mismatch for $testModName [$testModSteamId]",
                "https://steamcommunity.com/sharedfiles/filedetails/?id=$testModSteamId",
                service.getSteamWorkshopUrl(testModSteamId),
            )
        }

        @Test
        fun getSteamGameStoreUrlInSteam() {
            collectMatrixFailures("getSteamGameStoreUrlInSteam matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        val url = service.getSteamGameStoreUrlInSteam(gameType.steamId)
                        Assert.assertEquals("steam://store/${gameType.steamId}", url)
                        Assert.assertTrue(service.isSteamUrl(url))
                    }
                }
            }
        }

        @Test
        fun getSteamGameWorkshopUrlInSteam() {
            collectMatrixFailures("getSteamGameWorkshopUrlInSteam matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        val url = service.getSteamGameWorkshopUrlInSteam(gameType.steamId)
                        Assert.assertEquals("steam://openurl/https://steamcommunity.com/app/${gameType.steamId}/workshop/", url)
                        Assert.assertTrue(service.isSteamUrl(url))
                    }
                }
            }
        }

        @Test
        fun getSteamWorkshopUrlInSteam() {
            val url = service.getSteamWorkshopUrlInSteam(testModSteamId)
            Assert.assertEquals(
                "Steam workshop URL mismatch for $testModName [$testModSteamId]",
                "steam://openurl/https://steamcommunity.com/sharedfiles/filedetails/?id=$testModSteamId",
                url,
            )
            Assert.assertTrue(service.isSteamUrl(url))
        }

        @Test
        fun getSteamGameLaunchUrl() {
            collectMatrixFailures("getSteamGameLaunchUrl matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        val url = service.getSteamGameLaunchUrl(gameType.steamId)
                        Assert.assertEquals("steam://launch/${gameType.steamId}", url)
                        Assert.assertTrue(service.isSteamUrl(url))
                    }
                }
            }
        }

        @Test
        fun getSteamDbAppUrl() {
            // SteamDB 对自动化请求返回 403，此处仅校验离线拼接；打印与说明见 SpecialUrlServicePrintTest
            collectMatrixFailures("getSteamDbAppUrl matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        Assert.assertEquals(
                            "https://steamdb.info/app/${gameType.steamId}/",
                            service.getSteamDbAppUrl(gameType.steamId),
                        )
                    }
                }
            }
        }

        // endregion

        // region Paradox Mods 与官网 URL 拼接

        @Test
        fun getParadoxModsGameUrl() {
            collectMatrixFailures("getParadoxModsGameUrl matrix") {
                for (gameType in gameTypes) {
                    val gameId = gameType.gameId.takeIf { it.isNotEmpty() } ?: continue
                    runCase(gameType.id) {
                        Assert.assertEquals(
                            "https://mods.paradoxplaza.com/games/$gameId",
                            service.getParadoxModsGameUrl(gameId),
                        )
                    }
                }
            }
        }

        @Test
        fun getParadoxModsModUrl() {
            // 使用 UI Overhaul Dynamic 的 Paradox Mods ID（同 steamId 均为数字 ID，此处用 steamId 演示格式）
            // 实际 Paradox Mods 模组 ID 通常与 Steam remoteId 不同；此条目演示 URL 格式的拼接
            val pdxModId = "4519" // 一个已知存在于 Paradox Mods 的模组 ID（来自之前验证）
            val pdxModName = "anime road to 56"
            Assert.assertEquals(
                "Paradox Mods URL mismatch for $pdxModName [$pdxModId]",
                "https://mods.paradoxplaza.com/mods/$pdxModId",
                service.getParadoxModsModUrl(pdxModId),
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
            collectMatrixFailures("getGameForumUrl matrix") {
                for ((gameType, expectedUrl) in expected) {
                    runCase(gameType.id) {
                        Assert.assertEquals(expectedUrl, service.getGameForumUrl(gameType))
                    }
                }
                runCase(ParadoxGameType.Core.id) {
                    Assert.assertThrows(UnsupportedOperationException::class.java) {
                        service.getGameForumUrl(ParadoxGameType.Core)
                    }
                }
            }
        }

        @Test
        fun getGameWikiUrl() {
            collectMatrixFailures("getGameWikiUrl matrix") {
                for (gameType in gameTypes) {
                    runCase(gameType.id) {
                        val expected = when (gameType) {
                            ParadoxGameType.Ir -> "https://imperator.paradoxwikis.com"
                            else -> "https://${gameType.id}.paradoxwikis.com"
                        }
                        Assert.assertEquals(expected, service.getGameWikiUrl(gameType))
                    }
                }
                runCase(ParadoxGameType.Core.id) {
                    Assert.assertThrows(UnsupportedOperationException::class.java) {
                        service.getGameWikiUrl(ParadoxGameType.Core)
                    }
                }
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
            collectMatrixFailures("createSystemCommandLine matrix") {
                for (url in urls) {
                    runCase(url) {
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
            }
        }

        // endregion
    }

    @RunWith(ParallelMethodRunner::class)
    class RemoteTests {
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
         * 检查 HTTP(S) URL 的响应状态码。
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

        private fun checkAccessibleOrTolerated(code: Int?): Boolean {
            if (code == null) return true // skipped (e.g. steam:// protocol)
            return code in 200..299 || code in toleratedStatusCodes
        }

        private companion object {
            /**
             * 可容忍的 HTTP 状态码：站点可达，但对自动化请求进行了拦截或限流。
             *
             * - `403`：拒绝访问，可能由 WAF/反爬策略触发。
             * - `427`：Paradox Wikis 对自动化请求返回的非标准反爬状态码。
             * - `429`：请求过多。
             * - `503`：服务暂时不可用，可能包含反爬挑战。
             */
            private val toleratedStatusCodes = setOf(403, 427, 429, 503)
        }

        // endregion

        // region 远端可达性探测

        @Test
        fun steamGameStoreUrl_reachable() {
            ChronicleAssume.includeRemote()

            val results = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val url = service.getSteamGameStoreUrl(gameType.steamId)
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }
            }
            collectMatrixFailures("Steam game store URLs reachability matrix") {
                for ((gameType, url, code) in results) {
                    runCase(gameType.id) {
                        Assert.assertTrue("URL is inaccessible: $url (HTTP $code)", checkAccessibleOrTolerated(code))
                    }
                }
            }
        }

        @Test
        fun steamGameWorkshopUrl_reachable() {
            ChronicleAssume.includeRemote()

            val results = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val url = service.getSteamGameWorkshopUrl(gameType.steamId)
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }
            }
            collectMatrixFailures("Steam game workshop URLs reachability matrix") {
                for ((gameType, url, code) in results) {
                    runCase(gameType.id) {
                        Assert.assertTrue("URL is inaccessible: $url (HTTP $code)", checkAccessibleOrTolerated(code))
                    }
                }
            }
        }

        @Test
        fun steamWorkshopUrl_reachable() {
            ChronicleAssume.includeRemote()

            val url = service.getSteamWorkshopUrl(testModSteamId)
            val code = checkUrl(url)
            Assert.assertTrue(
                "Steam workshop item URL is inaccessible for $testModName [$testModSteamId]: $url (HTTP $code)",
                checkAccessibleOrTolerated(code),
            )
        }

        // SteamDB 对自动化请求返回 403，远端打印与说明见 SpecialUrlServicePrintTest

        @Test
        fun paradoxModsGameUrl_reachable() {
            ChronicleAssume.includeRemote()

            val results = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val gameId = gameType.gameId.takeIf { it.isNotEmpty() } ?: return@mapConcurrent null
                    val url = service.getParadoxModsGameUrl(gameId)
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }.filterNotNull()
            }
            collectMatrixFailures("Paradox Mods game URLs reachability matrix") {
                for ((gameType, url, code) in results) {
                    runCase(gameType.id) {
                        Assert.assertTrue("URL is inaccessible: $url (HTTP $code)", checkAccessibleOrTolerated(code))
                    }
                }
            }
        }

        @Test
        fun paradoxModsModUrl_reachable() {
            ChronicleAssume.includeRemote()

            // 使用 UI Overhaul Dynamic 的 Paradox Mods ID（同 steamId 均为数字 ID，此处用 steamId 演示格式）
            // 实际 Paradox Mods 模组 ID 通常与 Steam remoteId 不同；此条目演示 URL 格式的可访问性
            val pdxModId = "4519" // 一个已知存在于 Paradox Mods 的模组 ID（来自之前验证）
            val pdxModName = "anime road to 56"
            val url = service.getParadoxModsModUrl(pdxModId)
            val code = checkUrl(url)
            Assert.assertTrue(
                "Paradox Mods mod URL is inaccessible for $pdxModName [$pdxModId]: $url (HTTP $code)",
                checkAccessibleOrTolerated(code),
            )
        }

        @Test
        fun gameForumUrl_reachable() {
            ChronicleAssume.includeRemote()

            val results = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val url = service.getGameForumUrl(gameType) ?: return@mapConcurrent null
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }.filterNotNull()
            }
            collectMatrixFailures("Game forum URLs reachability matrix") {
                for ((gameType, url, code) in results) {
                    runCase(gameType.id) {
                        Assert.assertTrue("URL is inaccessible: $url (HTTP $code)", checkAccessibleOrTolerated(code))
                    }
                }
            }
        }

        @Test
        fun gameWikiUrl_reachable() {
            ChronicleAssume.includeRemote()

            val results = runBlocking {
                gameTypes.mapConcurrent { gameType ->
                    val url = service.getGameWikiUrl(gameType)
                    val code = checkUrl(url)
                    tupleOf(gameType, url, code)
                }
            }
            collectMatrixFailures("Game wiki URLs reachability matrix") {
                for ((gameType, url, code) in results) {
                    runCase(gameType.id) {
                        Assert.assertTrue("URL is inaccessible: $url (HTTP $code)", checkAccessibleOrTolerated(code))
                    }
                }
            }
        }

        // endregion
    }
}
