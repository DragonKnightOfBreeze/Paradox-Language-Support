# 修复快速文档等 `BrowserUtil` 入口无法从 `steam://` 链接打开 Steam 客户端的问题（IDEA 2026.1+）

> - 模块：后端（代码注入 / 工具服务）
> - 版本：v3.1.1
> - 日期：2026-12-03
> - 状态：已解决
> - 标签：`bug`、`compatibility`、`code-injector`、`quick-doc`、`steam`、`BrowserLauncherAppless`

## 背景

- `documents/notes/ideas.md` 在 `2026-03-26` 与 `2026-11-30` 先后记录过同一类兼容性问题：
  - 自 IntelliJ IDEA 2026.1（`IDEA-261`）起，无法通过 `BrowserUtil` 从 `steam://` 超链接跳转到 Steam 客户端或启动游戏。
  - 在快速文档（Quick Documentation）顶部文件信息栏点击 `Steam` 链接时，IDE 会在默认网页浏览器中打开新标签页，而不会拉起本地 Steam 客户端。
- 插件自身提供的动作、弹窗与游戏启动入口（例如 `OpenInSteamAction`、`BrowseSpecialUrlsDialog`、`ParadoxLaunchGameServiceImpl`）此前已在 `SpecialUrlServiceImpl.openUrl` 中绕过 `BrowserUtil`，直接调用系统命令打开 `steam://`；但快速文档与平台其余调用 `BrowserUtil` 的入口仍走平台原生链路，问题始终遗留。

## 根因分析

### 1. 快速文档与平台外部链接链路

1. 现代快速文档（`ParadoxDocumentationTarget`、`CwtDocumentationTarget`）点击超链接时进入平台 `com.intellij.lang.documentation.ide.impl.LinksKt.openUrl`：
   - 首先由 `DocumentationLinkHandler`（`ParadoxDocumentationLinkHandler` / `CwtDocumentationLinkHandler`）处理 `psi_element://` 内部链接，对 `steam://` 返回 `null`。
   - 接着 `LinksKt.handleExternal` 尝试旧版 `ExternalDocumentationHandler`，但该方法仅对 `PsiElementDocumentationTarget` 生效。
   - 最后进入 `LinksKt.browseAbsolute`，因 `BrowserUtil.isAbsoluteURL("steam://...")` 返回 `true`，最终调用 `BrowserUtil.browse(url, project)`。
2. `BrowserUtil.browse` / `BrowserUtil.open`、旧版 `DocumentationManager`、通知栏超链接、Tooltip、Markdown 与 `ModCommand.openUrl` 等平台入口全部汇聚到 `BrowserLauncher.getInstance()`（即 `BrowserLauncherImpl`，继承自 `BrowserLauncherAppless`）。
3. `BrowserLauncherAppless.browse(url, browser, project)` 依次执行副作用守卫（`SideEffectGuard`）、`jar:` 过滤、空白裁剪与签名（`signUrl(url.trim { it <= ' ' })`）、非信任项目安全确认弹窗（`BrowserLauncherImpl.canBrowse`）、URI 解析校验（`VfsUtil.toUri`）与 UNC `file://` 检查，随后进入私有方法 `browse(uri, browser, project)`。
4. 在 `browse(uri, browser, project)` 中：
   - `processWithUrlOpener` 仅在显式指定浏览器或 URL 以 `http` 开头时触发 `UrlOpener`（`org.jetbrains.urlOpener`），`steam://` 被跳过。
   - `openMailToUrl` 仅处理 `mailto:`。
   - 在 `generalSettings.useDefaultBrowser` 分支下（IDEA `263` 基线 `IU-263.7307.200`），只要 `Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)` 为真，平台便无条件优先调用 `openWithDesktopApi(uri, project)`（即 `Desktop.getDesktop().browse(uri)`）。
   - 在 Windows 下的 IDEA 2026.1+（JDK 21+/25）环境中，`Desktop.getDesktop().browse(uri)` 对 `steam://` 不会抛出异常，而是直接交由默认浏览器打开标签页，从而永远不会进入 `catch` 分支里的 `openWithDefaultBrowserCommand`（`cmd.exe /c start "" <url>`）。

### 2. 为什么无法仅靠平台扩展点解决

- `DocumentationLinkHandler`：只能返回目标跳转（`LinkResolveResult`）或局部内容更新（`ContentUpdater`），无法无副作用地消费外部协议链接并阻止平台继续回退。
- `ExternalDocumentationHandler`：属于旧版 PSI 文档 API，`LinksKt.handleExternal` 对现代 `ParadoxDocumentationTarget` 与 `CwtDocumentationTarget` 直接短路返回 `false`。
- `UrlOpener`：在 `BrowserLauncherAppless.processWithUrlOpener` 中被硬编码限制为仅当指定浏览器或 URL 以 `http` 开头时参与处理，无法覆盖默认流程下的 `steam://`。

## 架构权衡与方案设计

### 1. 注入点选型：`BrowserLauncherAppless.browse(URI, WebBrowser?, Project?)`

- **为何不注入上层 `LinksKt.browseAbsolute`**：仅覆盖新版快速文档一处入口，既遗漏旧版 `DocumentationManager`、通知栏、Tooltip、Markdown 与 `ModCommand.openUrl` 等所有 `BrowserUtil` 入口，也会在 `BEFORE` 抢先截断并绕过 `BrowserLauncherImpl.canBrowse` 安全弹窗、`VfsUtil.toUri` 畸形链接校验与错误提示。
- **为何不注入下层 `openWithDesktopApi(URI, Project?)`**：
  - 上游 `intellij-community` `263` 后续提交（`WEB-79936`，将“系统默认浏览器”重塑为 `SystemDefaultBrowser` 并与 `EditorTabWebBrowser` 协同）已重构 `BrowserLauncherAppless`，移除/合并了 `openWithDesktopApi(URI, Project?)` 与 `openWithDefaultBrowserCommand(String, Project?)`，且若用户配置了自定义浏览器路径或 IDE 内置标签页浏览器，`openWithDesktopApi` 甚至不会被执行。
- **最终选定 `BrowserLauncherAppless.browse(URI, WebBrowser?, Project?)`（`Pointer.BEFORE`）**：
  - 签名 `private final void browse(java.net.URI, com.intellij.ide.browsers.WebBrowser, com.intellij.openapi.project.Project)` 在 IDEA 261、262、263 基线及 263 后续重构与 `master` 中均保持稳定。
  - 注入点位于 `SideEffectGuard`、`signUrl(url.trim())`、`BrowserLauncherImpl.canBrowse`（非信任项目确认弹窗）、`VfsUtil.toUri` 校验及 UNC `file://` 检查**之后**，又位于 `processWithUrlOpener`、`openWithDesktopApi` 与自定义浏览器分流**之前**。
  - 这样既一揽子修复了快速文档及全平台所有 `BrowserUtil` 入口，又完整保留平台安全确认与校验机制。

### 2. 类加载时机与降级边界

- `CodeInjectorLifecycleListener` 在 `AppLifecycleListener.appFrameCreated` 与 `DynamicPluginListener.pluginLoaded` 时执行注入。
- `BrowserLauncherImpl` 是延迟加载的应用服务，`BrowserLauncherAppless` 在测试夹具启动完成及常规 IDE 启窗阶段均尚未加载，因此在 `appFrameCreated` 时可完成字节码定义而不触发重复类定义错误。
- 若用户在同一 IDE 会话中曾点击过链接导致 `BrowserLauncherAppless` 已被加载，之后再动态安装或启用本插件，则字节码注入会按设计由 `CodeInjectorContext.applyCodeInjectors` 捕获并记录警告日志而不抛出致命异常；`SpecialUrlServiceImpl.openUrl` 仍保留对自定义协议的直接分流，作为注入不可用时的兜底。

### 3. `SpecialUrlService` 与 `SpecialUrlServiceImpl` 协同改造

- **保持 `SpecialUrlService` 接口纯净**：不向接口添加默认实现方法，仅为其 `openUrl` 与 `openCustomUrl` 补充可选参数 `project: Project? = null`。
- **消除重复实现与避免递归**：
  - 新增 `BrowserLauncherApplessCodeInjector`，在拦截到 `SpecialUrlService.getInstance().isCustomUrl(url)` 时直接委托 `SpecialUrlService.getInstance().openCustomUrl(url, project)` 并返回，不再在注入器中复制系统命令执行代码。
  - `SpecialUrlServiceImpl.openCustomUrl` 专职通过 OS 系统命令打开自定义协议，绝不反向调用 `BrowserUtil.open` / `BrowserUtil.browse`，从结构上杜绝递归调用。
  - `SpecialUrlServiceImpl.openUrl` 对非自定义协议，在传入 `project` 且为绝对 URL 时调用 `BrowserUtil.browse(targetUrl, project)`，否则调用 `BrowserUtil.open(targetUrl)`。
- **协程调度与上下文细节**：
  - `SpecialUrlServiceImpl.openCustomUrl` 根据 `project` 选用 `ChronicleFacade.getCoroutineScope(project)` 或 `ChronicleFacade.getCoroutineScope()`，并显式切换到 `Dispatchers.IO` 执行阻塞进程调用，避免占用默认计算调度器。
  - 对空串与纯空白提前返回；`isSteamUrl` 使用 `trimStart().startsWith("steam://", ignoreCase = true)`，同时在 `openUrl` 与 `openCustomUrl` 入口按与平台一致的 `trim { it <= ' ' }` 归一化边界空白，兼容 `STEAM://` 大写与 `steam://openurl/https://...` 复合格式。
  - 清理 `SpecialUrlServiceImpl` 中遗留的已注释 `openUrlWithDesktopApi` 死代码，并将命令构建提取为 `createSystemCommandLine(url)`，便于多平台行为校验与单测验证。
  - 对快速文档渲染链路（`DocumentationBuilder.link` 与 `_buildExtensions.kt` 的 `fileInfoHeader`）复核确认：`steam://store/$steamId` 与 `steam://openurl/...` 链接生成及外链图标渲染逻辑正常，无需改动渲染层。

## JetBrains YouTrack 检索结论

- 经检索 YouTrack（`IJPL`、`JBR`、`IDEA` 项目）后确认：**尚无直接对应“IDEA 2026.1+ Windows 下 `BrowserLauncherAppless` / `Desktop.browse` 无法打开 `steam://` 等通用自定义协议而错误打开浏览器标签页”的公开官方 issue**（因此未向官方提交新 issue，亦未在注入器头部虚构直接关联的 issue 链接）。
- 检索到的相关联单据如下：
  - [`IJPL-252064`](https://youtrack.jetbrains.com/issue/IJPL-252064)：*Unresolved `psi_element://` documentation link is sent to the external browser* — 佐证 `LinksKt.browseAbsolute` 会将非 `psi_element://` 的绝对 URL（含自定义协议）统一下发至 `BrowserUtil.browse`。
  - [`JBR-3511`](https://youtrack.jetbrains.com/issue/JBR-3511)：*Way to customize implementation of `java.awt.Desktop.browse()`* — 涉及定制 `Desktop.browse()` 行为的历史需求（已解决）。
  - [`IJPL-91023`](https://youtrack.jetbrains.com/issue/IJPL-91023)：*Support external protocol handlers in markdown documents* — 跟踪 Markdown 文档与预览中的外部自定义协议链接支持。
  - [`IJPL-136084`](https://youtrack.jetbrains.com/issue/IJPL-136084)：*`BrowserUtil.browse()` does not show error dialog for unknown custom protocol URL on OS X* — 记录 macOS 下未知协议在 `BrowserLauncherAppless` 缺少错误提示弹窗的问题。
  - [`IJPL-251189`](https://youtrack.jetbrains.com/issue/IJPL-251189)：*Freeze in `BrowserLauncherAppless.openWithDesktopApi` on background thread* — 后台线程调用 `Desktop.browse` 引发冻结的问题（已修复）。
  - [`IDEA-349236`](https://youtrack.jetbrains.com/issue/IDEA-349236)：*Link from javadoc with `jetbrains://` protocol handler opens an account selection window of my chrome browser* — Windows 下在快速文档中点击 `jetbrains://` 时 `Desktop.browse` 错误打开 Chrome 的同源现象；平台后续仅针对 `jetbrains://` 引入内部协议命令分流（并另有 `IJPL-91001`），未覆盖通用自定义协议。

## 验证方式

- 新增 `BrowserLauncherApplessCodeInjectorTest`，覆盖以下维度：
  - 目标类未提前加载校验，以及 `BaseCodeInjectorSupport` 对真实 `com.intellij.ide.browsers.BrowserLauncherAppless.browse(URI, WebBrowser?, Project?)` 的方法识别、字节码注入与结构合法性验证（不污染共享测试类加载器）。
  - 真实注入器实例经 `CodeInjectorContext.applyInjection` 执行时的分流验证：`steam://`（含大写与 `steam://openurl/...` 复合格式、有/无 `project` 上下文）正确路由至 `SpecialUrlService.openCustomUrl` 并阻断原方法体；常规 `https://` 与 `mailto:` 通过 `continueInvocation()` 回流平台逻辑。
  - 注入体抛出异常时的降级验证：通过 `execute(...)` 记录警告并经 `continueInvocation()` 回退至原逻辑，不中断调用方。
  - `SpecialUrlServiceImpl` 空白边界校验，以及 `BrowserUtil.isAbsoluteURL`、`VfsUtil.toUri`、`ParadoxDocumentationLinkHandler`、`CwtDocumentationLinkHandler` 与 `DocumentationBuilder` 快速文档链接生成的轻量冒烟验证。
- 扩充 `SpecialUrlServiceTest`，补充 `isSteamUrl` / `isCustomUrl` 大小写、前后空白与复合格式边界测试，以及 `createSystemCommandLine` 在当前操作系统下的命令构造验证。
- 执行以下命令且全部通过：
  - `./gradlew test --tests "icu.windea.pls.inject.injectors.BrowserLauncherApplessCodeInjectorTest" --tests "icu.windea.pls.inject.injectors.CodeInjectorsTest" --tests "icu.windea.pls.lang.tools.SpecialUrlServiceTest" --no-daemon --console=plain`

## 参见

- `icu.windea.pls.inject.injectors.fix.BrowserLauncherApplessCodeInjector`
- `icu.windea.pls.lang.tools.SpecialUrlService`
- `icu.windea.pls.lang.tools.SpecialUrlServiceImpl`
- `icu.windea.pls.inject.injectors.BrowserLauncherApplessCodeInjectorTest`
- `icu.windea.pls.lang.tools.SpecialUrlServiceTest`
