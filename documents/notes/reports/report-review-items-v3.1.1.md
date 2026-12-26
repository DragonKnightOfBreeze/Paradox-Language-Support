# `v3.1.1` `TODO [review]` 审查注释侦查报告

> - **版本**：`v3.1.1`
> - **日期**：`2026-12-17`
> - **状态**：已归档（`test-improvement-and-coverage-v3.1.1` ADR 收尾执行衍生报告）
> - **基线文档**：[AGENTS.md](../../../AGENTS.md)、[test-improvement-and-coverage-v3.1.1.md](../adr/test-improvement-and-coverage-v3.1.1.md)（尤其是第 6、7 节）、[v3.1.1.md](../roadmap/v3.1.1.md)
> - **核对提交**：`e944b832e0`、`5acc974408`、`a84cd995e0`（`[chore] Mark review items (part of v3.1.1)`），以及 `8e67ec143f` 等近期 `v3.1.1` 提交
> - **盘点范围**：全仓共检索到 30 处源码/测试中的 `TODO [review]` 注释（另 `documents/notes/roadmap/v3.1.1.md:88` 为任务说明提及）；纳入本次深度分析 **28 处**（24 处明确标注 `3.1.1`，4 处出自上述三笔提交但未写明 `3.1.1`），未纳入 **2 处**（附于末尾索引表）

---

## 1. 盘点总览与交叉核对结论

### 1.1 分类统计

| 分类 | 定位 | 数量 | 条目清单 |
| --- | --- | --- | --- |
| **A. 明确建议按某方案修订** | 存在明确语义缺口、实现/测试脱节或既定规范/文档待补，改造方案清晰 | **10** | `CwtConfigSymbolService.kt:75`、`ParadoxLocalisationPsiService.kt:33`、`ParadoxConfigMatchService.kt:327`、`MarkdownInlineCodeManager.kt:18`、`ToolBasedImageSupport.kt:50`、`CwtSyntaxHighlighter.kt:13`、`CwtHighlighterColorSets.kt:3`、`SseEvent.kt:63`、`LocalisationAiMatrixTest.kt:204`、`LocalisationAiMatrixTest.kt:205` |
| **B. 建议保持现状并移除审查注释** | 经语义与调用链核验，现有实现为必需修复或已受前置分支保护 | **7** | `ParadoxEventManipulationService.kt:79`、`ParadoxEventManipulationService.kt:88`、`ParadoxLocalisationConceptPsiReference.kt:27`、`ParadoxComplexExpressionCompletionManager.kt:240`、`ParadoxComplexExpressionCompletionManager.kt:336`、`ParadoxParameterSupportFactory.kt:394`、`IntroduceLocalScriptedVariableHandler.kt:71` |
| **C1. 需探讨设计权衡或人工调试（`3.1.1`）** | 涉及跨层契约、钩子下沉、IDE 实测排查或在线测试成本权衡 | **7** | `ImageService.kt:98`、`DefaultImageSupport.kt:34`、`DefaultImageSupport.kt:42`、`ParadoxConfigService.kt:204`、`CwtCompletionFactory.kt:59`、`CwtCompletionTest.kt:221`、`LocalisationAiMatrixTest.kt:206` |
| **C2. 三笔提交内未写明 `3.1.1` 的远期重构项** | 属于 `e944b832e0` / `5acc974408`，注释标签为 `[api-refactor]` 或 `[complex-expression-refactor]` | **4** | `lang/_extensions.kt:78`、`StellarisTechnologyCardBuilder.kt:169`、`ParadoxComplexExpressionCompletionManager.kt:937`、`ParadoxComplexExpressionCompletionManager.kt:944` |

### 1.2 三笔提交交叉核对补充说明

- 提交 `e944b832e0` 与 `5acc974408` 中包含 4 处**未写明 `3.1.1` 的 `TODO [review]`**（已全部纳入上表 **C2** 组分析），分别是 [lang/_extensions.kt:78](../../../src/main/kotlin/icu/windea/pls/lang/_extensions.kt#L78)、[StellarisTechnologyCardBuilder.kt:169](../../../src/main/kotlin/icu/windea/pls/lang/presentation/StellarisTechnologyCardBuilder.kt#L169) 与 [ParadoxComplexExpressionCompletionManager.kt:937,944](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/ParadoxComplexExpressionCompletionManager.kt#L937-L947)。
- 提交 `e944b832e0` 与 `5acc974408` 还顺带新增或润色了 2 处 `NOTE [review]` 事实备忘（非 `TODO`）：[ProcessExecutor.kt:100](../../../src/main/kotlin/icu/windea/pls/core/execution/ProcessExecutor.kt#L100)（说明 `OSProcessHandler` 在超时未超阈值时跳过线程检查）与 [ImageRenderService.kt:367](../../../src/main/kotlin/icu/windea/pls/images/ImageRenderService.kt#L367)（说明暂无需提取通用 `Throwable.isCancellation()`）。
- 提交 `8e67ec143f` 额外在测试文件 [CwtCompletionTest.kt:221](../../../src/test/kotlin/icu/windea/pls/lang/codeInsight/completion/CwtCompletionTest.kt#L221) 加入了 1 处绑定到 `3.1.1` 的 `TODO [review]`，与 `5acc974408` 中的 [CwtCompletionFactory.kt:59](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/CwtCompletionFactory.kt#L59) 互为表里，已合并联动分析。

---

## 2. A 类：明确建议按某方案修订（10 项）

### A1. `CwtConfigSymbolService.kt:75` — 恢复并修复子类型表达式符号收集

- **注释原文**：`// TODO [review] 3.1.1 需要回退并修复 collectInfosFromSubtypeExpressions - CwtConfigTextPatterns.subtype + ParadoxDefinitionSubtypeExpression`
- **所在文件**：[CwtConfigSymbolService.kt](../../../src/main/kotlin/icu/windea/pls/lang/resolve/CwtConfigSymbolService.kt#L69-L112)（由 `e944b832e0` 标记）
- **关联提交与调用方**：`cdfb312be8`（Batch 3D 生产修复）、[CwtConfigTextPatterns.kt](../../../src/main/kotlin/icu/windea/pls/model/constants/CwtConfigTextPatterns.kt#L8)、[ParadoxDefinitionSubtypeExpression.kt](../../../src/main/kotlin/icu/windea/pls/model/expressions/ParadoxDefinitionSubtypeExpression.kt#L28-L72)、[CwtConfigSymbolServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/resolve/CwtConfigSymbolServiceTest.kt)、[ParadoxCsvAndCwtPsiReferenceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/references/ParadoxCsvAndCwtPsiReferenceTest.kt#L132-L201)
- **语义还原与诊断**：
  1. 在 `cdfb312be8` 之前，`CwtConfigSymbolService.collectInfosFromReferences` 同时调用了 `collectInfosFromSubtypeExpressions` 与 `collectInfosFromTypeExpressions`，但前者内部误拷贝了 `CwtConfigTextPatterns.definition`（`"<", ">"`）与 `ParadoxDefinitionTypeExpression`，导致对 `<type.subtype>` 重复发射符号。
  2. `cdfb312be8` 为解决重复收集问题直接删去了 `collectInfosFromSubtypeExpressions`，虽然修复了 `<sym_item.sub_sym>` 重复引用问题，却连带把真正的 `subtype[...]` 引用收集能力一并移除了。
  3. 核查 [ParadoxDefinitionSubtypeExpression.kt](../../../src/main/kotlin/icu/windea/pls/model/expressions/ParadoxDefinitionSubtypeExpression.kt#L58) 可知，其 `parts` 是由 `&` 拆分、带 `!` 取反标记的 `List<ReversibleValue<String>>`（例如 `subtype[a&!b]`）。
- **处置建议**：
  1. 按注释方案恢复 `collectInfosFromSubtypeExpressions`，改用 `CwtConfigTextPatterns.subtype`（`subtype[` / `]`）与 `ParadoxDefinitionSubtypeExpression.resolve(text)`，将 `expression.parts.mapTo(mutableSetOf()) { it.value }` 传入 `text.findKeywordsWithTextRanges(keywords)`，发射 `CwtConfigTypes.Subtype`（`ReadWriteAccess.Read`）符号信息。
  2. 同时检查 `collectInfosFromReferences` 中 `symbolConfigType == CwtConfigTypes.Alias` 的第二段（第 90 行 `e`）：若 `alias_name[...]` 内部或规则引用侧也允许出现 `subtype[...]`，评估是否一并调用。
  3. 在 [CwtConfigSymbolServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/resolve/CwtConfigSymbolServiceTest.kt) 与 [ParadoxCsvAndCwtPsiReferenceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/references/ParadoxCsvAndCwtPsiReferenceTest.kt) 补充 `subtype[sub_sym]` 及组合表达式 `subtype[a&!b]` 的 `Subtype` 符号与引用回归断言。

### A2. `ParadoxLocalisationPsiService.kt:33` — 修复 `isLocalisationLocaleLike` 不可达分支与 `nextLeaf` 换行边界

- **注释原文**：`// TODO [review] 3.1.1 应该要全部用 nextLeaf(false) 来替换 nextSibling，以修复条件分支不可达的问题，同时完善行注释`
- **所在文件**：[ParadoxLocalisationPsiService.kt](../../../src/main/kotlin/icu/windea/pls/localisation/psi/ParadoxLocalisationPsiService.kt#L32-L62)（由 `e944b832e0` 标记；交叉覆盖 ADR 第 6.1 节）
- **关联调用方与语法/测试**：[ParadoxLocalisationLocaleCompletionProvider.kt](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/localisation/ParadoxLocalisationLocaleCompletionProvider.kt#L22)、[ParadoxLocalisationNameCompletionProvider.kt](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/localisation/ParadoxLocalisationNameCompletionProvider.kt#L26)、[ParadoxLocalisation.bnf](../../../src/main/kotlin/icu/windea/pls/localisation/ParadoxLocalisation.bnf#L91-L97)、[ParadoxLocalisationPsiServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/localisation/psi/ParadoxLocalisationPsiServiceTest.kt#L74-L111)
- **语义还原与诊断**：
  1. 两处生产调用方传入的均是 `parameters.position` 叶子词元 `PROPERTY_KEY_TOKEN` 或 `LOCALE_TOKEN`。由 `ParadoxLocalisation.bnf:91` 可知 `property_key ::= PROPERTY_KEY_TOKEN` 仅含单个子节点，因此 `element.nextSibling` 恒为 `null`，导致方法体第 43–52 行对尾随冒号与数字/值的检查完全不可达。
  2. 这直接导致当前单测 `ParadoxLocalisationPsiServiceTest.isLocalisationLocaleLike_propertyKeyAtLineStart`（第 88–98 行）在 `l_english:\n<caret>KEY:0 "Value"`（一个已有完整冒号、编号与字符串的常规属性键）上错误地断言返回 `true`！
  3. **关键边界细节提醒**：如果机械地将第 43 行和第 47 行的 `nextSibling` 全部替换为 `nextLeaf(false)`，当用户在一个已有属性行上方新起一行输入语言区域时（例如 `l_english:\n<caret>\n KEY:0 "Value"`），`element.nextLeaf(false)` 是包含换行符的 `WHITE_SPACE`（`"\n "`），而 `nextElement.nextLeaf(false)` 会跨越换行到达下一行的 `PROPERTY_KEY_TOKEN`（`KEY`），此时第 50 行 `if (nextNextElementType != TokenType.WHITE_SPACE) return false` 会将合法输入误判为 `false`！
- **处置建议**：
  1. 将 `nextSibling` 替换为 `nextLeaf(false)` 时，必须结合换行判断：若 `nextElement` 为 `WHITE_SPACE` 且已包含换行（如 `nextElement.text.any { it.isExactLineBreak() }`），当前行已结束，应当直接返回 `true`，不再检查 `nextNextElement`。
  2. 若 `nextElement` 为同行空白，则继续检查 `nextNextElement`（例如不允许同行后续出现 `:` 之外的键值内容，或若为 `COLON` 则要求冒号后到行尾仅允许空白或无后续节点）。若 `nextElement` 为 `COLON`，则要求其 `nextLeaf(false)` 为 `null` 或 `WHITE_SPACE`（含换行或同行空白）。
  3. 同步修正 [ParadoxLocalisationPsiServiceTest.kt:88-98](../../../src/test/kotlin/icu/windea/pls/localisation/psi/ParadoxLocalisationPsiServiceTest.kt#L88-L98)：将 `<caret>KEY:0 "Value"` 改判为 `false`，并补充行首未写值（`<caret>KEY:`、`<caret>KEY\n OTHER:0 "v"`）返回 `true` 的正例。

### A3. `ParadoxConfigMatchService.kt:327` — 消除子类型匹配辅助链路中的冗余 `definition` 参数

- **注释原文**：`// TODO [review] 3.1.1 除这里以外的 definition 参数应该都可以删去（contextElement 也可以传其他 PSI）？同时也避免误解？`
- **所在文件**：[ParadoxConfigMatchService.kt](../../../src/main/kotlin/icu/windea/pls/lang/match/ParadoxConfigMatchService.kt#L327-L445)（由 `e944b832e0` 标记）
- **关联方法**：[ParadoxMatchOccurrenceService.kt](../../../src/main/kotlin/icu/windea/pls/lang/match/ParadoxMatchOccurrenceService.kt#L25-L46)
- **语义还原与诊断**：
  1. 逐一追踪 `matchesDefinitionForSubtype` 向下调用链可知，`matchesPropertiesForSubtype`、`matchesPropertyForSubtype`、`matchesAliasForSubtype`、`matchesSingleAliasForSubtype` 均透传 `definition: ParadoxDefinitionElement`，但整个调用链里**唯一读取该参数的位置**只有 `matchesPropertiesForSubtype` 第 382 行的 `ParadoxMatchOccurrenceService.evaluate(definition, it)`。
  2. 核查 `ParadoxMatchOccurrenceService.evaluate(contextElement: PsiElement, config: CwtMemberConfig<*>)`：该 `contextElement` 仅用于向 `ParadoxDefineManager.findDefineVariableElement(..., contextElement, project)` 提供上下文范围定位，完全不要求必须是 `ParadoxDefinitionElement`。
  3. 事实上，同文件第 409 行的 `matchesValuesForSubtype` 就直接传入了 `block`（`ParadoxMatchOccurrenceService.evaluate(block, it)`）。
- **处置建议**：
  1. 在 `matchesPropertiesForSubtype` 第 380 行判空 `if (block == null) return false` 之后，将第 382 行改为 `ParadoxMatchOccurrenceService.evaluate(block, it)`，与 `matchesValuesForSubtype` 保持一致。
  2. 从 `matchesPropertiesForSubtype`、`matchesPropertyForSubtype`、`matchesAliasForSubtype` 与 `matchesSingleAliasForSubtype` 移除 `definition` 形参，仅在 `matchesDefinitionForSubtype` 保留 `definition` 用于获取 `definition.block`，消除阅读误解。

### A4. `MarkdownInlineCodeManager.kt:18` — 迁移遗漏测试后移除冗余管理器

- **注释原文**：`// TODO [review] 3.1.1 移除（以及对应测试）`
- **所在文件**：[MarkdownInlineCodeManager.kt](../../../src/main/kotlin/icu/windea/pls/extensions/markdown/MarkdownInlineCodeManager.kt#L18-L74)（由 `e944b832e0` 标记）
- **关联文件与测试**：[MarkdownExtensionManager.kt](../../../src/main/kotlin/icu/windea/pls/extensions/markdown/MarkdownExtensionManager.kt#L54-L117)、[MarkdownInlineCodeManagerTest.kt](../../../src/test/kotlin/icu/windea/pls/extensions/markdown/MarkdownInlineCodeManagerTest.kt#L1-L169)、[MarkdownExtensionManagerTest.kt](../../../src/test/kotlin/icu/windea/pls/extensions/markdown/MarkdownExtensionManagerTest.kt#L307-L371)
- **语义还原与诊断**：
  1. 语义引用检索确认 `MarkdownInlineCodeManager` 在生产代码中**零引用**；全部生产扩展点与 `MarkdownInlineCodeInfo.from` 均已统一使用 `MarkdownExtensionManager`。
  2. 不过核对两份测试文件发现，`MarkdownInlineCodeManagerTest` 第 126–134 行的 `testResolveTarget_localisation_preferredLocale`（覆盖 `ChronicleSettings.getInstance().state.preferredLocale = "l_simp_chinese"` 分支）目前在 `MarkdownExtensionManagerTest` 中**尚未补建**（该缺口亦见于 `report-test-coverage-extensions-integrations-v3.1.1.md` 第 129 行）。此外原测试修改 `preferredLocale` 后未在 `try/finally` 或 `@After` 中复位。
- **处置建议**：
  1. 先将 `testResolveTarget_localisation_preferredLocale`（补充 `preferredLocale` 状态还原）迁移至 [MarkdownExtensionManagerTest.kt](../../../src/test/kotlin/icu/windea/pls/extensions/markdown/MarkdownExtensionManagerTest.kt)。
  2. 随后整体删除 [MarkdownInlineCodeManager.kt](../../../src/main/kotlin/icu/windea/pls/extensions/markdown/MarkdownInlineCodeManager.kt) 与 [MarkdownInlineCodeManagerTest.kt](../../../src/test/kotlin/icu/windea/pls/extensions/markdown/MarkdownInlineCodeManagerTest.kt)。

### A5. `ToolBasedImageSupport.kt:50` — 收拢文件末顶级私有扩展方法

- **注释原文**：`// TODO [review] 3.1.1 这处顶级扩展方法不符合偏好，最好保留到实现类中，也许可以复用或新增通用的扩展方法（如 String.convertPath()）`
- **所在文件**：[ToolBasedImageSupport.kt](../../../src/main/kotlin/icu/windea/pls/images/supports/ToolBasedImageSupport.kt#L50-L60)（由 `e944b832e0` 标记）
- **关联工具**：[StdlibExtensions.kt](../../../src/main/kotlin/icu/windea/pls/core/StdlibExtensions.kt#L452)（已有 `String.convertPath`）、[PathExtensions.kt](../../../src/main/kotlin/icu/windea/pls/core/util/io/PathExtensions.kt)
- **语义还原与诊断**：`668679c8df` 为保留扩展名以兼容外部工具（如 `texconv`、`magick`），在 `ToolBasedImageSupport.kt` 文件末尾添加了顶级私有扩展 `private fun Path.siblingTempPathWithExtension()`。若此类临时路径构造逻辑需继续留存于 `ToolBasedImageSupport`（视后续 C1 决策而定），确实应作为私有成员方法收归 `ToolBasedImageSupport` 类内部，或结合 `String.convertPath` 精简路径扩展名插段拼接，符合仓库类内聚偏好。
- **处置建议**：在确认是否保留 EP 层临时文件逻辑（见 C1）的前提下，将 `siblingTempPathWithExtension` 迁入 `ToolBasedImageSupport` 类体内部作为 `private fun`（内部可用 `fileName.toString().convertPath { b, e -> "$b.${UUID.randomUUID()}.part$e" }` 进一步简化拼接）。

### A6 & A7. `CwtSyntaxHighlighter.kt:13` 与 `CwtHighlighterColorSets.kt:3` — 四门语言语法高亮查表化重构

- **注释原文**：
  - [CwtSyntaxHighlighter.kt:13](../../../src/main/kotlin/icu/windea/pls/cwt/highlighting/CwtSyntaxHighlighter.kt#L13)：`// TODO [review] 3.1.1 将 when 改为 map 访问，map 需要静态且 optimized()，其他自定义语言同理 - 这能带来微小但确定性的性能优化`
  - [CwtHighlighterColorSets.kt:3](../../../src/main/kotlin/icu/windea/pls/cwt/highlighting/CwtHighlighterColorSets.kt#L3)：`// TODO [review] 3.1.1 迁移后移除，考虑迁移到 CwtSyntaxHighlighter.Constants，其他自定义语言同理`
- **关联文档与兄弟实现**：ADR 第 7.2 节（明确单列专题任务）、[OptimizerExtensions.kt](../../../src/main/kotlin/icu/windea/pls/core/OptimizerExtensions.kt#L52)（`Map<K, V>.optimized()`）、[ParadoxScriptSyntaxHighlighter.kt](../../../src/main/kotlin/icu/windea/pls/script/highlighting/ParadoxScriptSyntaxHighlighter.kt)、[ParadoxLocalisationSyntaxHighlighter.kt](../../../src/main/kotlin/icu/windea/pls/localisation/highlighting/ParadoxLocalisationSyntaxHighlighter.kt)、[ParadoxCsvSyntaxHighlighter.kt](../../../src/main/kotlin/icu/windea/pls/csv/highlighting/ParadoxCsvSyntaxHighlighter.kt)
- **语义还原与诊断**：语义引用检索证实四门语言的 `*HighlighterColorSets` 几乎全部仅由对应 `*SyntaxHighlighter` 使用（例如 `CwtHighlighterColorSets` 全部 13 处代码引用均在 `CwtSyntaxHighlighter`；`ParadoxCsvHighlighterColorSets` 全部 6 处代码引用均在 `ParadoxCsvSyntaxHighlighter`）。词法高亮对每个词元高频调用 `getTokenHighlights(tokenType)`，将 14–27 分支的线性 `when` 转为静态 `.optimized()` `Map<IElementType, Array<TextAttributesKey>>` 查找（`map[tokenType] ?: TextAttributesKey.EMPTY_ARRAY`），并将属性数组常驻到 `*SyntaxHighlighter.Constants` 后删除 4 个独立的 `*HighlighterColorSets` 文件，收益清晰且风险极低。
- **处置建议**：按 ADR 第 7.2 节规划另开专题（或在收尾阶段集中执行），一次性统一重构四门语言的 `*SyntaxHighlighter` 与 `*HighlighterColorSets`，并补充或保持对应轻量单测验证每个 `IElementType` 映射不遗漏。

### A8. `SseEvent.kt:63` — 补充 WHATWG SSE 规范与设计取舍说明

- **注释原文**：`// TODO [review] 3.1.1 关于 SSE 的规范，应在 ADR 中以及注释中，更加详细地说明一下`
- **所在文件**：[SseEvent.kt](../../../src/main/kotlin/icu/windea/pls/ai/transport/SseEvent.kt#L63)（由 `5acc974408` 标记）
- **关联文档与测试**：[lightweight-ai-module-v3.1.1.md](../adr/lightweight-ai-module-v3.1.1.md#L68-L73)、[AiStreamDecoderTest.kt](../../../src/test/kotlin/icu/windea/pls/ai/transport/AiStreamDecoderTest.kt)、[AiStreamDecoderEdgeTest.kt](../../../src/test/kotlin/icu/windea/pls/ai/transport/AiStreamDecoderEdgeTest.kt)
- **语义还原与诊断**：`668679c8df` 修复了 `retry:` 对负值/非法字符的处理。核查 `SseParser` 全部逻辑可知，当前实现遵循 WHATWG HTML Living Standard（Server-Sent Events）以下要点，同时存在 2 处值得显式记录的工程取舍：
  1. 规范遵循：首行可选剥离 UTF-8 BOM（`\uFEFF`）、`trimEnd('\r')` 兼容 `CRLF`、`:` 开头行作注释忽略、冒号后最多剥离 1 个前导空格、无冒号行视作值为空的字段名、多行 `data:` 按 `\n` 拼接、`id:` 含 `\u0000` 时忽略、`retry:` 仅接受非负十进制整数（否则保留原值）。
  2. 工程取舍：`dispatch()` 每次派发事件后重置 `currentRetry = null`（使 `SseEvent.retry` 仅反映本帧是否显式下发重连间隔，而 `currentId` 跨帧保留）；`flush()` 在流 EOF 时主动冲刷未以空行结束的尾帧（区别于 WHATWG 标准对未以空行结尾尾帧的丢弃策略，用以兼容部分省略末尾空行的 LLM 聚合网关）。
- **处置建议**：直接补全 `SseParser` KDoc / 行注释及 `lightweight-ai-module-v3.1.1.md` 第 6 节的 SSE 规范细则与上述 2 处工程取舍说明，随后移除此审查注释。

### A9 & A10. `LocalisationAiMatrixTest.kt:204,205` — 对齐 `vic3`/`hoi4` 数据集并去除默认数据集参数

- **注释原文**：
  - 第 204 行：`// TODO [review] 3.1.1 应继续补充 vic3 和 hoi4 的测试用例，使之数据量（关联脚本、包含的本地化条目数）与 stellaris 的对齐`
  - 第 205 行：`// TODO [review] 3.1.1 不应默认指定 dataset 参数（为 AiTestDatasets.STELLARIS_LOCALISATION）`
- **所在文件**：[LocalisationAiMatrixTest.kt](../../../src/test/kotlin/icu/windea/pls/ai/matrix/LocalisationAiMatrixTest.kt#L204-L213)（由 `e944b832e0` 标记）
- **核查事实**：
  1. 数据集规模对比（[AiTestMatrixSupport.kt](../../../src/test/kotlin/icu/windea/pls/ai/matrix/AiTestMatrixSupport.kt#L94-L234) 与 `src/test/testData/ai/` 实文件）：`stellaris_localisation` 含 12 个支撑文件及 28 条同文件 4 分组混排语料；`hoi4_localisation` 仅 3 个支撑文件与 11 条英文/简中条目；`vic3_localisation` 仅 2 个支撑文件与 8 条英文/简中条目。
  2. `runValidDatasetTest` 当前将 `dataset` 默认设为 `AiTestDatasets.STELLARIS_LOCALISATION`，导致多数单参数调用隐式绑定了 Stellaris，可读性差且容易遗漏其余游戏数据集。
- **处置建议**：
  1. 针对第 205 行：立即移除 `runValidDatasetTest` 中 `dataset` 参数的默认值，在各调用处显式传入 `AiTestDatasets.STELLARIS_LOCALISATION`（或对应数据集）。
  2. 针对第 204 行：按 `stellaris_localisation` 的 4 分组混排与引用覆盖思路，扩充 `hoi4_localisation` 与 `vic3_localisation` 的脚本支撑文件（国策、事件、法案、概念、变量等）与本地化条目规模，并同步更新 `LocalisationAiOfflineMatrixTest`（若有期望条目数断言）。

---

## 3. B 类：建议保持现状并移除审查注释（7 项）

### B1 & B2. `ParadoxEventManipulationService.kt:79,88` — 必须保留 `element.project` 参数

- **注释原文**：`// TODO [review] 3.1.1 因为不会用到 CWT 文件中的 PSI，这里应当没有必要传入 project`（第 79、88 行各一处，由 `e944b832e0` 标记并于 `a84cd995e0` 微调）
- **所在文件**：[ParadoxEventManipulationService.kt](../../../src/main/kotlin/icu/windea/pls/lang/manipulation/ParadoxEventManipulationService.kt#L76-L96)
- **关联提交与基础设施**：`cdfb312be8`（Batch 3D 修复）、[ChronicleFacade.kt](../../../src/main/kotlin/icu/windea/pls/ChronicleFacade.kt#L45-L62)、[CwtConfigGroupFileProviders.kt](../../../src/main/kotlin/icu/windea/pls/ep/config/configGroup/CwtConfigGroupFileProviders.kt#L227-L291)、[ChronicleTestManager.kt](../../../src/test/kotlin/icu/windea/pls/test/ChronicleTestManager.kt#L42)、[ParadoxScriptPsiReferenceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/references/ParadoxScriptPsiReferenceTest.kt#L66)
- **反证与分析**：
  1. 虽然 `getEventDeclarationFromEventId` 与 `getEventDeclarationCandidateFromEventId` 仅读取 `eventConfig.nameField` 而不访问 CWT PSI，但 `ChronicleFacade.getConfigGroup(gameType)`（无 `project` 重载）返回的是**应用级**（`defaultProject`）规则分组。
  2. 核查 `CwtProjectLocalConfigGroupFileProvider`（第 241 行 `project.guessProjectDir()`）可知，项目级 `.config/` 目录在 `defaultProject` 下返回 `null`，根本不会加载进应用级规则分组；此外在测试基础设施中，`ChronicleTestManager.getConfigGroups`（第 42 行）仅初始化 `CwtConfigGroupService.getInstance(project)`，**从不初始化应用级单例**。
  3. 正因如此，`cdfb312be8` 才将其从 `getConfigGroup(gameType)` 修复为 `getConfigGroup(element.project, gameType)`；若回退去掉 `element.project`，独立运行 `ParadoxScriptPsiReferenceTest` 与 `ParadoxEventManipulationServiceTest` 时 `configGroup.types[ParadoxDefinitionTypes.event]` 将为空并直接失效，生产环境中项目本地 `.config/` 对 `event` 类型的自定义也将被忽略。
- **处置建议**：**务必保持 `ChronicleFacade.getConfigGroup(element.project, gameType)` 不变**，直接移除第 79、88 行两处审查注释（如需保留解释，可简注“需要兼容项目级及测试注入的规则分组”）。

### B3. `ParadoxLocalisationConceptPsiReference.kt:27` — `databaseObjectExpression` 已由上游过滤

- **注释原文**：`// TODO [review] 3.1.1 可能还是有问题？newElementName 可能只是 databaseObjectExpression 的一部分？`
- **所在文件**：[ParadoxLocalisationConceptPsiReference.kt](../../../src/main/kotlin/icu/windea/pls/lang/references/localisation/ParadoxLocalisationConceptPsiReference.kt#L23-L29)（由 `e944b832e0` 标记）
- **关联代码与测试**：[ParadoxLocalisationPsiReferenceProvider.kt](../../../src/main/kotlin/icu/windea/pls/lang/references/localisation/ParadoxLocalisationPsiReferenceProvider.kt#L62-L68)、[ParadoxPsiExtensions.kt](../../../src/main/kotlin/icu/windea/pls/lang/psi/ParadoxPsiExtensions.kt#L244-L246)、[ParadoxLocalisationPsiImplUtil.kt](../../../src/main/kotlin/icu/windea/pls/localisation/psi/impl/ParadoxLocalisationPsiImplUtil.kt#L438-L443)、[ParadoxLocalisationPsiReferenceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/references/ParadoxLocalisationPsiReferenceTest.kt#L147-L165)
- **核验与分析**：
  1. `ParadoxLocalisationPsiReferenceProvider.getReference(ParadoxLocalisationConceptCommand)` 第 65 行已明确守卫：`if (nameElement.isDatabaseObjectExpression(strict = true)) return null`（即文本含 `:` 的数据库对象表达式不会创建 `ParadoxLocalisationConceptPsiReference`，而是由 `ParadoxDatabaseObjectNode.Reference` 直接在 `ParadoxLocalisationConceptName` 上分段提供引用与重命名）。
  2. 因此，进入 `ParadoxLocalisationConceptPsiReference.handleElementRename` 的永远是简单概念名（如 `['concept_alpha', 'Alpha']`），`newElementName` 就是完整的新概念名；`cdfb312be8` 将 `element.setName(rangeInElement.replace(element.text, newElementName))` 改为 `element.setName(newElementName)` 修复了原先把整串 `['concept_beta', 'Alpha']` 传回 `createConceptName` 导致双重包裹的 BUG，且已有测试验证通过。
- **处置建议**：保持现状并移除该审查注释。

### B4 & B5. `ParadoxComplexExpressionCompletionManager.kt:240,336` — 当前节点补全期间不得提前切换作用域

- **注释原文**：`// TODO [review] 3.1.1 这里改为不再传递 scopeContext 到 context，是可行或者说有意为之的吗？`（第 240、336 行各一处，由 `5acc974408` 标记）
- **所在文件**：[ParadoxComplexExpressionCompletionManager.kt](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/ParadoxComplexExpressionCompletionManager.kt#L239-L267,L335-L363)
- **关联提交与作用域实现**：`06bc958259`、[ParadoxScopeService.kt](../../../src/main/kotlin/icu/windea/pls/lang/scope/ParadoxScopeService.kt#L532-L576)
- **核验与分析**：
  1. `completeForScopeFieldExpression` / `completeForValueFieldExpression` / `completeForVariableFieldExpression` / `completeForCommandExpression` 的外层循环在经过**前序已完成节点**（`offsetInExpression > node.rangeInExpression.endOffset`）时，已经执行过 `scopeContextFromNode = scopeContextFromNode.switchFromNode(node, element)` 并将其传入 `context.scopeContext`。
  2. 当进入 `completeForScopeNode`（第 239 行）或 `completeForCommandScopeNode`（第 335 行）时，光标正位于**当前节点 `node` 内部**（即正在补全 `node` 的参数或前缀值）。此时 `node` 本身的解析尚未完成，且 `node` 的入参语义应基于进入 `node` **之前**的作用域 `scopeContextFromNode`（参见同文件第 279 行 `completeForValueFieldNode` 的注释“这里没有必要切换作用域上下文”）。
  3. 核查 `ParadoxScopeService.evaluateScopeContextFromNode`（第 532–575 行）可知：若在补全当前节点时预先调用 `switchFromNode(node, element)`，对于带固定 `output_scope` 的链接（例如 `inputScopes = { country }`、`outputScope = fleet` 的 `arg_scope(...)`）会错误地把参数补全上下文切为 `fleet`；对于依赖数据源传递作用域的链接（`outputScope == null`，如 `event_target:`）且 `valueNode` 尚不完整时，则会直接落入 `ParadoxScopeContext.resolveUnknown(inputScopeContext)` 从而丢失原有作用域。
- **处置建议**：`06bc958259` 不再对当前正在补全的节点调用 `switchFromNode` 是完全正确且必要的，建议保持现状，移除两处审查注释（可仿照第 279 行保留一条简短说明注释）。

### B6. `ParadoxParameterSupportFactory.kt:394` — `*/-` 是代码补全期间裸标识解析的必需路径

- **注释原文**：
  ```kotlin
  // TODO [review] 3.1.1 这里的兼容性处理真的是有必要的吗？
  //  - 基于目前的实际游戏行为，参数值都是属性值（k = v），而非直接的值（k = { v }）
  //  - 另外回退为 return selectScope { element.queryParentBy("*/*").asProperty() } 后，ParadoxParameterSupportFactoryTest 仍然可以通过
  ```
- **所在文件**：[ParadoxParameterSupportFactory.kt](../../../src/main/kotlin/icu/windea/pls/lang/resolve/util/ParadoxParameterSupportFactory.kt#L393-L401)（由 `a84cd995e0` 标记）
- **关联提交、调用链与测试**：`06bc958259`、[ParadoxParameterManager.kt](../../../src/main/kotlin/icu/windea/pls/lang/util/ParadoxParameterManager.kt#L219-L253)、[ParadoxSelectScopeImpl.kt](../../../src/main/kotlin/icu/windea/pls/lang/select/ParadoxSelectScopeImpl.kt#L255-L279)、[ParadoxScriptCompletionTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/codeInsight/completion/ParadoxScriptCompletionTest.kt#L532-L548)
- **反证与分析**：
  1. 维护者判断 `k = v` 与 `k = { v }` 在完整脚本中的语义是对的，但忽略了**代码补全插入占位符时的 PSI 结构**！
  2. 当用户在触发器/效果/内联脚本调用块内输入参数名但尚未敲入 `=` 时（即 `my_effect = { <caret> }`，对应 [ParadoxScriptCompletionTest.kt:532-548](../../../src/test/kotlin/icu/windea/pls/lang/codeInsight/completion/ParadoxScriptCompletionTest.kt#L532-L548)）：IntelliJ 会插入 `dummyIdentifier = "windea"`，此时它被解析为直接挂在 `ParadoxScriptBlock` 下的 `ParadoxScriptString`（即 `ParadoxScriptValue`），而非 `ParadoxScriptPropertyKey`。
  3. 跟踪 `ParadoxSelectScopeImpl.queryParentBy`（第 255–279 行）：当 `element` 为 `ParadoxScriptString` 时，`element.parent` 为 `ParadoxScriptBlock`（即 `ParadoxScriptValue`）。若只走 `"*/*"`，第一段 `*` 要求父节点是 `ParadoxScriptProperty`，对 `ParadoxScriptBlock` 直接返回 `null`；只有 `"*/-"` 才能先以 `"-"` 匹配 `ParadoxScriptBlock`，再向上以 `"*"` 匹配外层的 `my_effect` 属性！
  4. `ParadoxParameterSupportFactoryTest` 之所以回退后仍能通过，是因为其 `From.Argument` 用例仅测试了已写全的 `p1Prop.propertyKey` 与 `ip1Prop.propertyKey`，未直接覆盖 `ParadoxScriptString`；而一旦删除 `"*/-"`，[ParadoxScriptCompletionTest.kt:532-548](../../../src/test/kotlin/icu/windea/pls/lang/codeInsight/completion/ParadoxScriptCompletionTest.kt#L532-L548) 的参数名补全将立刻失败。
- **处置建议**：**必须保留 `"*/-"` 分支**。建议移除审查注释，改为保留一行注释说明“代码补全时未输入 `=` 的裸标识符会解析为块内直接值 `ParadoxScriptString`”，并顺手在 `ParadoxParameterSupportFactoryTest` 补测一个 `ParadoxScriptString` 传入 `From.Argument` 的用例防止后续误删。

### B7. `IntroduceLocalScriptedVariableHandler.kt:71` — 含参变量名回退行为合理（修正注释例举笔误）

- **注释原文**：`// TODO [review] 3.1.1 如果无法获取 idElement，例如名字中带参数（如 @var$n$），这里仍然会回退到外层 PSI（如 var$n$），不过应该问题不大`
- **所在文件**：[IntroduceLocalScriptedVariableHandler.kt](../../../src/main/kotlin/icu/windea/pls/lang/refactoring/actions/IntroduceLocalScriptedVariableHandler.kt#L71-L75)（由 `a84cd995e0` 标记）
- **关联代码**：`4724eae96c`、[ChronicleInternalSettings.kt](../../../src/main/kotlin/icu/windea/pls/base/settings/ChronicleInternalSettings.kt#L16)、[ParadoxScriptPsiImplUtil.kt](../../../src/main/kotlin/icu/windea/pls/script/psi/impl/ParadoxScriptPsiImplUtil.kt#L417-L440)
- **核验与分析**：`4724eae96c` 已修复常规场景下内联模板丢失 `@` 前缀的缺陷；默认变量名来自 `ChronicleInternalSettings.defaultScriptedVariableName`（默认 `"var"`），正常必能获取 `idElement`（即不含 `@` 的 `SCRIPTED_VARIABLE_NAME_TOKEN`）。仅当内部设置被用户改为含 `$` 参数的名称时，`idElement` 才为 `null` 并回退到外层 `variableName` / `newVariableReference`（注意外层节点实际文本是含 `@` 的 `@var$n$` 而非 `var$n$`），此时作为兜底可避免 `NullPointerException` 且不影响正常用户流程。
- **处置建议**：保持现状并移除审查注释。

---

## 4. C 类：存在设计权衡、契约分歧或远期重构项（11 项）

### 4.1 C1：绑定 `3.1.1` 的设计与调试决策项（7 项）

#### C1-1. `ImageService.kt:98`、`DefaultImageSupport.kt:34`、`DefaultImageSupport.kt:42` — 图片格式转换的临时文件与静默删除分层边界

- **注释原文**：
  - [ImageService.kt:98](../../../src/main/kotlin/icu/windea/pls/images/ImageService.kt#L98)：`// TODO [review] 3.1.1 为了聚焦职责，可能应移除这里的文件静默删除逻辑？ - 至少在当前级别（对于调用处，可能应显式采用类似逻辑）`
  - [DefaultImageSupport.kt:34](../../../src/main/kotlin/icu/windea/pls/images/supports/DefaultImageSupport.kt#L34)：`// TODO [review] 3.1.1 这里的临时文件（在EP实现类这个级别，乃至 ImageService 中服务方法的级别）可能是冗余的？测试代码可能应主动使用临时文件路径？`
  - [DefaultImageSupport.kt:42](../../../src/main/kotlin/icu/windea/pls/images/supports/DefaultImageSupport.kt#L42)：`// TODO [review] 3.1.1 为了聚焦职责，可能应移除这里的文件静默删除逻辑？ - 至少在当前级别（对于调用处，可能应显式采用类似逻辑）`
- **关联提交与调用方**：`668679c8df`（Phase 7 复核加固）、[ConvertImageFormatAction.kt](../../../src/main/kotlin/icu/windea/pls/images/actions/ConvertImageFormatAction.kt#L298-L321)、[ToolBasedImageSupport.kt](../../../src/main/kotlin/icu/windea/pls/images/supports/ToolBasedImageSupport.kt#L38-L47)、[ImageServiceOfflineEdgesTest.kt](../../../src/test/kotlin/icu/windea/pls/images/ImageServiceOfflineEdgesTest.kt#L112-L215)
- **深层分析与权衡**：
  1. 唯一生产调用方 `ConvertImageFormatAction.convertTask` 自身已经显式使用 `imagesTempPath` 下的临时文件调用 `ImageService.convertImageFormat`，再原子移动并 `finally { tempPath.deleteQuietly() }`。
  2. 但同时，`ImageService` 与 `ImageSupport` 属于公共 `@Service` 与扩展点接口，在多个测试中被直接传入最终 `targetPath`（有时是已存在的有效文件）。如果直接撤掉 `DefaultImageSupport`/`ToolBasedImageSupport` 中的 `.part` 临时文件并撤掉 `ImageService.checkTargetPath` 的清理，会出现两个直接问题：一是某个先试用的 `ImageSupport` EP 失败后留下半残或 0 字节文件并破坏已有目标；二是 `ImageServiceOfflineEdgesTest` 第 112–134 行专门契约了“转换失败不破坏预置目标、也不残留新建残缺文件”将随之失效。
- **可选决策方案（建议主对话拍板）**：
  - **方案 1（单层契约收敛，推荐）**：将 `.part` 临时文件与原子落位统一上提到 `ImageService.doConvertImageFormat`（或保留在调用侧，但由 `ImageService` 对每个 EP 传 `partPath`，成功后 `moveToAtomically(targetPath)` 并清理 `partPath`），从而让 `DefaultImageSupport` 与 `ToolBasedImageSupport` 保持无状态纯转换实现（各自移除 `.part` 与 `deleteQuietly`），同时仍对外保证 `ImageService` 公共 API 安全。注意此方案下需将 `ImageServiceOfflineEdgesTest` 第 112–134 行的测试主体从 `DefaultImageSupport` 提升到 `ImageService`。
  - **方案 2（调用方全责契约）**：明确规定 `ImageService.convertImageFormat(Path, Path, ...)` 与 `ImageSupport` 要求调用方自行保证传入临时目标路径并负责清理；移除 EP 的 `.part` 逻辑与 `ImageService.checkTargetPath` 静默删除，并重写 `ImageServiceOfflineEdgesTest` 对应契约测试。
  - **方案 3（保持现状）**：维持当前三层防御，仅移除审查注释。

#### C1-2. `ParadoxConfigService.kt:204` — 递归标记必要性澄清与钩子下沉权衡

- **注释原文**：
  ```kotlin
  // TODO [review] 3.1.1 在这里进行的递归标记真的是必要的吗？
  //  - ParadoxInlineScriptService.getInferredContextConfigsFromUsages 中同样且已经进行了递归标记
  //  - 即使必要，应当可以有其他更合适的位置，尽量避免再次检查 resolvingStack 和 is CwtInlineScriptFileConfigContextProvider
  ```
- **所在文件**：[ParadoxConfigService.kt](../../../src/main/kotlin/icu/windea/pls/lang/resolve/ParadoxConfigService.kt#L184-L218)（由 `a84cd995e0` 标记）
- **关联代码与测试**：[CwtConfigContextProviders.kt](../../../src/main/kotlin/icu/windea/pls/ep/resolve/config/CwtConfigContextProviders.kt#L329-L336)、[ParadoxInlineScriptService.kt](../../../src/main/kotlin/icu/windea/pls/lang/resolve/ParadoxInlineScriptService.kt#L121-L160)、[ParadoxInlineScriptServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/resolve/ParadoxInlineScriptServiceTest.kt#L176-L185)、[ParadoxInlineScriptRecursionDetectionTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/resolve/ParadoxInlineScriptRecursionDetectionTest.kt#L45)、[ParadoxConfigServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/resolve/ParadoxConfigServiceTest.kt#L183-L204)
- **明确结论与待权衡点**：
  1. **首先澄清：该递归标记逻辑目前完全必要，绝不能直接删除！** 实测链路追踪表明，当 `cycle_a -> cycle_b -> cycle_a` 通过 `ParadoxInlineScriptService.hasRecursion(context)` -> `context.getConfigs()` -> `ParadoxConfigService.getConfigsForConfigContext` 解析时，外层 `ctxA` 首先在第 185 行 `withRecursionCheck(cacheKey(cycle_a))` 登记；当经由 `cycle_b` 再次回溯到 `cycle_a` 时，**会在第 185 行的缓存键递归守卫处直接截断返回 `null`**，根本不会再次进入 `CwtInlineScriptFileConfigContextProvider.getConfigs` 与 `ParadoxInlineScriptService.getInferredContextConfigsFromUsages`。如果删掉第 207–216 行，`ctxA.inlineScriptHasRecursion` 将永远停留在 `getInferredContextConfigsFromUsages` 开头写入的 `false`，`ParadoxInlineScriptServiceTest` 与 `ParadoxInlineScriptRecursionDetectionTest` 均会失败。
  2. **架构分层优化权衡**：维护者第二条直觉非常敏锐——`ParadoxConfigService` 作为通用规则上下文服务，直接引用 `is CwtInlineScriptFileConfigContextProvider` 与 `it.inlineScriptExpression` 存在跨向内联脚本语义的耦合。若希望解除该硬编码耦合，可在 `CwtConfigContextProvider` 接口新增一个默认空实现钩子（如 `fun onGetConfigsRecursion(context: CwtConfigContext, resolvingStack: Collection<CwtConfigContext>) {}`），在 `ParadoxConfigService` `?: run` 分支中仅调用 `context.provider.onGetConfigsRecursion(context, resolvingStack)`，由 `CwtInlineScriptFileConfigContextProvider` 自行负责标记 `inlineScriptHasRecursion`。由于需要变更 `ep/` 接口签名并重构 `ParadoxConfigServiceTest`，建议由主对话决策是否在 `v3.1.1` 顺带重构或保持现状。

#### C1-3 & C1-4. `CwtCompletionFactory.kt:59` 与 `CwtCompletionTest.kt:221` — `cardinality` 补全去重机制与生产环境实测排查

- **注释原文**：
  - [CwtCompletionFactory.kt:59](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/CwtCompletionFactory.kt#L59)：`// TODO [review] 3.1.1 为什么要去掉 .withCompletionId()？另外生产环境这里似乎不生效，可能需要调试。`（由 `5acc974408` 标记）
  - [CwtCompletionTest.kt:221](../../../src/test/kotlin/icu/windea/pls/lang/codeInsight/completion/CwtCompletionTest.kt#L221)：`// TODO [review] 3.1.1 似乎并不生效，可能需要人工调试来排查`（由 `8e67ec143f` 标记）
- **关联提交与代码**：`06bc958259`、[CwtCompletionManager.kt](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/CwtCompletionManager.kt#L153-L204)、[_extensions.kt](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/_extensions.kt#L38-L40)、[CwtCompletionContext.kt](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/CwtCompletionContext.kt#L118-L172)、[schema.cwt](../../../cwt/core/internal/schema.cwt#L444-L449)
- **语义还原与诊断**：
  1. **为何必须去掉 `.withCompletionId()`**：`CwtCompletionFactory.forCardinality()` 仅在 `CwtCompletionManager.completeBySchemaExpression` 第 202 行调用，并经过 `wrapForConfig`（`CwtCompletionFactory.kt:145-146`）与 `addToResult` -> `computeElement`（`_extensions.kt:38-40`）。其中 `wrapForConfig` 自己执行了一次 `if (!context.completionIds.add(completionId)) return null` 却保留了原 `lookupElement` 返回；在 `06bc958259` 之前，`LOOKUP_ELEMENT_CARDINALITY` 带有 `.withCompletionId()`，导致后续 `computeElement` 对同一个 `completionId` 再次执行 `completionIds.add(id)` 必然返回 `false`，把 4 个候选项 `"0..1"`, `"1..1"`, `"0..inf"`, `"1..inf"` **全部丢弃**！（同类的 `forKeyword()` / `forBool()` 之所以没出问题，是因为 `wrapForConfig` 第 120 行提前 `return lookupElement` 跳过了第 146 行；而 `forSchemaConstant` 等其他方法同样都不加 `.withCompletionId()`。）
  2. **“生产环境似乎不生效”的可能原因**：一方面，`06bc958259` 修复前 `.withCompletionId()` 确实会导致生产环境完全不出候选项；另一方面，即使在 `06bc958259` 之后，以下场景仍需要维护者在真实 IDE（`runIde`）下断点排查：
     - 当 `## cardinality = <caret>` 位于 `types = { ... }` 等已被 `schema.cwt` 匹配且非 `$$declaration` 的结构内（`contextConfigs` 非空，例如 `localisation = { $scalar = $scalar }` 仅有 `required`/`optional`/`primary`），系统按 Schema 规则不会回退到 `$$declaration`。
     - 需确认在真实项目 `.config/` 文件或 standalone `.cwt` 文件下、`0..` 部分前缀或紧邻 `=` 无空格等输入状态下，`CwtCompletionContextFactory.getConfigGroup`、`getExpressionElement` 与 `Cwt.flex` 的实际 Token 是否能稳定进入 `completeByDeclarationConfig` / `completeByOptionConfigs`。
- **处置建议**：
  1. 确认 `.withCompletionId()` 的移除合理性（或进一步将 `wrapForConfig` 中的去重职责与 `computeElement` 解耦，避免后续再次踩坑）。
  2. 由维护者在 `runIde` 针对真实 `.cwt` 规则文件调试 `## cardinality = <caret>` 一次；若确认已正常生效（原问题系旧构建中 `.withCompletionId()` 双重去重所致），即可直接清理这两处审查注释。

#### C1-5. `LocalisationAiMatrixTest.kt:206` — `model × operation × dataset` 组合矩阵边界权衡

- **注释原文**：`// TODO [review] 3.1.1 应覆盖所有 model x operation x dataset`
- **所在文件**：[LocalisationAiMatrixTest.kt](../../../src/test/kotlin/icu/windea/pls/ai/matrix/LocalisationAiMatrixTest.kt#L206)（由 `e944b832e0` 标记）
- **权衡分析**：`LocalisationAiMatrixTest` 面向 **10 家真实在线提供商端点**（受 `ChronicleAssume.includeAi` 门控）。若对每家提供商的多个候选模型 × 2 种操作（`TRANSLATE` / `POLISH`）× 3 个游戏数据集（`Stellaris` / `HOI4` / `Vic3`）做全量展开，单次运行会触发 60+ 次甚至上百次真实 API 调用，带来显著费用、执行耗时及并发限流抖动。
- **处置建议**：建议主对话明确分工边界——在离线测试 `LocalisationAiOfflineMatrixTest` 中用 `MatrixFailureCollector` 覆盖完整的 `protocol/model × operation × dataset` 笛卡尔积；而在真实端点 `LocalisationAiMatrixTest` 中保持分层抽样（例如主力提供商覆盖全数据集与双操作，其余提供商覆盖代表性冒烟组合），避免在线测试膨胀失控。

### 4.2 C2：三笔提交内未写明 `3.1.1` 的远期重构项（4 项）

> [!NOTE]
> 以下 4 处均出自 `e944b832e0` 或 `5acc974408` 提交，但注释文本未写明 `3.1.1`（而是标注了 `[api-refactor]` 或 `[complex-expression-refactor]`），按任务要求一并纳入核查并注明。

#### C2-1 & C2-2. `lang/_extensions.kt:78` 与 `StellarisTechnologyCardBuilder.kt:169` — `[api-refactor]` 延后移除项

- **注释原文与出处**：
  - [lang/_extensions.kt:78](../../../src/main/kotlin/icu/windea/pls/lang/_extensions.kt#L78)（`e944b832e0`）：`// TODO [review] [api-refactor] 在后续版本中移除这两个扩展方法,以及部分相关代码`（对应第 79 行 `ParadoxDefinitionElement.getDefinitionData` 与第 80 行 `getDefinitionPresentation`）
  - [StellarisTechnologyCardBuilder.kt:169](../../../src/main/kotlin/icu/windea/pls/lang/presentation/StellarisTechnologyCardBuilder.kt#L169)（`e944b832e0`）：`// TODO [review] [api-refactor] 考虑在后续版本中移除这个方法（包括调用处的代码）`（对应第 175 行无参 `build(): JComponent?`）
- **引用核验**：
  - `getDefinitionData` 目前在生产代码中仍有 **20+ 处活跃调用**（涵盖 `StellarisTechnologyCardBuilder`、`ParadoxSpriteManager`、`ParadoxTechTreeDiagramProvider`、`ParadoxDefinitionUsagesSearcher`、`ParadoxTechnologyManager`、`ParadoxEconomicCategoryService` 等）；`getDefinitionPresentation` 目前生产零调用。
  - `StellarisTechnologyCardBuilder.build()`（无参重载）仍被 [StellarisTechnologyCardPresentation.doCreateComponent](../../../src/main/kotlin/icu/windea/pls/model/presentation/ParadoxDefinitionPresentationPresets.Stellaris.kt#L27)（唯一生产调用方）以及 [StellarisTechnologyCardBuilderTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/presentation/StellarisTechnologyCardBuilderTest.kt#L37) 直接使用。
- **处置建议**：两项均明确面向 `v3.1.2+` 的 API 重构周期（承接 `239378f45f`、`f56711753c`、`274919cedf` 的前置包迁移），`v3.1.1` 无需提前拆除。建议保持代码与 `[api-refactor]` 注释留存，不将其作为 `v3.1.1` 发版阻塞项（可选在后续决定是否将零引用的 `getDefinitionPresentation` 顺手清理）。

#### C2-3 & C2-4. `ParadoxComplexExpressionCompletionManager.kt:937,944` — `[complex-expression-refactor]` 公共工具方法提取项

- **注释原文与出处**：
  - [ParadoxComplexExpressionCompletionManager.kt:937](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/ParadoxComplexExpressionCompletionManager.kt#L937)（`5acc974408`）：`// TODO [review] [complex-expression-refactor] 考虑提取为公开的工具方法`（对应 `private fun matchLinkPrefix`）
  - [ParadoxComplexExpressionCompletionManager.kt:944](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/ParadoxComplexExpressionCompletionManager.kt#L944)（`5acc974408`）：`// TODO [review] [complex-expression-refactor] 考虑提取为公开的工具方法`（对应 `private fun fromArgument`）
- **引用核验**：`matchLinkPrefix` 与 `fromArgument` 目前仅在 `ParadoxComplexExpressionCompletionManager` 内部各自被调用 4 次（对应脚本作用域、脚本值域、本地化作用域、本地化值域 4 条动态链接补全路径）。
- **处置建议**：目前生产其他模块尚无直接复用点，属于复杂表达式专题重构（`[complex-expression-refactor]`）的候选公共原语。建议 `v3.1.1` 维持私有并保留注释，待后续统一整理复杂表达式解析与补全公共 API 时再提取。

---

## 5. 未纳入（非 `3.1.1`）索引表

以下 `TODO [review]` 注释既未绑定到 `3.1.1`，也不属于 `e944b832e0`、`5acc974408`、`a84cd995e0` 三笔提交，依规仅作索引记录：

| 文件路径 | 行号 | 注释摘要 |
| --- | --- | --- |
| [ParadoxDefinitionDataService.kt](../../../src/main/kotlin/icu/windea/pls/lang/data/ParadoxDefinitionDataService.kt#L7) | 7 | `// TODO [review] [api-refactor] 重构相关代码` |
| [ParadoxDefinitionPresentationService.kt](../../../src/main/kotlin/icu/windea/pls/lang/presentation/ParadoxDefinitionPresentationService.kt#L7) | 7 | `// TODO [review] [api-refactor] 重构相关代码` |

---

## 6. 维护者定案与后续执行口径（2026-12-17）

经对照本报告展开审查讨论后，确立如下统一处理口径：

1. **暂缓 / 另行处理的条目（保留原 `TODO [review]` 注释）**：
   - `A6 & A7`（`CwtSyntaxHighlighter.kt:13`、`CwtHighlighterColorSets.kt:3`）：`syntaxHighlighter` 查表优化留待专题对话统一处理。
   - `A9`（`LocalisationAiMatrixTest.kt:204`）：扩充 `vic3` 与 `hoi4` 本地化测试数据集以对齐 `stellaris` 规模，留待单独迭代处理。
   - `C2`（`lang/_extensions.kt:78`、`StellarisTechnologyCardBuilder.kt:169`、`ParadoxComplexExpressionCompletionManager.kt:937,944`）及未纳入的 2 处 `[api-refactor]`：维持原远期重构标签不变。
2. **本轮确认实施与保留现状的条目**：
   - **A 类（除 A6、A7、A9 之外）与 B 类全部按报告建议落实**：实施 `A1`、`A2`（含 `nextLeaf(false)` 换行边界防护与测试修正）、`A3`、`A4`（迁移遗漏偏好语言测试并复位后删除冗余管理器）、`A8`、`A10`（去除默认 `dataset` 参数），并在 `B6` 补充 `ParadoxScriptString` 传入 `From.Argument` 的回归用例。
   - **`C1-1`（连带 `A5`）采用方案 1**：将 `.part` 临时文件、原子移动落位与失败静默删除统一上收到 `ImageService.doConvertImageFormat`，移除 `DefaultImageSupport` 与 `ToolBasedImageSupport` 中的 EP 级临时文件与清理代码（含移除顶级扩展 `siblingTempPathWithExtension`），并将失败防毁旧图契约测试提升至 `ImageService`。
   - **`C1-2` 新增默认空实现钩子 `onConfigsRecursion`**：在 `CwtConfigContextProvider` 新增 `fun onConfigsRecursion(context: CwtConfigContext, resolvingStack: Collection<CwtConfigContext>) {}`，由 `CwtInlineScriptFileConfigContextProvider` 自行负责递归标记，解除 `ParadoxConfigService` 对具体提供器与内联脚本属性的直接耦合。
   - **`C1-3 & C1-4` 确认生产有效**：确认 `cardinality` 补全在移除 `.withCompletionId()` 后于生产环境已恢复正常（先前失效确系双重去重所致），保留现行实现并完善说明。
   - **`C1-5` 采纳分层边界**：`LocalisationAiMatrixTest` 在线端点保持分层抽样而不展开全量笛卡尔积，完整组合矩阵由离线测试承担（测试数据本身后续按 `A9` 单独迭代补充）。
3. **注释与 ADR 归档要求**：
   - 本轮处理完的原有 `TODO [review] 3.1.1` 注释（若所在位置未整体删除）不直接擦除，而是扩展重写为多行 `NOTE 3.1.1` 备忘注释，详述问题成因、采用方案与设计依据。
   - 同步在 `documents/notes/adr/test-improvement-and-coverage-v3.1.1.md`（及 `SseEvent` 涉及的 `lightweight-ai-module-v3.1.1.md`）中补充简要定案说明。
