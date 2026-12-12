package icu.windea.pls.lang.tools

import com.intellij.ide.actions.RevealFileAction
import com.intellij.openapi.Disposable
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.util.SystemInfo
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.core.util.io.clean
import icu.windea.pls.core.util.io.parsePath
import icu.windea.pls.core.util.io.toPath
import icu.windea.pls.core.util.system.WindowsRegistryService
import icu.windea.pls.model.ParadoxGameType
import kotlinx.coroutines.launch
import java.awt.datatransfer.StringSelection
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.Path
import kotlin.io.path.isDirectory

class SpecialPathServiceImpl private constructor(
    private val userHomeProvider: () -> String,
    private val steamPathOverride: (() -> Path?)?,
) : SpecialPathService, Disposable {
    @Suppress("unused")
    constructor() : this({ System.getProperty("user.home") }, null)

    internal constructor(
        userHome: String,
        steamPath: Path? = null,
    ) : this({ userHome }, { steamPath })

    private val steamPathCache = ConcurrentHashMap<String, Path>()
    private val emptyPath = Path.of("")

    // Steam 的实际安装路径：（通过特定命令获取）
    // Steam 游戏的实际安装路径：（通过特定命令获取）
    // Steam 游戏的默认安装路径：`steamapps/common`（其子目录是游戏名）
    // 创意工坊安装目录：`steamapps/common/content`（其子目录是游戏的 steamId）
    // 游戏模组安装目录：`~\Documents\Paradox Interactive\{gameName}\mod`

    override fun initAsync() {
        val coroutineScope = ChronicleFacade.getCoroutineScope()
        coroutineScope.launch { getSteamPath() }
        ParadoxGameType.getAllSpecific().forEach { gameType ->
            coroutineScope.launch { getSteamGamePath(gameType.steamId, gameType.title) }
        }
    }

    override fun getSteamPath(): Path? {
        return steamPathCache.computeIfAbsent("") { resolveSteamPath() ?: emptyPath }.takeIf { it !== emptyPath }
    }

    private fun resolveSteamPath(): Path? {
        steamPathOverride?.let { return it() }
        return when {
            SystemInfo.isWindows -> resolveSteamPathFromRegistry()
            else -> resolveSteamPathForLinux()
        }
    }

    private fun resolveSteamPathFromRegistry(): Path? {
        // 64位系统：查找 WOW6432Node 重定向键
        val key64 = "SOFTWARE\\WOW6432Node\\Valve\\Steam"
        val result64 = WindowsRegistryService.getStringValue(key64, "InstallPath")
        result64.parsePath()?.let { return it.clean() }

        // 32位系统：查找非重定向键
        val key32 = "SOFTWARE\\Valve\\Steam"
        val result32 = WindowsRegistryService.getStringValue(key32, "InstallPath")
        result32?.parsePath()?.let { return it.clean() }

        return null
    }

    private fun resolveSteamPathForLinux(): Path {
        // 按优先级依次尝试已知的 Steam 安装路径
        val home = userHomeProvider().toPath()
        val candidates = listOf(
            home.resolve(Path(".local", "share", "Steam")),
            home.resolve(Path(".steam", "debian-installation")),
            home.resolve(Path(".steam", "steam")),
            home.resolve(Path("snap", "steam", "common", ".local", "share", "Steam")),
            home.resolve(Path(".var", "app", "com.valvesoftware.Steam", ".local", "share", "Steam")),
        )
        val result = candidates.firstOrNull { it.isDirectory() } ?: candidates.first()
        return result.clean()
    }

    override fun getSteamGamePath(steamId: String, gameName: String): Path? {
        if (steamId.isEmpty() || gameName.isEmpty()) return null
        return steamPathCache.computeIfAbsent(steamId) { resolveSteamGamePath(steamId, gameName) ?: emptyPath }.takeIf { it !== emptyPath }
    }

    private fun resolveSteamGamePath(steamId: String, gameName: String): Path? {
        resolveSteamGamePathFromVdf(gameName)?.let { return it }
        if (SystemInfo.isWindows) resolveSteamGamePathFromRegistry(steamId)?.let { return it }
        return null
    }

    private fun resolveSteamGamePathFromVdf(gameName: String): Path? {
        // 通过 libraryfolders.vdf 扫描各库目录（Windows 和 Linux 通用，更可靠）
        val steamPath = getSteamPath() ?: return null
        for (library in resolveLibraryFolders(steamPath)) {
            val gamePath = library.resolve("steamapps").resolve("common").resolve(gameName)
            if (gamePath.isDirectory()) return gamePath.clean()
        }
        return null
    }

    private fun resolveSteamGamePathFromRegistry(steamId: String): Path? {
        // 64位系统：查找 WOW6432Node 重定向键
        val key64 = "SOFTWARE\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Steam App $steamId"
        val result64 = WindowsRegistryService.getStringValue(key64, "InstallLocation")
        result64.parsePath()?.let { return it.clean() }

        // 32位系统：查找非重定向键
        val key32 = "SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Steam App $steamId"
        val result32 = WindowsRegistryService.getStringValue(key32, "InstallLocation")
        result32.parsePath()?.let { return it.clean() }

        return null
    }

    override fun getSteamGameWorkshopPath(steamId: String): Path? {
        if (steamId.isEmpty()) return null
        return resolveSteamGameWorkshopPath(steamId)
    }

    private fun resolveSteamGameWorkshopPath(steamId: String): Path? {
        return resolveSteamWorkshopPathFromVdf(steamId)
    }

    private fun resolveSteamWorkshopPathFromVdf(steamId: String): Path? {
        val steamPath = getSteamPath() ?: return null
        // 扫描各库目录，Workshop 内容与游戏本体位于同一库目录下
        for (library in resolveLibraryFolders(steamPath)) {
            val workshopPath = library.resolve("steamapps").resolve("workshop").resolve("content").resolve(steamId)
            if (workshopPath.isDirectory()) return workshopPath.clean()
        }
        return null
    }

    /**
     * 解析 `steamapps/libraryfolders.vdf`，返回所有已知 Steam 库目录（含主目录自身）。
     * 此文件在所有平台的 Steam 安装中均存在，是定位游戏安装目录最可靠的方式。
     */
    internal fun resolveLibraryFolders(steamPath: Path): List<Path> {
        val libraries = mutableListOf(steamPath)
        val vdfPath = steamPath.resolve("steamapps").resolve("libraryfolders.vdf")
        try {
            val content = vdfPath.toFile().readText(Charsets.UTF_8)
            val regex = Regex(""""path"\s+"([^"]+)"""")
            for (match in regex.findAll(content)) {
                // VDF 中路径分隔符以 \\ 转义，需要反转义
                val raw = match.groupValues[1].replace("\\\\", "\\")
                raw.parsePath()?.clean()?.let { path ->
                    if (path != steamPath) libraries.add(path)
                }
            }
        } catch (_: Exception) {
        }
        return libraries
    }

    override fun getGameDataPath(gameType: ParadoxGameType): Path? {
        if (gameType == ParadoxGameType.Core) throw UnsupportedOperationException()
        return resolveGameDataPath(gameType)
    }

    private fun resolveGameDataPath(gameType: ParadoxGameType): Path? {
        // 实际上应基于 `launcher-settings.json` 中的 `gameDataPath`
        return when {
            SystemInfo.isWindows -> resolveGameDataPathForWindows(gameType)
            else -> resolveGameDataPathForLinux(gameType)
        }
    }

    private fun resolveGameDataPathForWindows(gameType: ParadoxGameType): Path {
        val home = userHomeProvider().toPath()
        return home.resolve(Path("Documents", "Paradox Interactive", gameType.title)).clean()
    }

    private fun resolveGameDataPathForLinux(gameType: ParadoxGameType): Path {
        // 按优先级依次尝试已知的游戏数据目录路径
        val home = userHomeProvider().toPath()
        val candidates = listOf(
            home.resolve(Path(".local", "share", "Paradox Interactive", gameType.title)),
            home.resolve(Path("Documents", "Paradox Interactive", gameType.title)),
            home.resolve(Path(".paradoxinteractive", gameType.title)),
        )
        val result = candidates.firstOrNull { it.isDirectory() } ?: candidates.first()
        return result.clean()
    }

    override fun openPath(path: Path) {
        when {
            path.isDirectory() -> RevealFileAction.openDirectory(path)
            else -> RevealFileAction.openFile(path)
        }
    }

    override fun copyPath(path: Path) {
        CopyPasteManager.getInstance().setContents(StringSelection(path.toString()))
    }

    override fun dispose() {
        // 避免内存泄露
        steamPathCache.clear()
    }
}
