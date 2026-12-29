# 报告：非声明式内嵌提示预览偏移注入方案调研（v3.1.2）

> - 版本：`v3.1.2`
> - 日期：`2026-12-29`
> - 状态：调研快照
> - 调研范围：IntelliJ Platform `IU-2026.3`（`263.7307.200`）预览管线与本仓库 14 个传统 `ParadoxHintsProvider`

## 调研结论

在当前目标平台 `IU-2026.3`（`263.7307.200`）与本仓库现有工具中，不存在面向传统 `InlayHintsProvider` 的现成预览标记解析或剥离机制。声明式内嵌提示所使用的 `/*<# ... #>*/` 标记机制仅接入声明式设置模型与测试框架，传统预览文本会被平台原样展示在设置页编辑器中。

## 平台侧调研事实

### 传统 `InlayHintsProvider` 预览管线

- `InlaySettingsPanel.kt`：`addPreview` 直接执行 `editorTextField.text = previewText`，随后 `updateHints` 在 `ReadAction.nonBlocking(...).inSmartMode(project)` 中依次调用 `model.createFile(...)` 与 `model.collectData(editor, file)`。
- `NewInlayProviderSettingsModel.kt`：
  - `getCasePreview` 读取 `inlayProviders/{key.id}/{case?.id ?: "preview"}.{ext}` 并直接通过 `ResourceUtil.loadText(stream)` 返回，不调用 `InlayDumpUtil.removeInlays`。
  - `createFile` 仅透传 `provider.createFile(project, fileType, document)`，不支持在展示前改写编辑器文档。
  - `collectData` 依次调用 `provider.preparePreview(editor, file, settings)`、`providerWithSettings.getCollectorWrapperFor(...)` 与 `collectorWrapper.collectTraversing(editor, file, true)`。
- `InlayHintsProvider.kt`：`previewText` 仅在无预览资源文件时作为回退纯文本；`preparePreview(editor, file, settings)` 为公开可覆写钩子，默认空实现，紧贴 `getCollectorFor` 之前调用。
- `InlayHintsUtils.kt`：仅提供 `CollectorWithSettings`、`ProviderWithSettings` 封装及默认右键菜单动作，无预览标记解析工具。

### 声明式预览标记机制与能力边界

- `DeclarativeHintsProviderSettingsModel.kt` 在 `previewText` / `getCasePreview` 中调用 `InlayDumpUtil.removeInlays(...)` 剥离 `/*<# ... #>*/`，在 `createFile` 中调用 `DeclarativeHintsDumpUtil.extractHints(...)` 预提取条目，`collectData` 直接渲染预提取结果而不运行业务收集器。
- `InlayDumpUtil` 与 `DeclarativeHintsDumpUtil` 均标记为 `@Internal`，只提取纯文本、`HintFormat`（三档 `HintColorKind`）与可选区间，不支持图标或片段级 RGB 颜色。
- `InlayHintsProvider.kt` 文档倾向推荐使用声明式 API，但在 `IU-2026.3` 源码中：
  - `PresentationTreeBuilder.kt` 仅有 `list`、`collapsibleList`、`text` 与 `clickHandlerScope`，无图标构建方法。
  - `InlayPresentationEntries.kt` 中 `InlayPresentationEntry` 仅有 `TextInlayPresentationEntry` 子类，只按单一前景色绘制文本。
  - `HintFormat.kt` 中 `HintColorKind` 仅有 `Default`、`Parameter` 与 `TextWithoutBackground`。
- 声明式 API 已支持点击导航、`InlayActionHandler`、右键菜单 payload 与 `InlayHintsCustomSettingsProvider`。

## 仓库现状盘点

### 14 个传统 Provider 能力分布

| 类别 | 数量 | 代表与清单 | 依赖的非声明式能力 | 声明式迁移动作 |
| :--- | :---: | :--- | :--- | :--- |
| 异步图标提示 | 2 | `paradox.script.modifierIcon`、`paradox.localisation.localisationIcon` | `AsyncIconPresentation` 异步解码与渲染图标 | 暂不可无损迁移 |
| 本地化富渲染提示 | 11 | `script` 7 个、`localisation` 1 个、`csv` 3 个（`HintText`、`localisationReference`、`modifierPresentableName`） | `ParadoxLocalisationTextInlayRenderer` 的片段级颜色（`WithAttributesPresentation`）与内嵌异步图标 | 暂不可无损迁移 |
| 纯文本 + 导航 + 开关 | 1 | `paradox.script.scopeContextInfo` | `ParadoxHintsBuilder.text(text, pointer)` 与 `showScopeContextOnlyIfIsChanged` 开关 | 可迁移 |

### 既有实现与语法边界

- 预览识别耦合：改造前 `ParadoxHintsService.detectPreview(file, 4)` 依赖 `vFile is LightVirtualFile` 与 `RecursionService.getCurrentStackTrace().getOrNull(4)` 硬比对 `NewInlayProviderSettingsModel#collectData`。
- 偏移绑定与重复键：`preview.properties` 与 `preview_zh.properties` 共 42 项，其中 12 项在双语文件中完全逐字重复（3 项图标路径、3 项作用域文本、6 项双语混合本地化引用）；`fillPreviewData` 与 `fillPreviewIconData` 共用同一 bundle，靠资源路径前缀 `/` 区分。
- 词法语法限制：`ParadoxScript.flex`、`ParadoxCsv.flex` 与 `ParadoxLocalisation.flex` 均只支持 `#` 行注释，不支持 `/* ... */` 行内块注释（且 `.yml` 双引号字符串内无法写注释）。
- 可复用解析器：`ParadoxScriptTextAnnotatedRenderer`、`ParadoxCsvTextAnnotatedRenderer` 与 `ParadoxAnnotatedData` 均为单向输出器，仓库内无现成双向注释标记解析器。

## 候选方案对比

| 方案 | 可行性 | 编辑器预览纯净度 | 抗编辑漂移 | 图标与富渲染 | 改动面 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 维持 `{providerId}.{offset}` + `PreviewOffsetAnchorTest` | 高 | 纯净 | 弱（由单测阻断） | 完整支持 | 零 |
| 预览文本内联 `/*<# ... #>*/` 或 `#<# ... #>` | 低 | 差（伪注释直接暴露且破坏词法） | 强 | 需另造语法与解析器 | 大 |
| 语义锚点键 + `preview{,_zh}.properties` | 中-高 | 纯净 | 强 | 完整支持 | 中（需改 14 个 `collectForPreview` 与 42 项键名） |
| 迁移至声明式 `DeclarativeInlayHintsProvider` | 仅 1/14 可无损迁移 | 纯净 | 强 | 不支持图标与片段级颜色 | 仅 `scopeContextInfo` 小改 |
