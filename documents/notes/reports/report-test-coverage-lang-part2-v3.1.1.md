# 测试覆盖度分析报告 - `lang` 模块第 2 部分（v3.1.1）

> - 版本：`v3.1.1`
> - 日期：`2026-12-12`
> - 状态：`调研快照`
> - 范围：`src/main/kotlin/icu/windea/pls/lang/` 下除第 3 部分核心链路（`analysis/`、`codeInsight/completion/`、`data/`、`index/`、`injection/`、`match/`、`overrides/`、`psi/`、`references/`、`resolve/`、`scope/`、`search/`、`select/`、`type/`）之外的全部用户交互、编辑、修复、视图、检查与工具子系统，对应 `src/test/kotlin/icu/windea/pls/lang/`、`src/test/testData/` 与 `src/test/kotlin/icu/windea/pls/test/issues/` 中的直接与间接回归覆盖
> - 规范与基线：[test-improvement-and-coverage-v3.1.1.md](../adr/test-improvement-and-coverage-v3.1.1.md)、[testing.md](../guidelines/testing.md)、[report-test-coverage-languages-v3.1.1.md](report-test-coverage-languages-v3.1.1.md)

---

## 1. 报告概述

### 1.1 模块范围与架构边界

本报告对 `icu.windea.pls.lang` 模块第 2 部分开展只读测试覆盖度与静态代码审计，覆盖范围如下：

- 根级文件：`src/main/kotlin/icu/windea/pls/lang/*.kt`（语言与文件类型、文件变更收集器、文件类型重载器、图标提供器、模块渲染工厂、线程上下文与扩展/反射访问器）。
- 检查、修复与意图：`actions/`、`intentions/`、`inspections/`、`fixes/`。
- 编辑器与展示增强：`editor/`、`highlighting/`、`folding/`、`diff/`。
- 查找、导航与结构视图：`findUsages/`、`hierarchy/`、`navigation/`、`presentation/`、`projectView/`、`usages/`。
- 重构、文本操控与通用管理：`manipulation/`、`refactoring/`、`tools/`、`util/`。
- 平台监听、根库、编码与 UI：`listeners/`、`roots/`、`vfs/`、`ui/`。
- 代码洞察非补全子系统：`codeInsight/*.kt` 及 `codeInsight/` 下除 `completion/` 之外的全部子包（`color/`、`documentation/`、`generation/`、`highlighting/`、`hints/`、`markers/`、`navigation/`、`parameterInfo/`、`template/`、`type/`）。

在统计与审计边界上：

- 第 2 部分共包含 `656` 个生产 `.kt` 文件（无手写 Java 文件），对应 `src/test/kotlin/icu/windea/pls/lang/` 下 `90` 个直接测试文件与 `692` 个启用中的 `@Test` 方法（无 `@Ignore` 或注释掉的 `// @Test`）。
- 本报告严格遵循 [test-improvement-and-coverage-v3.1.1.md](../adr/test-improvement-and-coverage-v3.1.1.md) 第 4 节核校后的规范口径：`@see` 仅约束明确具名类型且豁免 `...ExtensionsTest` 与多文件集成套件；矩阵测试按是否依赖平台夹具采取 `Parameterized` + `Enclosed` 或 `MatrixFailureCollector` 分层策略；对称往返校验与受控矩阵测试可作为“一对多”理性例外。
- 跨模块调用或由 `issues/`（25 个测试类）与 `test/chronicle/` 快照测试（`ChronicleInspectionBasedSnapshotTest`、`ChronicleAnnotatedSnapshotTest`）触发的保护路径仅作间接覆盖记录，不替代第 2 部分子包自身的直接单测与专项集成测试。

### 1.2 总体统计与可测性分层

#### 生产包规模与直接测试分布（656 生产 / 90 直接测试类 / 692 `@Test`）

| 子包 / 分组 | 生产文件数 | 直接测试类数 | `@Test` 数 | 直接测试覆盖现状 | 间接覆盖（`issues/` 与 `chronicle/`） |
|---|---:|---:|---:|---|---|
| `actions/` | 39 | 0 | 0 | 全部空白（含可测路径/引用提供器、目录补全与 CSV 行列动作，以及弹出菜单/设置跳转胶水） | 无直接 `issues/` 映射 |
| `intentions/` | 40 | 16 | 147 | 覆盖文本改写、成员排版、注入模式、表达式求值替换与颜色/语言切换等 16 类；`ParadoxCopyIntentionService`、`CopyOnElementIntentions`、本地化变量值替换与其余本地化替换意图空白 | `features/intentions/`（1 文件） |
| `inspections/` | 114 | 29 | 256 | 仅覆盖 `csv/expression`（4）、`localisation/common`（3/14）、`overrides`（6/7）、`script/common`（6/15）、`script/event`（3/5）、`script/expression`（7/7）；`statement`、`complexExpression`、`inlineScript`、`definitionInjection`、`scope`、`suppress` 与 `lints` 直接测试为空白 | `Issue142`、`284`、`288`、`369`、`374`、`383`、`385`、`386`、`396TigerLint`、`429`、`430`、`456`、`464`、`468`；`ChronicleInspectionBasedSnapshotTest` |
| `fixes/` | 23 | 0 | 0 | 无直接测试；仅少数快速修复被代码检查附带注册但极少被实际 `launchAction` 执行 | 无专项快速修复触发断言 |
| `editor/` | 12 | 0 | 0 | `ParadoxScriptSemanticWordSelectionHandler`、`ParadoxLocalisationSemanticWordSelectionHandler`、`ParadoxSemanticTypedHandler` 及 9 个通知/工具栏提供器均空白 | 无 |
| `highlighting/` | 4 | 0 | 0 | 3 个语义注释器无直接测试（颜色常量载体 1 个无需单测） | `Issue390Test`、`Issue412Test` 覆盖部分脚本高亮片段 |
| `folding/` | 3 | 0 | 0 | `ParadoxExpressionFoldingBuilder`、`ParadoxScriptedVariableReferenceFoldingBuilder`、`ParadoxVariableOperationExpressionFoldingBuilder` 全部空白 | 无 |
| `diff/` | 10 | 0 | 0 | 全部空白（Diff 链、请求构造、同步器与动作弹窗胶水） | 无 |
| `findUsages/` | 18 | 0 | 0 | 4 个 `FindUsagesProvider`、4 个 `WordScanner`、4 个 `Handler/Factory`、3 个 `Options` 与 3 个弹窗全部空白 | 仅 `refactoring/rename/` 间接走查部分用法检索 |
| `hierarchy/` | 18 | 0 | 0 | 3 个树结构、2 个节点描述符、1 个管理器与 12 个浏览器/动作/设置类全部空白 | 无 |
| `navigation/` | 9 | 0 | 0 | `ChronicleChooseByNameUtil`、6 个 `ChooseByNameContributor` 与 2 个导航元素全部空白 | 无 |
| `presentation/` | 4 | 1 | 3 | `StellarisTechnologyCardBuilderTest` 覆盖卡片模型/资产/构建三段隔离；`ParadoxDefinitionPresentationService` 与 `ParadoxDefinitionPresentationUtil` 空白 | `features/diagram/`（6 文件） |
| `projectView/` | 16 | 0 | 0 | 全部空白（自定义项目视图窗格、节点与装饰器） | 无 |
| `usages/` | 7 | 0 | 0 | 2 个 `UsageTypeProvider`、3 个分组规则提供器与 2 个常量对象全部空白 | 无 |
| `manipulation/` | 11 | 5 | 21 | 覆盖配置展开、脚本/本地化/CSV 文件遍历与本地化操纵服务；`ParadoxConditionalStatementManipulationService`、`ParadoxScopeCallStatementManipulationService`、`ParadoxEventManipulationService`、`ParadoxScopeAwareManipulationService`、`ParadoxSyntaxManipulationService` 空白（部分由 `intentions/` 间接走查） | `features/walking/`（6 文件）与 `intentions/` 间接覆盖 |
| `refactoring/` | 50 | 7 | 16 | 仅 `refactoring/rename/` 有 7 个重命名集成测试（含主要重命名器与校验器）；`refactoring/inline/`（5 个处理器、5 个句柄、5 个弹窗、1 个描述符）、`refactoring/actions/`（5 个引入变量动作/句柄/弹窗）、`ParadoxNameSuggestionProvider` 及参数校验器空白 | `features/refactoring/`（69 文件） |
| `tools/` | 4 | 2 | 23 | `SpecialPathServiceTest`（9）与 `SpecialUrlServiceTest`（14，含 8 个受外部网络门控）存在，但包含多处无断言烟雾用例 | 无 |
| `util/` | 54 | 17 | 202 | 覆盖 `ParadoxExpressionManager`、`ParadoxDefinitionManager`、`ParadoxDefinitionInjectionManager`、定义缓存、`ParadoxParameterContextManager`、`ParadoxLocalisationManager`（部分）、4 个求值器与 7 个渲染器；其余 30 余个管理器、`ParadoxNameValidators`、`ParadoxMarkerManager`、`ParadoxComplexEnumValueManager` 与 `ParadoxLocalisationTextInlayRenderer` 空白 | `Issue385`、`418`、`451`、`458`、`464`；`ChronicleAnnotatedSnapshotTest` |
| `listeners/` | 18 | 0 | 0 | 9 个监听器接口与 9 个事件联动实现全部空白 | 仅在平台测试生命周期中被消息总线间接触发 |
| `roots/` | 6 | 0 | 0 | 外部库与库根刷新服务全部空白 | 无 |
| `vfs/` | 2 | 0 | 0 | `ParadoxFileEncodingService` 与 `ParadoxUtf8BomOptionProvider` 无直接测试 | `Issue456Test` 覆盖 Stellaris 名称列表版本与 BOM 逻辑 |
| `ui/` | 38 | 0 | 0 | 全部为 Swing 对话框、表格模型、浮动工具栏与弹出列表 UI，直接测试为空白 | 无 |
| 根级 `*.kt` | 16 | 0 | 0 | 全部无直接测试（含核心 `ParadoxFileChangeCollector`、`ParadoxFileTypeOverrider` 等） | `_extensions.kt`、`ParadoxFileTypeOverrider` 在所有平台测试中被隐式经过 |
| `codeInsight/`（不含 `completion/`） | 140 | 13 | 24 | 仅 `codeInsight/hints/` 有 13 个声明式内嵌提示测试；`hints/` 其余 14 个传统提供器、`color/`、`documentation/`、`generation/`、`highlighting/`、`markers/`、`navigation/`、`parameterInfo/`、`template/`、`type/` 与根级 9 个文件全部空白 | `Issue396Test` 覆盖 `ParadoxModifierIconHintsProvider` |
| **第 2 部分合计** | **656** | **90** | **692** | **8 个子包已有直接测试，16 个子包/根包直接测试为零** | `features/inspections/`（11）、`evaluators/`（19）、`inlayHints/`（18）、`renderers/`（16）等 |

#### 测试形态分布（90 个直接测试类）

| 测试形态 | 基类 / 运行器 | 测试类数 | `@Test` 数 | 占比（按 `@Test`） | 覆盖对象分布 |
|---|---|---:|---:|---:|---|
| 纯单元测试（无平台夹具） | JUnit4 默认 / `ParallelMethodRunner` | 4 | 58 | 8.4% | `ParadoxExpressionManagerTest`（34）、`ParadoxLocalisationManagerTest`（1）、`SpecialPathServiceTest`（9）、`SpecialUrlServiceTest`（14，其中 8 个受 `ChronicleAssume.includeRemote()` 门控） |
| 声明式内嵌提示集成测试 | `DeclarativeInlayHintsProviderTestCase` + `ChronicleTestScope` | 13 | 24 | 3.5% | `codeInsight/hints/{csv,localisation,script}` 下 13 个声明式提示提供器 |
| 平台集成测试 | `BasePlatformTestCase` + `ChronicleTestScope` | 73 | 610 | 88.1% | `intentions`（16 类 147）、`inspections`（29 类 256）、`presentation`（1 类 3）、`manipulation`（5 类 21）、`refactoring/rename`（7 类 16）、`util`（15 类 167） |
| **合计** | — | **90** | **692** | **100.0%** | **86 个平台/提示测试类均已规范混入 `ChronicleTestScope` 并配对 `clearIntegrationTest()`** |

---

## 2. 逐子包盘点与可测性分层

### 2.1 `actions/`、`intentions/`、`inspections/`、`fixes/`（216 生产 / 45 测试类 / 403 `@Test`）

| 子包 | 生产数 | 可测性分层与现状明细 | 现有直接测试与 `issues/` 覆盖 | v3.1.1 补测建议与暂缓边界 |
|---|---:|---|---|---|
| `actions/` | 39 | - **平台轻可测（13）**：`CopyPathFromEntryProvider`、`CopyPathFromRootProvider`、`CopySteamPageUrlProvider`、`ParadoxQualifiedNameProvider`、`CwtQualifiedNameProvider`、`ParadoxCreateDirectoryCompletionContributor`、`ParadoxEntryCreateDirectoryCompletionContributor`、`actions/csv/*`（4 个文件含 `Select`/`Insert`/`Move`/`Remove` 行列动作，部分依赖协程写命令）。<br>- **重 UI / OS / 弹出窗胶水（23）**：`actions/config/*`（5）、`actions/settings/*`（2）、`actions/tools/*`（6）、`actions/localisation/*`（5，含模态进度与确认弹窗）、`actions/script/EvaluateInlineMathAction`、`OpenInSteam*`（2）、`GoToPath*`（2）。<br>- **纯载体（3）**：`ChronicleActionPlaces`、`ChronicleActions`、`ChronicleDataKeys`。 | 直接测试 `0`；`issues/` 无专门覆盖。 | **高性价比补测**：优先补齐 `CopyPathFromEntryProvider`、`CopyPathFromRootProvider`、`CopySteamPageUrlProvider`、`ParadoxQualifiedNameProvider`、`CwtQualifiedNameProvider`、`ParadoxCreateDirectoryCompletionContributor`、`ParadoxEntryCreateDirectoryCompletionContributor` 与 CSV 行列操作核心分支。<br>**暂不投入**：`actions/config/`、`actions/settings/`、`actions/tools/`、`OpenInSteam*`、`GoToPath*` 与带确认/弹出框的本地化批量包装器。 |
| `intentions/` | 40 | - **平台轻可测（34）**：除 `ChronicleIntentionBundle` 外绝大多数为基于 `ModCommand` 或 PSI 的意图。<br>- **含弹窗/重异步（5）**：`EvaluateInlineMathIntention`（触发对话框，但其 `isElementApplicable`/`generatePreview` 轻可测）、`ReplaceLocalisation*`（3）与 `CopyLocalisationWithTranslation*`（2，重异步进度通知与弹窗）。<br>- **纯载体（1）**：`ChronicleIntentionBundle`。 | 直接测试 `16` 类（147 `@Test`），覆盖 `csv/QuoteOrUnquoteLiteral`、`cwt/{PutMembers,QuoteOrUnquoteLiteral}`、`localisation/{ChangeColor,ChangeLocale,CopyList}` 与 `script` 下 10 类意图。**空白项**：`ParadoxCopyIntentionService` 及三门语言 `CopyOnElementIntentions`（4 文件）、`localisation/ReplaceScriptedVariableReferenceWithResolvedValueIntention`（存在 P0 缺陷）、`CopyLocalisationIntention` / `CopyLocalisationFromLocaleIntention`。 | **高性价比补测**：补齐 `ParadoxCopyIntentionService` 与 `CopyOnElementIntentions` 全部复制到剪贴板分支、修复并补测 `localisation/ReplaceScriptedVariableReferenceWithResolvedValueIntention`，以及 `EvaluateInlineMathIntention` 可用性与预览测试。<br>**暂不投入**：`ReplaceLocalisationWithTranslation*`、`CopyLocalisationWithTranslation*` 等依赖异步进度条与弹窗胶水的外壳。 |
| `inspections/` | 114 | - **平台轻可测（99）**：具体 `LocalInspectionTool` 与核心检查服务（`ParadoxAccessInspectionService`、`ParadoxExpressionInspectionService`、`ParadoxFileInspectionService`、`ParadoxSyntaxInspectionService`、`ParadoxInspectionService`、`ParadoxSuppressionService`）、`suppress/`（4 文件）。<br>- **外部/重夹具或 UI（2）**：`ChronicleTigerLintAnnotator`（需搭配 mock `TigerLintToolService` 或外部进程）、`ChronicleTigerLintInspection`。<br>- **纯载体/抽象基类（13）**：`ChronicleInspectionBundle`、`ChronicleInspections`、`*InspectionContext`（4）、8 个 `*Base` 抽象基类（其中 `IncorrectComplexExpressionInspectionBase` 与 `ScopeInspectionBase` 在 `localisation` 与 `script` 各 1 个）与 `_extensions.kt`（1 个 OptPane 辅助）。 | 直接测试 `29` 类（256 `@Test`），集中于 `csv/expression`（4/4）、`overrides`（6/7）、`script/expression`（7/7）、`script/event`（3/5）、`script/common`（6/15）、`localisation/common`（3/14）。**完全空白分组**：`script/statement`（6）、`script/complexExpression`（10）、`script/definitionInjection`（2）、`script/inlineScript`（4）、`script/scope`（4）、`localisation/complexExpression`（2）、`localisation/scope`（3）、`csv/common`（2）、`suppress/`（4）及 `overrides/OverrideForFileInspection`。`issues/` 间接覆盖了部分参数、作用域、事件、`value_field`、文件编码与缺失本地化路径；`ChronicleInspectionBasedSnapshotTest` 仅做无报错全量烟雾。 | **高性价比补测**：<br>1. **优先止血**：`MissingLocalisationInspection`（验证 `checkForModifiers` 与 `checkPrimaryForDefinitions` 修复）与 `MissingImageInspection`。<br>2. **规则与语句检查**：`script/statement/*`（6 类，带 `ModCommand` 修复）、`script/definitionInjection/*`（2）、`script/inlineScript/*`（4）、`script/scope/*`（4）、`script/complexExpression/*`（10）。<br>3. **抑制与文件级检查**：`suppress/`（`ParadoxScriptInspectionSuppressor`、`ParadoxLocalisationInspectionSuppressor`、`ParadoxCsvInspectionSuppressor`）、`OverrideForFileInspection`、`IncorrectFileEncodingInspection`、`UnmatchedFileInspection` 与 `localisation/common/*` 未测项（`IncorrectFileName`、`MissingLocale`、`MultipleLocales`、`Unresolved*` 等）。 |
| `fixes/` | 23 | - **平台轻可测（20）**：`ParadoxExpressionFixService`（相似度修复、本地化引用修复、跳转目标/配置修复收集）、`EscapeCommandFix`、`QuoteLiteralFix`、`ReplaceWithExpressionFix`、`ReplaceWithSimilarExpressionFix`、`IntroduceLocalScriptedVariableFix`、`ChangeFileEncodingFix`、`fixes/error/`（2 个语法错误 `ErrorQuickFixProvider`）、`fixes/navigation/`（7 个跳转修复，可测 `isAvailable` 与目标解析）。<br>- **UI/弹窗/重交互（3）**：`ReplaceWithSimilarExpressionInListFix`（弹窗列表选择）、`IntroduceGlobalVariableFix`（复用弹窗）、`GenerateLocalisationsFix` / `GenerateLocalisationsInFileFix`（触发生成器弹窗，但可测 `isAvailable`）。 | 直接测试 `0`；既有 `inspections/` 测试均使用 `checkHighlighting` 验证诊断标记，未执行快速修复 `applyFix` 断言。 | **高性价比补测**：为 `ParadoxExpressionFixService`、`EscapeCommandFix`、`QuoteLiteralFix`、`ReplaceWithExpressionFix`、`ReplaceWithSimilarExpressionFix`、`ChangeFileEncodingFix` 与 2 个 `ErrorQuickFixProvider` 补充快速修复测试，验证高亮注册与文本修复结果。 |

### 2.2 `editor/`、`highlighting/`、`folding/`、`diff/`（29 生产 / 0 测试类）

| 子包 | 生产数 | 可测性分层与现状明细 | 现有覆盖 | v3.1.1 补测建议与暂缓边界 |
|---|---:|---|---|---|
| `editor/` | 12 | - **平台轻可测（3）**：`ParadoxScriptSemanticWordSelectionHandler`、`ParadoxLocalisationSemanticWordSelectionHandler`、`ParadoxSemanticTypedHandler`（#351 成对标记补全与复杂表达式选词）。<br>- **UI 通知 / 浮动工具栏胶水（9）**：`CwtConfigGroupEditorNotificationProvider`、`CwtConfigGroupRefreshFloatingProvider` 及 7 个 `Paradox*EditorNotificationProvider`（`collectNotificationData` 内含条件判断但返回 `EditorNotificationPanel` Swing 组件）。 | 直接测试 `0`；`issues/` 无覆盖。 | **高性价比补测**：补齐 `ParadoxScriptSemanticWordSelectionHandler`、`ParadoxLocalisationSemanticWordSelectionHandler` 与 `ParadoxSemanticTypedHandler`（`myFixture.type` 与选词动作测试）。<br>**暂不投入**：`EditorNotificationPanel` 与浮动工具栏 UI 胶水（至多按需对 `ParadoxGameTypeMismatchedEditorNotificationProvider` 等核心触发条件做轻量条件返回验证）。 |
| `highlighting/` | 4 | - **平台轻可测（3）**：`ParadoxScriptSemanticHighlightingAnnotator`、`ParadoxLocalisationSemanticHighlightingAnnotator`、`ParadoxCsvSemanticHighlightingAnnotator`。<br>- **纯载体（1）**：`ParadoxSemanticHighlighterColors`。 | 直接测试 `0`；`Issue390Test`（`event_target:` 偏移）与 `Issue412Test`（内联脚本参数高亮）间接覆盖部分脚本语义高亮。 | **高性价比补测**：补齐 3 个语义高亮注释器的直接集成测试，覆盖定义/定义名/定值/内联脚本/定义注入/复杂枚举/Tag（脚本）、命令/概念/图标/参数/彩色块（本地化）以及表头与列类型高亮（CSV）。 |
| `folding/` | 3 | - **平台轻可测（3）**：`ParadoxExpressionFoldingBuilder`、`ParadoxScriptedVariableReferenceFoldingBuilder`（跨脚本与本地化双语言折叠）、`ParadoxVariableOperationExpressionFoldingBuilder`（受 `builtin/folding_settings.cwt` 与 `ChronicleSettings` 开关控制）。 | 直接测试 `0`；无 `issues/` 覆盖。 | **高性价比补测**：使用 `myFixture.testFolding` 或自定义折叠断言，覆盖变量引用折叠（含内联数学与本地化引用）及 `variable_operation_expressions` 表达式折叠规则。 |
| `diff/` | 10 | - **重 UI / Diff 编辑器胶水（10）**：`CompareDefinitionsAction`、`CompareDefinitionsOrInjectionsAction`、`CompareFilesAction`、`CompareLocalisationsAction`、`ParadoxShowDiffAction`、`ParadoxDiffRequestChain`、`ParadoxDiffRequestProducer`、`DocumentsSynchronizer`、`FileDocumentFragmentContent`、`FileDocumentReadonlyContent`。 | 直接测试 `0`；无 `issues/` 覆盖。 | **暂不投入**：强依赖 `DiffContentFactory`、`JBPopupFactory` 与交互式模态进度条；后续如重构出纯请求构建层再补测 `update()` 与目标收集逻辑。 |

### 2.3 `findUsages/`、`hierarchy/`、`navigation/`、`presentation/`、`projectView/`、`usages/`（72 生产 / 1 测试类 / 3 `@Test`）

| 子包 | 生产数 | 可测性分层与现状明细 | 现有覆盖 | v3.1.1 补测建议与暂缓边界 |
|---|---:|---|---|---|
| `findUsages/` | 18 | - **平台轻可测（12）**：4 个 `*FindUsagesProvider`、4 个 `*WordScanner`、`ParadoxFindUsagesHandlerFactory`、`ParadoxFindUsagesHandler`、`ParadoxDefinitionFindUsagesHandler`、`ParadoxLocalisationFindUsagesHandler`。<br>- **纯载体（3）**：3 个 `*FindUsagesOptions`。<br>- **重 UI 弹窗（3）**：`ParadoxFindUsagesDialog`、`ParadoxFindDefinitionUsagesDialog`、`ParadoxFindLocalisationUsagesDialog`。 | 直接测试 `0`；部分用法搜索在 `refactoring/rename/` 中被间接触发。 | **高性价比补测**：补齐 4 个 `FindUsagesProvider`（`canFindUsagesFor`/`getType`/`getDescriptiveName`/`getNodeText`）与 `ParadoxFindUsagesHandlerFactory` / `*FindUsagesHandler` 的 `myFixture.findUsages(...)` 集成测试。<br>**暂不投入**：3 个 Swing 查找选项弹窗与纯选项载体。 |
| `hierarchy/` | 18 | - **平台轻可测（6）**：`ParadoxHierarchyManager`、`ParadoxDefinitionHierarchyTreeStructure`（`Type`/`TypeAndSubtypes`/事件树/科技树分组）、`ParadoxDefinitionHierarchyNodeDescriptor`、`ParadoxCalleeHierarchyTreeStructure`、`ParadoxCallerHierarchyTreeStructure`、`ParadoxCallHierarchyNodeDescriptor`。<br>- **纯载体（5）**：2 个 `*BrowserSettings`、`ParadoxHierarchyBrowserSettings`、`ParadoxDefinitionHierarchyNodeType`、`ParadoxDefinitionHierarchyType`。<br>- **重 UI / 浏览器动作胶水（7）**：2 个 `*HierarchyBrowser`、2 个 `*HierarchyProvider`、3 个 `*HierarchyActions`。 | 直接测试 `0`；无 `issues/` 覆盖。 | **中高性价比可测项**：可绕开 Swing 浏览器，直接测试 `ParadoxDefinitionHierarchyTreeStructure`（子类型/事件树/科技树子节点构建）与 `ParadoxCallerHierarchyTreeStructure` / `ParadoxCalleeHierarchyTreeStructure`。<br>**暂不投入**：Swing 浏览器面板与工具栏动作。 |
| `navigation/` | 9 | - **纯逻辑（1）**：`ChronicleChooseByNameUtil.getNameToSearch`（纯字符串与 `FindSymbolParameters` 模式前缀提取）。<br>- **平台轻可测（8）**：6 个 `*ChooseByNameContributor`（CWT 符号、定义、本地化、同步本地化、封装变量、按文本目标搜索）及 2 个 `NavigationElement`。 | 直接测试 `0`；无 `issues/` 覆盖。 | **高性价比补测**：补齐 `ChronicleChooseByNameUtil` 纯单元测试，以及 6 个 `*ChooseByNameContributor` 的 `processNames`/`processElementsWithName` 集成测试。 |
| `presentation/` | 4 | - **平台轻可测（2）**：`ParadoxDefinitionPresentationService`、`ParadoxDefinitionPresentationUtil`（提取本地化名、属性筛选、富文本与图标描述符解析）。<br>- **UI 组件组装与已测（1）**：`StellarisTechnologyCardBuilder`（已由 `StellarisTechnologyCardBuilderTest` 覆盖三段隔离）。<br>- **纯载体（1）**：`StellarisTechnologyCardModels`。 | 直接测试 `1` 类（3 `@Test`）；`features/diagram/` 6 个夹具支撑科技树卡片测试。 | **可选补充**：为 `ParadoxDefinitionPresentationService` 与 `ParadoxDefinitionPresentationUtil` 的纯数据/HTML 提取方法补充轻量平台测试（跳过 Swing `JLabel` 包装方法）。 |
| `projectView/` | 16 | - **重 UI / 项目树节点胶水（14）**：`*FilesViewPane`、`*ViewProjectNode`、`*ElementNode`、`*PaneSelectInTarget`、`*ProjectViewDecorator`（14）。<br>- **轻逻辑模型（2）**：`ParadoxGameElement`、`CwtConfigGameElement` / `DirectoryElement` 的 `getRoots()` 与相等性。 | 直接测试 `0`；无 `issues/` 覆盖。 | **暂不投入**：`AbstractProjectViewPane`、`SelectInTarget` 与 `ProjectViewNode` 树节点强依赖 IntelliJ 项目视图 UI 刷新机制，ROI 偏低（仅可在需要时验证 `ParadoxGameElement.getRoots`）。 |
| `usages/` | 7 | - **平台轻可测（5）**：`ParadoxUsageTypeProvider`（区分脚本/本地化/CSV/复杂枚举/事件命名空间/定义注入/参数等用法类型）、`CwtConfigUsageTypeProvider` 与 3 个 `*FileStructureGroupRuleProvider`。<br>- **纯载体（2）**：`CwtConfigUsageTypes`、`ParadoxUsageTypes`。 | 直接测试 `0`；无 `issues/` 覆盖。 | **高性价比补测**：补齐 `ParadoxUsageTypeProvider`、`CwtConfigUsageTypeProvider` 与 3 个 `FileStructureGroupRuleProvider` 的轻量化集成测试（直接传参目标元素验证返回的 `UsageType` 与分组规则）。 |

### 2.4 `manipulation/`、`refactoring/`、`tools/`、`util/`（119 生产 / 31 测试类 / 242 `@Test`）

| 子包 | 生产数 | 可测性分层与现状明细 | 现有覆盖 | v3.1.1 补测建议与暂缓边界 |
|---|---:|---|---|---|
| `manipulation/` | 11 | - **平台轻可测（10）**：10 个 `*ManipulationService` 覆盖配置展开、条件语句转换、作用域调用形式转换、事件/命名空间绑定、作用域子句判定、分隔符语法改写、脚本/本地化/CSV 文件元素遍历与本地化读写操纵。<br>- **纯载体（1）**：`ParadoxLocalisationManipulationContext`。 | 直接测试 `5` 类（21 `@Test`），覆盖 `ConfigExpansion`、`CsvFile`、`LocalisationFile`、`Localisation`、`ScriptFile`。`ConditionalStatement`、`ScopeCallStatement` 仅由 `intentions/` 间接走查；`Event`、`ScopeAware`、`Syntax` 无直接测试。 | **高性价比补测**：补齐 `ParadoxEventManipulationService`（Jomini 混排 vs 顺序形式事件命名空间绑定）、`ParadoxSyntaxManipulationService`、`ParadoxScopeAwareManipulationService` 及边界转换 API；同时拆分既有 3 个含 `run { ... }` 的文件遍历测试。 |
| `refactoring/` | 50 | - **平台轻可测（33）**：<br>  - `refactoring/rename/`（26）：1 个 `ParadoxNameSuggestionProvider`、19 个 `*AutomaticRenamer` 与 6 个 `*RenameInputValidator`。<br>  - `refactoring/inline/`（5 个 `*InlineProcessor`）：`BaseRefactoringProcessor` 子类，可脱离对话框直接测试 `findUsages` 与 `performRefactoring`。<br>  - `refactoring/actions/`（2）：`IntroduceLocalScriptedVariableHandler`、`IntroduceGlobalScriptedVariableHandler`（含模板内联编辑逻辑）。<br>- **重 UI / 弹窗 / 薄动作（14）**：5 个 `*InlineDialog`、5 个 `*InlineActionHandler`、1 个 `IntroduceGlobalScriptedVariableDialog`、2 个 `*Action`、1 个 `ParadoxRefactoringSupportProvider`。<br>- **纯载体（3）**：`ContextAwareRefactoringActionHandler`、`ParadoxRefactoringSettings`、`ParadoxInlineViewDescriptor`。 | 直接测试 `7` 类（16 `@Test`），集中于 `refactoring/rename/`（`ComplexEnumValue`、`Definition`、`DefinitionSnippet`、`DynamicValue`、`Localisation`、`LocalisationSnippet`、`ScriptedVariable` 重命名，搭配 `features/refactoring/` 69 个夹具）。`refactoring/inline/`、`refactoring/actions/`、`ParadoxNameSuggestionProvider` 及参数校验器为 `0` 覆盖。 | **高性价比补测**：<br>1. **内联重构处理器（5 个）**：直接针对 5 个 `*InlineProcessor` 补齐单次内联/全局内联/保留声明与删除声明分支测试。<br>2. **重命名建议与参数校验**：补齐 `ParadoxNameSuggestionProvider`（含定义注入与事件过滤）、`ParadoxParameterRenameInputValidator` 与 `ParadoxLocalisationParameterRenameInputValidator`。<br>3. **引入变量处理器**：补测 `IntroduceLocalScriptedVariableHandler` 与 `IntroduceGlobalScriptedVariableHandler` 的 `isAvailable` 与插入位置逻辑。<br>**暂不投入**：6 个 `DialogWrapper` UI 类与薄 `Action` 入口。 |
| `tools/` | 4 | - **纯逻辑 / 系统集成（2 个实现）**：`SpecialUrlServiceImpl`（URL 拼接、`isSteamUrl`、`isCustomUrl`、`createSystemCommandLine` 为纯离线逻辑；`openUrl` 为外部浏览）、`SpecialPathServiceImpl`（VDF `libraryfolders.vdf` 解析与 `getGameDataPath` 离线可测；注册表与真实 Steam 目录依赖宿主机环境）。<br>- **纯接口（2）**：`SpecialPathService`、`SpecialUrlService`。 | 直接测试 `2` 类（23 `@Test`），均使用 `@RunWith(ParallelMethodRunner::class)`。`SpecialUrlServiceTest` 中 8 个 `@Test` 受 `ChronicleAssume.includeRemote()` 门控。 | **高性价比改造与补测**：<br>1. 消除 `SpecialPathServiceTest` 全部 9 个“无断言”用例并加注 `ChronicleAssume.includeLocalEnv()`；补充临时目录模拟 `libraryfolders.vdf` 与游戏目录解析的纯离线单测（同时修复 `key32` 重复 bug）。<br>2. 为 `SpecialUrlServiceTest` 的 `steam://` 与 HTTP URL 拼接补齐确定性离线断言，剥离对网络的依赖，仅保留远端可达性拨测受 `includeRemote()` 门控。 |
| `util/` | 54 | - **纯逻辑与可测管理器（39）**：根包 37 个 `*Manager`/`*Validators` 中，`ParadoxExpressionManager`、`ParadoxLocalisationManager.isRichLocalisationText`、`ParadoxMarkerManager`、`ParadoxNameValidators`、`ParadoxLocalisationArgumentManager.getFormattingTagInfos`、`ParadoxEvaluationService` 可纯单测或极轻夹具测试；其余如 `ParadoxConfigManager`、`ParadoxDefinitionManager`、`ParadoxModifierManager`、`ParadoxScopeManager`、`ParadoxTechnologyManager`、`ParadoxTextColorManager`、`ParadoxRecursionManager`、`ParadoxFileManager`、`ParadoxLocaleManager`、`ParadoxComplexEnumValueManager`、`ParadoxDynamicValueManager`、`ParadoxScriptedVariableManager` 等依赖 PSI/索引/配置分组。<br>- **求值器（5）**：4 个具体求值器 + `ParadoxComplexExpressionEvaluator`。<br>- **渲染器（12）**：4 个基类/接口 + 8 个具体渲染器。 | 直接测试 `17` 类（202 `@Test`）：<br>- `ParadoxExpressionManagerTest`（34，纯单测）<br>- `ParadoxLocalisationManagerTest`（1，纯单测）<br>- `ParadoxDefinitionManagerTest`（24）、`ParadoxDefinitionCacheTest`（16）、`ParadoxDefinitionInjectionManagerTest`（11）、`ParadoxParameterContextManagerTest`（1）<br>- `util/evaluators/` 4 类（19）<br>- `util/renderers/` 7 类（96）<br>`issues/` 另有 `Issue385`、`418`、`451`、`458`、`464` 及 `ChronicleAnnotatedSnapshotTest` 间接覆盖。 | **高性价比补测**：<br>1. **纯单元测试（零成本）**：新增 `ParadoxMarkerManagerTest`、`ParadoxNameValidatorsTest`、补全 `ParadoxLocalisationArgumentManagerTest`（含 `%%` 转义边界修复验证）与 `ParadoxEvaluationServiceTest`。<br>2. **平台轻测试**：补齐 `ParadoxLocalisationTextInlayRendererTest`（`util/renderers/` 唯一空白具体渲染器）、`ParadoxComplexExpressionEvaluatorTest`、`ParadoxRecursionManagerTest`（三类防无限递归检测）、`ParadoxTextColorManagerTest`、`ParadoxFileManagerTest`（`canReference`、`isEquivalentFile`、`isTestDataFile`）与 `ParadoxLocaleManagerTest`。 |

### 2.5 `listeners/`、`roots/`、`vfs/`、`ui/` 与根级 `*.kt`（80 生产 / 0 测试类）

| 子包 | 生产数 | 可测性分层与现状明细 | 现有覆盖 | v3.1.1 补测建议与暂缓边界 |
|---|---:|---|---|---|
| `listeners/` | 18 | - **纯接口（9）**：9 个 `*Listener` 主题接口。<br>- **轻联动监听器（9）**：同步更新设置状态、触发 `LibraryService` 刷库、更新 `EditorNotifications` 或清理配置组。 | 直接测试 `0`；部分在 `ParadoxLibrary` / 设置变更链路中隐式运行。 | **按需低优补测**：核心逻辑在各自 Service；仅 `ParadoxUpdateSettingsOnRootInfoChangedListener` 等涉及 `ChronicleProfilesSettings` 状态同步的监听器可按需补轻量测试。 |
| `roots/` | 6 | - **平台轻可测（6）**：`ParadoxLibrary`、`ParadoxLibraryProvider`、`ParadoxLibraryService`、`CwtConfigGroupLibrary`、`CwtConfigGroupLibraryProvider`、`CwtConfigGroupLibraryService`。 | 直接测试 `0`；无 `issues/` 覆盖。 | **中低优先级**：`ParadoxLibrary.equals`/`hashCode`/`sourceRoots` 与 `LibraryProvider` 过滤逻辑可轻量覆盖，异步刷库受项目目录配置约束较多。 |
| `vfs/` | 2 | - **平台轻可测（2）**：`ParadoxFileEncodingService`、`ParadoxUtf8BomOptionProvider`。 | 直接测试 `0`；`Issue456Test` 覆盖 Stellaris `common/name_lists` 4.6 版本 BOM 分支。 | **高性价比补测**：在 `vfs/` 补齐独立矩阵测试，全面覆盖 `Script`（Stellaris vs Jomini vs 其他）、`Localisation`（恒定 BOM）、`Csv`（恒定无 BOM）与 `Other` 的返回决策及 `useCharset()`。 |
| `ui/` | 38 | - **重 UI 胶水（35）**：`ParadoxGameTypeListPopup`、`ParadoxLocale*Dialog/Popup`、`ui/actions/styling/*`（7）、`ui/clause/*Table/Dialog`（4）、`ui/floating/*`（2）、`ui/script/ParadoxInlineMathEvaluatorDialog`、`ui/settings/*`（9）、`ui/tools/*`（6）。<br>- **纯载体（3）**：`ui/clause/ElementDescriptors`、`ElementsContext`、`ElementsInfo`。 | 直接测试 `0`。 | **暂不投入**：全为 Swing `DialogWrapper`、`JBPopup`、`TableView` 与 `ActionToolbar` 交互组件，自动化维护成本极高，跳过单测。 |
| 根级 `*.kt` | 16 | - **平台轻可测（9）**：`ParadoxFileChangeCollector`（VFS 增删改移动与缓存清理状态机）、`ParadoxFileTypeOverrider`、`ParadoxFileListener`、`ParadoxIconProvider`、`ParadoxFileIconProvider`、`ParadoxFilePathIconProvider`、`CwtConfigIconProvider`、`CwtConfigFileIconProvider`、`ParadoxThreadContext`。<br>- **纯载体/委托（7）**：`ParadoxLanguage`、`ParadoxBaseLanguage`、`ParadoxFileType`、`ParadoxModuleRenderFactory`、`CwtConfigModuleRenderFactory`、`_extensions.kt`、`_reflectionAccessors.kt`。 | 直接测试 `0`；`_extensions.kt` 与 `ParadoxFileTypeOverrider` 在几乎所有集成测试中被隐式执行。 | **高性价比补测**：<br>1. `ParadoxFileChangeCollectorTest`：构造虚拟 `VFileCreateEvent`/`VFileDeleteEvent`/`VFileMoveEvent`/`VFilePropertyChangeEvent`/`VFileContentChangeEvent`，验证元数据与内联脚本变更检测标志。<br>2. `ParadoxFileTypeOverriderTest` & `ParadoxThreadContextTest`：验证不同扩展名、无内容虚拟文件、注入窗口文件的文件类型重载边界及线程上下文栈清理。 |

### 2.6 `codeInsight/`（除 `completion/` 外，140 生产 / 13 测试类 / 24 `@Test`）

| 子包 | 生产数 | 可测性分层与现状明细 | 现有覆盖 | v3.1.1 补测建议与暂缓边界 |
|---|---:|---|---|---|
| `codeInsight/` 根级 | 9 | - **平台轻可测（5）**：`ParadoxLocalisationCodeInsightContextFactory`、`ParadoxImageCodeInsightContextFactory`、`ParadoxDefinitionDeclarationRangeHandler`、`ParadoxTargetElementEvaluator`、`ParadoxContainerProvider`。<br>- **纯载体（4）**：`ParadoxImageCodeInsightContext/Info`、`ParadoxLocalisationCodeInsightContext/Info`。 | 直接测试 `0`；`MissingLocalisationInspection`、`MissingImageInspection` 未直接覆盖这些工厂的独立路径。 | **高性价比补测（优先止血）**：为 `ParadoxLocalisationCodeInsightContextFactory`（重点验证修复后的 `fromModifier` 与 `checkPrimaryForDefinitions`）、`ParadoxImageCodeInsightContextFactory`、`ParadoxDefinitionDeclarationRangeHandler` 与 `ParadoxTargetElementEvaluator` 补齐直接测试。 |
| `codeInsight/color/` | 3 | - **平台轻可测（3）**：`ParadoxColorFactory`、`ParadoxColorService`、`ParadoxElementColorProvider`。 | 直接测试 `0`。 | **高性价比补测**：验证 `ParadoxElementColorProvider` 对 `rgb`/`hsv`/`hsv360` 及 CWT 颜色字面量的 `getColorFrom` 与 `setColorTo` 写回。 |
| `codeInsight/documentation/` | 15 | - **平台轻可测（13）**：`ParadoxDocumentationManager`、`CwtDocumentationManager`、`ParadoxDocumentationService`、`ParadoxDocumentationTarget`、`CwtDocumentationTarget`、`ParadoxDocumentationLinkHandler`、`CwtDocumentationLinkHandler`、`CwtInlineDocumentation`、`CwtInlineDocumentationProvider`、`ParadoxPsiDocumentationTargetProvider`、`CwtPsiDocumentationTargetProvider`、`_buildExtensions.kt`、`_extensions.kt`。<br>- **UI/工具栏动作（2）**：`ChangeQuickDocLocalisationLocaleAction`、`ResetQuickDocLocalisationLocaleAction`。 | 直接测试 `0`；`Issue464Test` 与 `Issue451Test` 仅间接测过局部图标缩放或参数描述。 | **高性价比补测**：使用平台 `DocumentationTarget` / `Manager` 测试，重点覆盖定义/本地化/变量/修正/复杂枚举/CWT 规则的快速文档 HTML 生成、`#` 锚点链接解析与内联文档提示。 |
| `codeInsight/generation/` | 10 | - **平台轻可测（2）**：`ParadoxLocalisationGenerationService`（上下文分组、`#296` 移动至定义分组、`getFileName`/`getFileText`/文本策略渲染）。<br>- **纯载体（3）**：`ParadoxLocalisationGenerationContext`、`Element`、`Info`。<br>- **重 UI 弹窗/向导（5）**：`ParadoxLocalisationGenerationChooser`、`ParadoxLocalisationGenerationManager`（主要驱动 Chooser 弹窗）、2 个 `*Action`、2 个 `*Handler`。 | 直接测试 `0`。 | **高性价比补测**：针对 `ParadoxLocalisationGenerationService` 的上下文聚合、分组排序、`moveIntoLocalisationGroups`、空文本/指定文本/参考语言策略生成文本编写专项测试。<br>**暂不投入**：`ParadoxLocalisationGenerationChooser` 与弹窗向导外壳。 |
| `codeInsight/highlighting/` | 3 | - **平台轻可测（3）**：`ParadoxHeavyBraceHighlighter`、`ParadoxReadWriteAccessDetector`、`CwtConfigReadWriteAccessDetector`。 | 直接测试 `0`。 | **高性价比补测**：补齐 `ParadoxHeavyBraceHighlighter`（复杂表达式括号/标记配对与引号字符串内部配对）及两个 `ReadWriteAccessDetector` 测试。 |
| `codeInsight/hints/` | 44 | - **声明式与传统内嵌提示提供器（27）**：`csv/` 6 个、`localisation/` 3 个、`script/` 18 个（其中声明式 13 个、传统 `ParadoxHintsProvider` 14 个）。<br>- **基础设施（9）**：`ParadoxDeclarativeHintsProvider`、`ParadoxHintsProvider`、`ParadoxHintsService`、`ParadoxHintsBuilder`、`_buildExtensions.kt` 等。<br>- **UI/配置/载体（8）**：6 个 `*SettingsProvider`、`ParadoxHintsSettingsConfigurable`、`AsyncIconPresentation`、`*Settings`、`ParadoxHintsPreviewBundle`、`_types.kt`。 | 直接测试 `13` 类（24 `@Test`），**仅覆盖 13 个声明式提供器**（且其中 10 个仅 1 条 `preview()` 测试）；14 个传统提供器（如 `ParadoxModifierIconHintsProvider`、`ParadoxModifierPresentableNameHintsProvider`、`ParadoxScopeContextInfoHintsProvider`、`ParadoxLocalisationReferenceHintsProvider`、`*HintTextHintsProvider`）直接测试为 `0`（仅 `Issue396Test` 测过 `ParadoxModifierIconHintsProvider` 并发死锁保护）。 | **高性价比补测**：<br>1. 修正 `csv/ParadoxDefinitionInfoHintsProviderTest` 文件名与类名错位（改为 `ParadoxDefinitionReferenceInfoHintsProviderTest`）。<br>2. 为既有 13 个声明式测试补充真实语义与截断选项边界（如 `truncateDefinitionSubtypesForReferences`、不同游戏类型），不再仅停留于 `preview()`。<br>3. 为 14 个传统 `ParadoxHintsProvider` 补齐离线提示收集测试。 |
| `codeInsight/markers/` | 17 | - **平台轻可测（16）**：13 个 `*LineMarkerProvider`（定义、定义注入、目标、相关图片/本地化/注入、内联脚本、封装变量、定值变量、本地化及反向定义/变量）、`ParadoxGotoRelatedItem`、`ParadoxLineMarkerProvider`、`ParadoxLineMarkerNavigationHandler`。<br>- **纯载体（1）**：`ParadoxLineMarkerInfo`。 | 直接测试 `0`。 | **高性价比补测**：使用 `myFixture.findGuttersAtCaret()` / `findAllGutters()` 验证 13 个装订线图标提供器与 `ParadoxGotoRelatedItem` 文本及图标。 |
| `codeInsight/navigation/` | 31 | - **平台轻可测（15）**：14 个 `Goto*Handler`（定义、本地化、封装变量、定值变量、内联脚本、文件、定义注入及各类 `Related*`、相关配置）+ `GotoSuperDefinitionActionHandler`。<br>- **薄动作包装（16）**：14 个 `Goto*Action`、`GotoActionBase`、`GotoHandlerBase`。 | 直接测试 `0`。 | **高性价比补测**：重点覆盖 `GotoHandlerBase` 继承体系中的核心 `GotoDefinitionsHandler`、`GotoRelatedConfigsHandler`、`GotoRelatedLocalisationsHandler`、`GotoRelatedImagesHandler` 与 `GotoSuperDefinitionActionHandler`（直接测 `getSourceAndTargetElements` 与 `findSuperDefinition`）。<br>**暂不投入**：14 个薄 `Goto*Action` 注册壳。 |
| `codeInsight/parameterInfo/` | 1 | - **平台轻可测（1）**：`ParadoxParameterInfoHandler`。 | 直接测试 `0`。 | **高性价比补测**：使用参数上下文调用文件验证 `findElementForParameterInfo` 与 `updateUI` 格式化输出（必选/可选 `?` 与推断类型）。 |
| `codeInsight/template/` | 3 | - **平台轻可测（3）**：`ParadoxPostfixTemplateProvider`、`ParadoxExpressionEditablePostfixTemplate`、`ParadoxVariableOperationExpressionPostfixTemplate`。 | 直接测试 `0`。 | **中优先级可测项**：补齐后缀模板 `isApplicable` 与模板展开测试。 |
| `codeInsight/type/` | 4 | - **平台轻可测（4）**：`ParadoxTypeProvider`、`CwtTypeProvider`、`ParadoxTypeDeclarationProvider`、`CwtTypeDeclarationProvider`。 | 直接测试 `0`。 | **高性价比补测**：调用 `getExpressionsAt`、`getInformationHint`、`getAdvancedInformationHint` 与 `getSymbolTypeDeclarations` 验证类型信息提取与 HTML 输出。 |

---

## 3. 静态审计发现的生产缺陷、错位与测试隐患

### 3.1 静态审计发现的生产代码缺陷（P0 / P1）

1. **P0：`ParadoxLocalisationCodeInsightContextFactory.kt` 条件取反与选项误读（第 251、343–345 行）**
   - 位置：`src/main/kotlin/icu/windea/pls/lang/codeInsight/ParadoxLocalisationCodeInsightContextFactory.kt` 第 251 行与第 343–345 行。
   - 证据与影响：第 251 行在 `fromModifier` 中写为 `if (config.expandConfigExpression().any { it.type == CwtDataTypes.Modifier }) return null`，与同包兄弟类 `ParadoxImageCodeInsightContextFactory.kt` 第 127 行的 `.none { ... }` 恰好相反；这导致当表达式配置确实为 `Modifier` 时直接返回 `null`（修正本地化检查与生成完全失效），而当配置为非 `Modifier`（如普通 `Localisation` 引用）时却误将其当作修正名构建 `Type.Modifier` 上下文，并在 `fromExpression`（第 234–237 行）中短路后续 `fromReference` 分支。此外第 343–345 行 `checkPrimaryForDefinitions` 读取 `inspection.checkForDefinitions` 而非 `inspection.checkPrimaryForDefinitions`，使 `MissingLocalisationInspection` 的主键检查开关失效。

2. **P0：本地化包下 `ReplaceScriptedVariableReferenceWithResolvedValueIntention` 跨语言 PSI 替换缺陷（第 19–23 行）**
   - 位置：`src/main/kotlin/icu/windea/pls/lang/intentions/localisation/ReplaceScriptedVariableReferenceWithResolvedValueIntention.kt` 第 10、19–23 行。
   - 证据与影响：该意图声明于 `localisation` 包并在 `chronicle-intentions.xml` 注册用于本地化文件，但 `invoke` 中直接复用 `ParadoxScriptElementFactory.createValueFromText(context.project, result)` 生成 `ParadoxScriptValue` 并调用 `element.replace(newElement)` 替换 `ParadoxLocalisationScriptedVariableReference`（其父节点为 `ParadoxLocalisationParameter`，文本形如 `$@var$`），未定位外层参数节点也未使用 `ParadoxLocalisationElementFactory.createText(...)`，导致将 `ParadoxScript` PSI 节点插入 `ParadoxLocalisation` PSI 树并残留外层 `$...$` 定界符。

3. **P1：`SpecialPathServiceImpl.resolveSteamPathFromRegistry()` 32 位注册表键名重复（第 49–61 行）**
   - 位置：`src/main/kotlin/icu/windea/pls/lang/tools/SpecialPathServiceImpl.kt` 第 50–58 行。
   - 证据与影响：第 51 行 `key64 = "SOFTWARE\\WOW6432Node\\Valve\\Steam"`，第 56 行注释标明 `// 32位系统：查找非重定向键`，但 `key32` 仍误写为 `"SOFTWARE\\WOW6432Node\\Valve\\Steam"`（而非 `"SOFTWARE\\Valve\\Steam"`），重复查询同一键两次；作为对照，下方第 100 与 105 行 `resolveSteamGamePathFromRegistry` 正确区分了 `WOW6432Node` 与非重定向路径。

4. **P1：`ParadoxLocalisationArgumentManager.getFormattingTagInfos()` 对 `%%` 双重计数（第 66–72 行）**
   - 位置：`src/main/kotlin/icu/windea/pls/lang/util/ParadoxLocalisationArgumentManager.kt` 第 54–86 行。
   - 证据与影响：在解析 `%%`（仅追加 `%` 而不乘以 100，对应 `formattingTag.5`）时，第 69–71 行的 `else` 分支记录 `formattingTag.5` 后未额外执行 `i++` 跳过第二个 `%` 字符，导致下一个循环迭代把第二个 `%` 再次误判为单 `%`（`formattingTag.4`）。

### 3.2 拼写错误、包/类命名错位与注释瑕疵

1. **测试文件与类名错位**：`src/test/kotlin/icu/windea/pls/lang/codeInsight/hints/csv/ParadoxDefinitionInfoHintsProviderTest.kt`（第 16、20、48 行）测试目标与 `@see` 均指向 `ParadoxDefinitionReferenceInfoHintsProvider`（CSV 侧并无 `ParadoxDefinitionInfoHintsProvider`），建议重命名为 `ParadoxDefinitionReferenceInfoHintsProviderTest`。
2. **生产符号与 Key 常量拼写笔误**：
   - `src/main/kotlin/icu/windea/pls/lang/util/ParadoxMarkerManager.kt` 第 17、27 行方法名拼写为 `isLeftMaker` 与 `isLeftOrRightMaker`（少 `r`，而同文件其余方法均为 `Marker`），连带影响 `ParadoxSemanticTypedHandler.kt` 第 55 行与 `ParadoxHeavyBraceHighlighter.kt` 第 56、57、99、100、107 行。
   - `src/main/kotlin/icu/windea/pls/lang/codeInsight/generation/ParadoxLocalisationGenerationService.kt` 第 23–24 行键名常量拼写为 `"chronicle.localiation.generation.file.locale"` 与 `"chronicle.localiation.generation.file.tooltip"`（`localiation` 漏字母 `s`）。
3. **注释与 KDoc 笔误**：
   - `src/main/kotlin/icu/windea/pls/lang/inspections/ParadoxAccessInspectionService.kt` 第 69 行 `// endregion UnusedDynamicValueInspection` 误将起始标记 `// region` 写为 `// endregion`。
   - `src/main/kotlin/icu/windea/pls/lang/manipulation/ParadoxConditionalStatementManipulationService.kt` 第 78、103 行示例注释将 `# after` 误标为 `# before`；`ParadoxScopeCallStatementManipulationService.kt` 第 219 行 KDoc 将 `[isNestedForm]` 误写为 `[isSafeForm]`。

### 3.3 既有 90 个测试类的结构规范与稳定性隐患审计

经逐文件静态检索，第 2 部分既有 90 个直接测试类整体规范度明显高于第 1 部分早期套件（86 个平台/提示类全部混入 `ChronicleTestScope` 并配对 `clearIntegrationTest()`；90 个类全部具备 `@see` 标注，且无 `.kt` 未解析引用、`@TestDataPath` 均已对齐 `\$CONTENT_ROOT/testData`，无 `@Ignore` 或注释死测试），但仍存在以下四类待治理问题：

1. **`tools/` 测试类存在无断言假绿与隐式宿主机环境依赖**：
   - `src/test/kotlin/icu/windea/pls/lang/tools/SpecialPathServiceTest.kt`：全部 9 个 `@Test` 方法没有任何 `Assert.*` 断言，仅做控制台 `println`，且直接访问宿主机 Windows 注册表与 `user.home` 目录而未加 `ChronicleAssume.includeLocalEnv()`；同时第 24 行注释残留本地磁盘路径字面量。
   - `src/test/kotlin/icu/windea/pls/lang/tools/SpecialUrlServiceTest.kt`：4 个 `steam://` 协议测试与 `getSteamDbAppUrl`（共 5 个 `@Test`）没有任何断言；全部 8 个网页 URL 拼接方法被直接绑入 `ChronicleAssume.includeRemote()`，导致离线状态下连 URL 字符串生成格式也未获验证。
2. **显式“一对多”待拆分测试（6 个类）**：
   - `manipulation/ParadoxCsvFileManipulationServiceTest.kt`：3 个 `@Test` 方法内包含 11 个 `run { ... }` 独立场景（含多种光标/选区组合与 5 组不同列索引测试）。
   - `manipulation/ParadoxLocalisationFileManipulationServiceTest.kt`：`localisations`（3 个 `run { ... }` 分别测文件、第 0 个与第 1 个属性列表）。
   - `manipulation/ParadoxScriptFileManipulationServiceTest.kt`：`members_basicAndOptions`（3 个 `run { ... }` 分别测默认、带条件与反向序列）。
   - `util/ParadoxParameterContextManagerTest.kt`：`getArgumentTupleList_basic` 在单个 `@Test` 中通过 4 个 `run { ... }` 块分别执行 4 次 `configureByText`。
   - `intentions/localisation/CopyLocalisationListIntentionsTest.kt`：`testSimple` 在同一 `@Test` 中先后触发 `CopyLocalisationListWithLocaleIntention` 与 `CopyLocalisationListWithoutLocaleIntention` 并各自校验剪贴板。
   - `util/ParadoxLocalisationManagerTest.kt`：`isRichLocalisationText_test` 将 `checkEscape = true` 与 `false` 共 48 组输入塞入 1 个 `@Test`（属纯单元测试矩阵，宜改造为 JUnit4 `@RunWith(Parameterized::class)`）。
3. **长测试类缺少 `// region ... // endregion` 分组（14 个类，均超过 120 行）**：
   - `intentions/csv/QuoteOrUnquoteLiteralIntentionsTest.kt`（125 行 / 11 `@Test`）
   - `intentions/cwt/PutMembersIntentionsTest.kt`（212 行 / 9 `@Test`）
   - `intentions/cwt/QuoteOrUnquoteLiteralIntentionsTest.kt`（186 行 / 18 `@Test`）
   - `intentions/script/ChangeDefinitionInjectionModeIntentionTest.kt`（124 行 / 10 `@Test`）
   - `intentions/script/PutMembersIntentionsTest.kt`（239 行 / 10 `@Test`）
   - `intentions/script/QuoteOrUnquoteLiteralIntentionsTest.kt`（177 行 / 17 `@Test`）
   - `inspections/script/common/IncorrectSyntaxInspectionTest.kt`（217 行 / 11 `@Test`）
   - `manipulation/ParadoxCsvFileManipulationServiceTest.kt`（130 行 / 3 `@Test`）
   - `util/evaluators/ParadoxInlineMathExpressionEvaluatorTest.kt`（169 行 / 6 `@Test`）
   - `util/evaluators/ParadoxInlineMathExpressionEvaluatorWithSvTest.kt`（165 行 / 9 `@Test`）
   - `util/renderers/ParadoxLocalisationTextHtmlRendererTest.kt`（255 行 / 20 `@Test`）
   - `util/renderers/ParadoxLocalisationTextPlainRendererTest.kt`（184 行 / 15 `@Test`）
   - `util/renderers/ParadoxLocalisationTextQuickDocRendererTest.kt`（278 行 / 20 `@Test`）
   - `util/renderers/ParadoxScriptTextPlainRendererTest.kt`（299 行 / 31 `@Test`）
4. **`codeInsight/hints/` 覆盖深度偏浅**：13 个测试类中有 10 个仅包含单一的 `preview()` 快照测试，尚未覆盖设置项截断（如子类型截断、显示开关切换）、跨游戏类型与解析失败边界。

---

## 4. 优先级评估与后续执行建议

### 4.1 高优先级（缺陷止血、假绿治理与高风险核心盲区）

| 优先级 | 目标对象 | 缺陷 / 缺口事实 | 建议行动 | 推荐形态 |
|---|---|---|---|---|
| **P0** | `ParadoxLocalisationCodeInsightContextFactory` & `MissingLocalisationInspection` | 第 251 行 `.any`/`.none` 取反导致修正本地化漏检并短路普通本地化引用；第 344 行忽略 `checkPrimaryForDefinitions` 开关 | 修复两处逻辑后，补充 `ParadoxLocalisationCodeInsightContextFactoryTest` 与 `MissingLocalisationInspectionTest`（含 `MissingImageInspectionTest` 对照） | `BasePlatformTestCase` + `ChronicleTestScope` |
| **P0** | `intentions/localisation/ReplaceScriptedVariableReferenceWithResolvedValueIntention` | 在本地化文件中错误使用 `ParadoxScriptElementFactory` 进行跨语言 PSI 替换并残留 `$...$` | 改为替换外层 `ParadoxLocalisationParameter` 为 `ParadoxLocalisationElementFactory.createText(...)`（或定位逻辑），并补齐直接测试 | `BasePlatformTestCase` + `ChronicleTestScope` |
| **P1** | `SpecialPathServiceImpl` & `tools/*Test` | `resolveSteamPathFromRegistry()` 的 `key32` 重复写为 `WOW6432Node`；`SpecialPathServiceTest` 9/9 用例与 `SpecialUrlServiceTest` 5/14 用例无断言且混入宿主机耦合 | 修复 `key32`；为 `SpecialPathServiceImpl` 补齐基于临时目录的 VDF 解析与路径计算纯单测并分离 `includeLocalEnv()`；为 `SpecialUrlServiceImpl` 补齐离线 URL 拼接断言 | 纯单元测试（`Parameterized` / JUnit4） |
| **P1** | `ParadoxLocalisationArgumentManager` & `ParadoxMarkerManager` & `ParadoxNameValidators` | `%%` 格式化标签重复计入 `%`；`isLeftMaker` 拼写笔误；三者均无直接单元测试 | 修复 `%%` 索引步进与 `isLeftMarker`/`isLeftOrRightMarker` 命名（同步调整 2 处调用点）；补齐三者纯单元测试 | 纯单元测试（JUnit4 / `Parameterized`） |

### 4.2 中优先级（高性价比可补测子系统与核心编辑器盲区）

1. **补齐空白核心编辑器与代码洞察子包**：
   - `highlighting/`（3 个语义高亮注释器）与 `folding/`（3 个语义折叠构建器）。
   - `editor/` 可测逻辑（`ParadoxScriptSemanticWordSelectionHandler`、`ParadoxLocalisationSemanticWordSelectionHandler`、`ParadoxSemanticTypedHandler`）。
   - `codeInsight/highlighting/`（`ParadoxHeavyBraceHighlighter` 与 2 个 `ReadWriteAccessDetector`）、`codeInsight/color/`、`codeInsight/type/`、`codeInsight/parameterInfo/`、`codeInsight/template/postfix/` 与 `codeInsight/` 根级 `ParadoxDefinitionDeclarationRangeHandler` / `ParadoxTargetElementEvaluator`。
   - `codeInsight/markers/`（13 个装订线提供器与 `ParadoxGotoRelatedItem`）与 `codeInsight/navigation/`（核心 `Goto*Handler` 与 `GotoSuperDefinitionActionHandler`）。
   - `codeInsight/documentation/`（`ParadoxDocumentationManager`/`CwtDocumentationManager`、`DocumentationTarget` 与锚点链接解析）与 `codeInsight/generation/ParadoxLocalisationGenerationService`。
2. **补齐代码检查、修复、重构与操纵盲区**：
   - `inspections/` 空白集群：`script/statement/*`（6）、`script/complexExpression/*`（10）、`script/definitionInjection/*`（2）、`script/inlineScript/*`（4）、`script/scope/*`（4）、`suppress/*`（4）、`OverrideForFileInspection`、`IncorrectFileEncodingInspection`、`UnmatchedFileInspection` 与 `localisation/{common,complexExpression,scope}` 未测类。
   - `fixes/` 核心快速修复：`ParadoxExpressionFixService`、`EscapeCommandFix`、`QuoteLiteralFix`、`ReplaceWithExpressionFix`、`ReplaceWithSimilarExpressionFix` 与 2 个 `ErrorQuickFixProvider`。
   - `refactoring/` 可测逻辑：5 个 `*InlineProcessor`、`ParadoxNameSuggestionProvider`、参数重命名校验器及 `IntroduceLocalScriptedVariableHandler` / `IntroduceGlobalScriptedVariableHandler`。
   - `manipulation/`：`ParadoxEventManipulationService`、`ParadoxSyntaxManipulationService`、`ParadoxScopeAwareManipulationService` 补测。
3. **补齐查找、导航、VFS 与核心变更收集器**：
   - `findUsages/`（4 个 `Provider`、4 个 `WordScanner`、`HandlerFactory` 与 `Handler`）、`usages/`（2 个 `UsageTypeProvider` 与 3 个分组规则提供器）、`navigation/`（`ChronicleChooseByNameUtil` 与 6 个 `ChooseByNameContributor`）、`hierarchy/`（3 个 `TreeStructure` 与 `ParadoxHierarchyManager`）。
   - `ParadoxFileChangeCollector`、`ParadoxFileTypeOverrider`、`ParadoxThreadContext` 与 `vfs/`（`ParadoxFileEncodingService`、`ParadoxUtf8BomOptionProvider`）。
   - `util/` 重点未测项：`ParadoxLocalisationTextInlayRenderer`、`ParadoxComplexExpressionEvaluator`、`ParadoxEvaluationService`、`ParadoxRecursionManager`、`ParadoxTextColorManager`、`ParadoxFileManager`、`ParadoxLocaleManager`、`ParadoxDefinitionPresentationUtil`。
4. **补齐 `actions/` 与 `intentions/` 可测入口**：
   - `actions/`：`CopyPathFromEntryProvider`、`CopyPathFromRootProvider`、`CopySteamPageUrlProvider`、`ParadoxQualifiedNameProvider`、`CwtQualifiedNameProvider`、2 个 `CreateDirectoryCompletionContributor` 及 `actions/csv/*` 行列动作。
   - `intentions/`：`ParadoxCopyIntentionService` 与 3 门语言的 `CopyOnElementIntentions`、`EvaluateInlineMathIntention` 可用性/预览。

### 4.3 低优先级与既有测试结构规范收口

1. **拆分既有“一对多”并改造纯单测矩阵**：拆解 `ParadoxCsvFileManipulationServiceTest`、`ParadoxLocalisationFileManipulationServiceTest`、`ParadoxScriptFileManipulationServiceTest`、`ParadoxParameterContextManagerTest` 与 `CopyLocalisationListIntentionsTest` 中的 `run { ... }` 与串联意图断言；将 `ParadoxLocalisationManagerTest` 改写为 `@RunWith(Parameterized::class)`。
2. **补全规范标识与加深提示测试**：修正 `ParadoxDefinitionInfoHintsProviderTest` 错位命名；为 14 个超过 120 行的测试类补全 `// region ... // endregion`；为 `codeInsight/hints/` 补充除 `preview()` 外的语义、截断与 14 个传统提供器测试。
3. **严格维持低 ROI 边界**：对于 `ui/`（35 个 Swing 弹窗/表格/面板）、`diff/`（Diff 请求链路与 UI 弹窗）、`projectView/`（树窗格与节点）、`editor/*EditorNotificationProvider`、`actions/{config,settings,tools}/`、`refactoring/*Dialog` 与 `codeInsight/navigation/*Action` 等重 UI 胶水以及纯载体/接口文件，暂不投入独立单元测试。

---

## 5. 报告数据来源与方法说明

- **数据采集范围与方法**：本次调研基于当前工作区源码与测试代码的只读静态盘点与语义结构审查；借助 IntelliJ 语义索引工具（`ide_search_text`、`ide_find_symbol`、`ide_diagnostics`）与目录文件枚举，对 `src/main/kotlin/icu/windea/pls/lang/` 第 2 部分全部 `656` 个生产文件、`src/test/kotlin/icu/windea/pls/lang/` 下 `90` 个直接测试文件、`src/test/kotlin/icu/windea/pls/test/issues/` 下 `25` 个回归测试类以及 `src/test/testData/` 关联测试夹具进行了逐包核验，并逐一阅读了核心生产实现、异常高危文件与重点存量测试源码。
- **统计口径与局限说明**：所有生产文件数（`656`）、直接测试类数（`90`）、活跃 `@Test` 数（`692`）与测试数据文件数均来自当前工作区静态统计结果；调研过程未执行 Gradle 全量或局部测试运行，也未采集运行时字节码行覆盖率指标，覆盖度评估侧重可测性分层、直接/间接覆盖映射、测试粒度合规性与源码静态缺陷识别。
