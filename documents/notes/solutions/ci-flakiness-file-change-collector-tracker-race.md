# CI 偶发抖动治理：内联脚本重解析与修改追踪器异步刷新竞态

> - 模块：后端 > 插件基础设施、测试
> - 版本：`v3.1.1`
> - 日期：2026.12.16

- **[现象]** 在 `dev/3.1.1-dev` 分支上，GitHub Actions 运行 `49550147176`（`Test` job）中 `ParadoxFileChangeCollectorTest > collectChange_propertyChangeEvent_renameInlineScript_incrementsInlineScriptTracker` 在 `assertEquals(beforeInlineScripts + 1, ChronicleModificationTrackers.InlineScripts.modificationCount)` 处偶发失败。
- **[根因]**
  - `ParadoxFileChangeCollector.afterVfsChange()` 在 `refreshInlineScripts` 分支中已经精确地递增了 `ScriptFile` 与 `InlineScripts` 等追踪器，随后调用 `ChronicleAnalysisManager.reparseFiles(files)` 异步重新解析相关文件。
  - `ChronicleAnalysisManager.reparseFiles` 原先在协程的默认调度器上先调用 `refreshFileModificationTrackers()`，再通过 `withContext(Dispatchers.EDT)` 重新解析文件；而 `refreshFileModificationTrackers()` 会刷新 `ScriptFileMap` 中的全部追踪器（包含 `InlineScripts`），从而与 EDT 上立即执行的测试断言产生竞态，导致 `InlineScripts.modificationCount` 偶发变为 `beforeInlineScripts + 2`。
  - `ChronicleSettingsConfigurable.Manager.refreshForInlineScriptInference()` 存在同样的重复刷新问题：上方已经精确递增相关追踪器，却又调用默认会全量刷新追踪器的 `reparseFiles`。
- **[治理]**
  - 为 `ChronicleAnalysisManager.reparseFiles` 增加 `refreshModificationTrackers: Boolean = true` 参数，并将追踪器刷新移入 `withContext(Dispatchers.EDT)` 中与重新解析一起顺序执行，消除后台线程刷新与 EDT 断言之间的竞态；默认值保持既有调用方的全量刷新语义。
  - 在 `ParadoxFileChangeCollector.afterVfsChange()` 的 `refreshInlineScripts` 分支与 `ChronicleSettingsConfigurable.Manager.refreshForInlineScriptInference()` 这两个已经精确更新追踪器的调用点传入 `refreshModificationTrackers = false`，避免重复刷新。
- **[注意事项]**
  - 后续新增调用 `reparseFiles` 的路径时，如果调用方已经根据变更内容精确更新了相关追踪器，应传入 `refreshModificationTrackers = false`；其余需要全量刷新追踪器的场景保持默认行为。
  - 追踪器的刷新与文件重解析都应在 EDT 中执行，避免与测试或编辑器的同步断言产生并发可见性竞态。
