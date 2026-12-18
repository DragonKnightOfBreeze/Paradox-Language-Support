package icu.windea.pls.lang.tools

import com.intellij.execution.CommandLineUtil
import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.configurations.PathEnvironmentVariableUtil
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.execution.util.ExecUtil
import com.intellij.ide.BrowserUtil
import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.model.ParadoxGameType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.awt.datatransfer.StringSelection

class SpecialUrlServiceImpl : SpecialUrlService {
    private val logger = thisLogger()

    override fun getSteamGameStoreUrl(steamId: String): String {
        return "https://store.steampowered.com/app/$steamId/"
    }

    override fun getSteamGameWorkshopUrl(steamId: String): String {
        return "https://steamcommunity.com/app/$steamId/workshop/"
    }

    override fun getSteamWorkshopUrl(steamId: String): String {
        return "https://steamcommunity.com/sharedfiles/filedetails/?id=$steamId"
    }

    override fun getSteamGameStoreUrlInSteam(steamId: String): String {
        return "steam://store/$steamId"
    }

    override fun getSteamGameWorkshopUrlInSteam(steamId: String): String {
        return "steam://openurl/https://steamcommunity.com/app/$steamId/workshop/"
    }

    override fun getSteamWorkshopUrlInSteam(steamId: String): String {
        return "steam://openurl/https://steamcommunity.com/sharedfiles/filedetails/?id=$steamId"
    }

    override fun getSteamGameLaunchUrl(steamId: String): String {
        return "steam://launch/$steamId"
    }

    override fun getSteamDbAppUrl(steamId: String): String {
        // e.g., https://steamdb.info/app/281990/
        return "https://steamdb.info/app/$steamId/"
    }

    override fun getParadoxModsGameUrl(gameId: String): String {
        // e.g., https://mods.paradoxplaza.com/games/stellaris
        return "https://mods.paradoxplaza.com/games/$gameId"
    }

    override fun getParadoxModsModUrl(remoteId: String): String {
        // e.g., https://mods.paradoxplaza.com/mods/12345/Any
        return "https://mods.paradoxplaza.com/mods/$remoteId"
    }

    override fun getGameForumUrl(gameType: ParadoxGameType): String? {
        // e.g.,
        // - https://forum.paradoxplaza.com/forum/forums/stellaris.900/
        if (gameType == ParadoxGameType.Core) throw UnsupportedOperationException()
        return when (gameType) {
            ParadoxGameType.Stellaris -> "https://forum.paradoxplaza.com/forum/forums/stellaris.900/"
            ParadoxGameType.Ck3 -> "https://forum.paradoxplaza.com/forum/forums/crusader-kings-iii.1059/"
            ParadoxGameType.Eu4 -> "https://forum.paradoxplaza.com/forum/forums/europa-universalis-iv.731/"
            ParadoxGameType.Eu5 -> "https://forum.paradoxplaza.com/forum/forums/europa-universalis-v.1171/"
            ParadoxGameType.Hoi4 -> "https://forum.paradoxplaza.com/forum/forums/hearts-of-iron-iv.844/"
            ParadoxGameType.Ir -> "https://forum.paradoxplaza.com/forum/forums/imperator-rome.1008/"
            ParadoxGameType.Vic3 -> "https://forum.paradoxplaza.com/forum/forums/victoria-3.1095/"
            else -> null
        }
    }

    override fun getGameWikiUrl(gameType: ParadoxGameType): String {
        // e.g.,
        // - https://stellaris.paradoxwikis.com
        // - https://stellaris.paradoxwikis.com/Stellaris_Wiki
        if (gameType == ParadoxGameType.Core) throw UnsupportedOperationException()
        return when (gameType) {
            ParadoxGameType.Ir -> "https://imperator.paradoxwikis.com"
            else -> "https://${gameType.id}.paradoxwikis.com"
        }
    }

    override fun isSteamUrl(url: String): Boolean {
        return url.trimStart().startsWith("steam://", ignoreCase = true)
    }

    override fun openUrl(url: String, project: Project?) {
        val targetUrl = url.trim { it <= ' ' }
        if (targetUrl.isEmpty()) return

        // NOTE 2.1.7 [compatibility] Since IDEA-261, `BrowserUtil` via `Desktop.browse` fails to launch `steam://` on Windows.
        // Platform-wide calls are handled by `BrowserLauncherApplessCodeInjector`; keep direct routing here as fallback if injection is unavailable.
        if (isCustomUrl(targetUrl)) {
            openCustomUrl(targetUrl, project)
            return
        }

        if (project != null && BrowserUtil.isAbsoluteURL(targetUrl)) {
            BrowserUtil.browse(targetUrl, project)
        } else {
            BrowserUtil.open(targetUrl)
        }
    }

    override fun isCustomUrl(url: String): Boolean {
        // enough now
        return isSteamUrl(url)
    }

    override fun openCustomUrl(url: String, project: Project?) {
        val targetUrl = url.trim { it <= ' ' }
        if (targetUrl.isEmpty()) return

        // Always launch OS protocol handler via system command (never delegate back to `BrowserUtil` to avoid recursion)
        val coroutineScope = if (project != null) ChronicleFacade.getCoroutineScope(project) else ChronicleFacade.getCoroutineScope()
        coroutineScope.launch(Dispatchers.IO) {
            openUrlWithSystemCommand(targetUrl)
        }
    }

    internal fun createSystemCommandLine(url: String): GeneralCommandLine? {
        // see: com.intellij.ide.browsers.BrowserLauncherAppless.openWithDefaultBrowserCommand
        val command = when {
            SystemInfo.isWindows -> listOf(CommandLineUtil.getWinShellName(), "/c", "start", GeneralCommandLine.inescapableQuote(""))
            SystemInfo.isMac -> listOf(ExecUtil.openCommandPath)
            PathEnvironmentVariableUtil.isOnPath("xdg-open") -> listOf("xdg-open")
            else -> null
        } ?: return null
        return GeneralCommandLine(command).withParameters(url)
    }

    private fun openUrlWithSystemCommand(url: String) {
        val commandLine = createSystemCommandLine(url)
        if (commandLine == null) {
            logger.warn("Unfortunately, the IDE doesn't know how to launch the default browser on this system.")
            return
        }
        logger.debug { "Trying to open url with system command: $url" }
        logger.debug { "Running system command: ${commandLine.commandLineString}" }
        try {
            val output = CapturingProcessHandler.Silent(commandLine).runProcess(10000, false)
            if (!output.checkSuccess(logger) && output.exitCode == 1) {
                val error = output.stderrLines.firstOrNull()
                if (!error.isNullOrEmpty()) logger.warn(error)
            }
        } catch (e: ExecutionException) {
            logger.warn("Failed to run system command: ${commandLine.commandLineString}")
            logger.warn(e.message, e)
        }
    }

    override fun copyUrl(url: String) {
        CopyPasteManager.getInstance().setContents(StringSelection(url))
    }
}
