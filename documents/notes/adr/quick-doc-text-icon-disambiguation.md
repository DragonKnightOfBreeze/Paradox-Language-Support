# 快速文档文本图标与普通图片的语义消歧

> - 模块：后端 > 通用基础设施
> - 版本：v3.1.0
> - 日期：2026-11-29
> - 状态：已实施
> - 标签：`DocumentationBuilder` / `ImageRenderService` / `ImageRenderSession` / 快速文档 / 文本图标

## 背景

快速文档中的图片可能来自两类来源：本地化文本里的内联文本图标（`ParadoxLocalisationTextQuickDocRenderer`），以及定义图标、相关图片等普通图片（`ParadoxDocumentationManager` 等）。两者共用同一个渲染会话，并可能指向同一个 `targetPath`。

原有的 `ImageRenderService.applyImageScaling` 只依据 `ImageRenderSession.textIconDescriptors()` 索引，通过 `DocumentationBuilder.resizeImage` 缩放所有匹配 `<img src="..."/>` 的标签。当同一 `targetPath` 在同一会话中同时作为文本图标与普通图片出现时，普通图片会被一并错误缩放（`ImageRenderService.kt:527` 的 TODO 记录了这一边界问题）。

约束在于：快速文档由多个子 Builder 拼接字符串（`content` 与 `sectionGroups`），不存在统一的延迟求值节点树；`applyImageScaling` 与 `DocumentationBuilder.resizeImage` 的既有签名应保持“仅针对文本图标缩放”的语义。

## 候选方案

- **拆分 URL / 路径**：为文本图标生成独立的伪 URL 或目标路径，使索引天然按用途隔离。缺点是会污染图片层缓存键与失败策略，并与实际渲染产物脱节。
- **延迟求值节点树**：让快速文档先构建节点树，再在统一阶段区分图片用途。缺点是需要重构跨多个子 Builder 的字符串拼接约束，改动面过大。
- **`<img>` 语义标记 + `session` 协同**：在 HTML 层用 `data-text-icon="true"` 标记文本图标，由 `session` 索引决定需要缩放的目标路径，缩放时只匹配带标记的标签。优点是改动局部、与现有字符串拼接模型兼容，并能兼顾索引查询与缓存复用。

## 决策

采用第三种方案，并保持 `applyImageScaling` 与 `resizeImage` 的签名不变：

- `DocumentationBuilder.image(url, local, textIcon)` 在 `textIcon = true` 时输出 `<img src="..." data-text-icon="true"/>`，否则保持 `<img src="..."/>`。
- `DocumentationBuilder.resizeImage(url, width, height)` 只匹配带 `data-text-icon="true"` 的标签，并统一覆盖 `content` 与 `sectionGroups`，普通图片标签不受影响。
- `DocumentationBuilder.clearTextIconMarkers()` 在 `applyImageScaling` 结束时（含 `textHeight <= 0`、高度超限等提前返回或跳过路径）剥离残余标记，避免语义标记泄漏到最终 HTML。
- `ImageRenderService.applyImageScaling` 对 `session.textIconDescriptors()` 按 `targetPath` 去重，避免同一图标被多次查询缓存或元数据。
- 加固 `DocumentationBuilder.replaceImageTag`：以 `<img src="..."(?:\s+[^>]*)?/>` 匹配带或不带额外属性的标签，确保 `applyFailurePolicy` 的移除或占位图替换对带 `data-text-icon` 或 `width`/`height` 的标签同样有效。
- `ParadoxLocalisationTextQuickDocRenderer` 在渲染文本图标时传入 `textIcon = true`；`ParadoxLocalisationTextHtmlRenderer`（`HtmlBuilder`）保持不变。

## 关键代码位置

- `src/main/kotlin/icu/windea/pls/core/codeInsight/documentation/DocumentationBuilder.kt`
- `src/main/kotlin/icu/windea/pls/images/ImageRenderService.kt`
- `src/main/kotlin/icu/windea/pls/lang/util/renderers/ParadoxLocalisationTextQuickDocRenderer.kt`
- `src/test/kotlin/icu/windea/pls/images/ImageRenderServiceTest.kt`
- `src/test/kotlin/icu/windea/pls/test/issues/Issue464Test.kt`
