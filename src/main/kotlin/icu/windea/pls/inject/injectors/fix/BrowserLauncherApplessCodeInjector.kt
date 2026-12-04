package icu.windea.pls.inject.injectors.fix

import com.intellij.openapi.project.Project
import icu.windea.pls.inject.CodeInjectorBase
import icu.windea.pls.inject.annotations.InjectMethod
import icu.windea.pls.inject.annotations.InjectionTarget
import icu.windea.pls.lang.tools.SpecialUrlService
import java.net.URI

@InjectionTarget("com.intellij.ide.browsers.BrowserLauncherAppless")
class BrowserLauncherApplessCodeInjector : CodeInjectorBase() {
    // 用于修复从 IDEA 2026.1 (IDEA-261) 开始，在 Windows 环境下通过快速文档等处的 `BrowserUtil` 入口打开 `steam://` 等自定义协议链接时，
    // 因 `Desktop.getDesktop().browse(uri)` 不抛异常而直接在默认浏览器打开新标签页、未能回退到系统命令启动客户端的问题
    // 注入 `browse(URI, WebBrowser?, Project?)` 可保留 `SideEffectGuard`、`signUrl`、`canBrowse` 非信任项目弹窗与 `VfsUtil.toUri` 校验，并兼容 263+ 重构

    // see: com.intellij.ide.browsers.BrowserLauncherAppless
    // see: com.intellij.ide.browsers.BrowserLauncherAppless.browse(java.net.URI, com.intellij.ide.browsers.WebBrowser, com.intellij.openapi.project.Project)

    @Suppress("unused", "UNUSED_PARAMETER")
    @InjectMethod(pointer = InjectMethod.Pointer.BEFORE)
    fun browse(uri: URI, browser: Any? /* WebBrowser */, project: Project?) {
        execute("browse") action@{
            val url = uri.toString()
            val specialUrlService = SpecialUrlService.getInstance()
            if (!specialUrlService.isCustomUrl(url)) return@action
            specialUrlService.openCustomUrl(url, project)
            return
        }
        continueInvocation()
    }
}
