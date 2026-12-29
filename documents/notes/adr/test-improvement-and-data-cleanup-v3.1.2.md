# 测试数据分层清理、`lang` 语义模块补测与关联缺陷修复（v3.1.2）

> - 模块：测试 > 通用
> - 版本：`v3.1.2`
> - 日期：`2026-12-25`
> - 状态：已完成（第 1、2、3 类已落地，第 4 类暂不纳入本版本）
> - 标签：`testing` / `fixtures` / `lang` / `bugfix` / `v3.1.2`
> - 现行规范：[testing.md](../guidelines/testing.md)
> - 承接档案：[测试体系治理、规范校准与覆盖率提升规划（v3.1.1）](test-improvement-and-coverage-v3.1.1.md)

## 背景与问题

承接 `v3.1.1` 测试体系治理收尾结论，本版本继续推进测试数据整理与 `lang` 语义模块补测，主要面对两类问题：

1. **既有测试数据存在主题耦合与历史占位命名**：部分外围测试（作用域匹配/合并、求值器、意向动作、渲染器、分析资源与 Markdown 扩展测试）仍挂载 `chronicle/` 根目录或混用旧命名占位符，影响夹具自包含性与后续演化。
2. **`lang` 语义模块仍存覆盖盲区**：`type/`、`data/`、`overrides/`、`psi/`、`complexExpression/`、意向动作以及若干代码检查快速修复与边界分支缺少直接或充分的回归用例。

## 分层决策

结合夹具耦合度与版本控制边界，将 `v3.1.2` 的测试数据清理与补测工作拆分为四类渐进推进：

- **第 1 类：外围夹具脱钩中性化与 `lang` 补测（已落地）**：完成外围模块与 `chronicle/` 根挂载解耦及占位名中性化，补齐 `type/`、`data/`、`overrides/`、表达式检查、`psi/`、`complexExpression/`、意向动作与检查快速修复等板块的测试与回归用例，并通过对抗性复核收口。
- **第 2 类：`inlayHints/` 主题化测试数据整理与同步（已落地）**：完成 `features/inlayHints/` 与 `chronicle/` 夹具解耦、全部 27 个预览文件与 `collectForPreview` 补齐（含 DDS 图标资源解码）、偏移锚点校验加固与中性边界测试补充。
- **第 3 类：索引夹具整理与 `index`/`search` 补测（已落地）**：将 `features/index/` 重构为以 `common/grimoires/` 与附属目录为中心的两层夹具，清理旧混合目录并补齐 `lang/index/` 受约束索引、`ParadoxMergedIndex`、`ParadoxDefinitionInjection*` 以及 `lang/search/` 及其子包的测试与回归用例，并通过对抗性复核收口。
- **第 4 类：`chronicle/` 快照（暂不纳入本版本）**：维持既有展示快照目录只读冻结，不在 `v3.1.2` 中调整其结构与内容。

## 第 1 类实施结果

第 1 类共按 6 轮补测/整理提交叠加 1 轮对抗性复核收口提交落地（对应 `dev/3.1.2-dev` 上 `412ad54805`–`059f7148f3`）：

- **外围夹具脱钩与中性化（`412ad54805`）**：将 `ParadoxScopeMatchServiceTest` 与 `ParadoxScopeMergeServiceTest` 切至 `features/scope`，移除 `JsonTestBase` 中未使用的 `chronicle` 根挂载；在 `features/evaluators/` 与 `features/intentions/` 下新增自包含 defines 夹具并修正 `ParadoxArrayDefineReferenceExpressionEvaluatorTest` 的根路径笔误；中性化 `features/renderers/localisation/main.test.yml` 与 `src/test/resources/analysis/` 占位名称并同步断言。
- **Markdown 夹具迁移（`6750ec99ec`）**：在 `src/test/testData/features/markdown/` 下新增最小自包含规则、角色定义与双语本地化夹具，将 `MarkdownTestBase` 默认路径与 `prepareInlineCodeTargets()` 迁出 `chronicle/`，同步更新 7 个受影响的 Markdown 测试类。
- **`type`、`data`、`overrides` 与表达式检查补测（`13ab3c66cf`）**：新增 `ParadoxTypeServiceTest`、`CwtTypeServiceTest`、`ParadoxScriptDataResolverTest`、`ParadoxScriptDataExtensionsTest` 与 `ParadoxOverrideComparatorTest`；扩充 `ParadoxOverrideServiceTest` 的 `DUPL` 与跨根 `FIOS`/`LIOS` 断言；补齐表达式检查 ADR 追踪用例并修正既有笔误与重复报错用例。
- **`psi` 服务与 `complexExpression` 契约补测（`8966384942`）**：扩充 `ParadoxPsiServiceTest` 内联与引入重构用例；新增 `ParadoxPsiFileServiceTest`、`ParadoxPsiTreeChangePreprocessorTest`、`ParadoxPsiExtensionsTest`、`ParadoxComplexExpressionAttributesEvaluatorTest` 与 `ParadoxComplexExpressionContractTest`。
- **意向动作补测与负向边界加固（`5162b536ca`）**：新增 `ReplaceLocalisationFromLocaleIntentionTest`，加固 `CopyLocalisationListIntentionsTest`、`CopyOnElementIntentionsTest`（`csv`/`localisation`/`script`）与值替换类意向动作的负向边界。
- **代码检查快速修复验证与边界补强（`f535d2cd76`）**：验证 `UnsupportedParameterInspection`、`IncorrectSyntaxInspection`、`IncorrectCommandExpressionInspection` 与 `IncorrectDatabaseObjectExpressionInspection` 的快速修复应用效果，并补充作用域、脚本变量与颜色检查的负向边界。
- **对抗性复核收口（`059f7148f3`）**：补齐 `inlineInlineScript` 参数替换后仅剩空白文本的守卫与回归用例；补充 `EscapeCommandFix` 概念命令、本地化三步链式作用域切换、`DeleteStringByElementTypeFix` 仅管道符与反向区间及内联数学/行尾注释场景的边界测试；取消 `ReplaceLocalisationFromLocaleIntentionTest` 超时协程任务，在 `ParadoxScriptDataExtensionsTest` 拆卸阶段重置 `NestedData` 计数器，并同步将 `missing-expression-inspection-fix.md`、`too-many-expression-inspection-fix.md`、`unresolved-expression-inspection-fix.md` 状态标记为已实施。

## 第 2 类实施结果

第 2 类在前置缺陷修复与预览资源对齐（`fd09147a13`–`251fe7b96d`、`0a7d173142`）基础上，收口为 3 个提交落地（对应 `dev/3.1.2-dev` 上 `40bd778a7c`–`8188ca1259`）：

- **图标提示预览与 DDS 资源解码（`40bd778a7c`）**：在 `ParadoxHintsService` 中新增 `fillPreviewIconData` 与带缓存的 `loadPreviewIcon`，通过 `ImageIoService` 直接解码 `preview{,_zh}.properties` 指定的 DDS 资源路径（失败时回退至 `ChronicleIcons.Nodes.*`）；为 `ParadoxModifierIconHintsProvider`、`ParadoxModifierPresentableNameHintsProvider` 与 `ParadoxLocalisationIconHintsProvider` 补齐 `collectForPreview`。
- **夹具解耦与全部 27 个预览同步（`02db95cf9a`）**：为 `src/test/testData/features/inlayHints/` 建立自包含 `.config/`（`core/travel_journal.cwt` 及 `stellaris/` 子目录）、独立 `00_journal_defines.txt`、脚本、`00_entry_pages.csv`（含 6 行数据与末列 `fallback` 未解析引用）、双语 UTF-8 BOM 本地化文件与复用的 `mod_unknown.dds` 图标拷贝（`travel_blessing.dds` / `mod_travel_blessing.dds`）；清理 `features/inlayHints/` 内旧 `chronicle/` 副本（不改动 `src/test/testData/chronicle/`）；同步更新全部 27 个 `inlayProviders/` 预览文件与 42 项 `preview{,_zh}.properties` 偏移锚点，并将 10 个声明式测试类切换至 `features/inlayHints/.config`。
- **偏移锚点精确校验与中性边界补测（`8188ca1259`）**：将 `ParadoxHintsPreviewResourcesTest` 升级为结构校验与 `PreviewOffsetAnchorTest`（校验全部 27 个预览目录、解析 14 个非声明式预览文件并调用 `collectForPreview` 比对精确 PSI `endOffset`，同时断言 DDS 资源可直接解码）；新增 `ParadoxHintsProviderErrorHandlingTest` 验证 `ProcessCanceledException` 与 `IndexNotReadyException` 正常传播；在 `features/codeInsight_hints/` 补充 `type[sprite]` 多帧图标、`game_rules` / `on_actions`（含 `## event_type`）/ `scripted_variables` / `complex_enum_values` / `dynamic_values` 扩展规则优先级、`isParameterized()` 跳过、非纯数字封装变量引用及多游戏矩阵测试。定向执行 `icu.windea.pls.lang.codeInsight.hints.*`，共 21 个测试套件、83 条用例全部通过（0 失败、0 错误、0 跳过）。

## 第 3 类实施结果

第 3 类共按 3 轮夹具整理与补测提交、3 笔生产代码缺陷修复提交及 1 轮对抗性复核加固提交落地（对应 `dev/3.1.2-dev` 上 `00ddf7d4dc`–`2d7fd3a89b`）：

- **夹具重构与既有 `lang/index/` 迁移（`00ddf7d4dc`）**：将 `src/test/testData/features/index/` 收敛为以 `common/grimoires/`（12 本书目定义、36 个魔法、2 件武器、`grimoire_category` 与 `localisation/`、`localisation_synced/` 下带 UTF-8 BOM 的双语本地化）为核心的两层夹具；修复 `common/grimoires/indexes/00_grimoire_indexes.csv` 中 `book` 与 `magic` 列顺序错位问题并扩充目录条目；清理 `arcane_tomes/`、`academy_spells/`、`spell_schools/`、`whispered_words/`、`starships/` 等旧混合目录，整理为 `l_cluster/`、`empty_tome/`、`merchant_wolf/`、`solved_mysteries/` 与 `briefest_history/`，保留 `config_symbols.test.cwt`、`jomini/`、`common/.hidden.test.txt`、`common/ai_strategies/`、`common/defines/` 与 `gfx/` 等纯技术夹具；在 `grimoires.test.cwt` 中改用显式布尔子类型标记并在 `solved_mysteries.test.cwt` 中声明 `type[solved_mystery]`；同步迁移 15 个既有 `icu.windea.pls.lang.index` 测试类。
- **受约束索引、`ParadoxMergedIndex` 与定义注入全模式补测（`688e4d9f76`）**：新增 `ParadoxDefinitionConstrainedIndexTest`（覆盖 `EconomicCategoryIndex`、`TextColorIndex`、`TextIconIndex`、`TextFormatIndex` 与 `LocalisationIconResolvableIndex`）、`ParadoxLocalisationConstrainedIndexTest`（覆盖大小写不敏感 `ModifierIndex` 与支持 `inferred` 回退的 `EventIndex`）及 `ParadoxMergedIndexTest`（覆盖 `DynamicValue`、`Parameter`、`ParameterWithReadAccess`、`LocalisationParameter`、`ScopeInferrableDefinition`、`EventInOnAction`、`EventInEvent`、`OnActionInEvent`、`ShaderEffect` 与 `MeshLocator`，仅断言构建后查询结果与契约而不耦合内部构建过程）；扩充 `ParadoxDefinitionInjectionIndexTest` 与 `ParadoxDefinitionInjectionSearchTest` 覆盖全部 6 种注入模式及容错边界。
- **`lang/search/` 核心 API、Searcher 与选择器/排序补测（`31bc6e7f45`、`ab459786eb`、`870ccc2535`）**：新增 `ParadoxInlineScriptUsageSearchTest`、`ParadoxParameterSearchTest`、`ParadoxLocalisationParameterSearchTest`、`ParadoxMeshLocatorSearchTest`、`ParadoxShaderEffectSearchTest`、`ParadoxTargetByTextSearchTest` 与 `ParadoxFilePathShortcutsSearchTest`（`searchImage`、`searchModifierIcon`、`searchInlineScript`）；新增 `searchers/implementations/` 全部 5 个与 `searchers/usages/` 全部 8 个类的单元测试；新增 `ParadoxSearchSelectorAndQueryTest` 覆盖 `distinct()`、`contextSensitive()`、`locale()`、`preferLocale()`、`withConstraint()`、`onlyMostRelevant()`、`withFileExtensions()`、`withGameType()`、`filterBy()` 与 `processVariants()`，并新增 `ParadoxOverrideOrderSearchTest` 覆盖 `FIOS`、`LIOS`、`DUPL`、`ORDERED` 及同路径上下文排序；补充 `common/inline_scripts/solved_mystery_entry.txt` 与 `type[grimoire]` 的 `localisation` 规则块。
- **对抗性复核与加固（`2d7fd3a89b`）**：将 `grimoires_l_english.test.yml` 中的 `solved_mysteries_of_the_world_desc` 拆回两句描述加首条内容的完整结构（与 `grimoires_l_simp_chinese.test.yml` 对齐，保持 UTF-8 BOM）；将 `ParadoxFilteredRequestResultProcessorTest` 的 `acceptElement` 镜像自证断言替换为具体正/负用例（`ParadoxScriptString` 为 `true`、`ParadoxScriptProperty` 为 `false`）；在 `ParadoxTargetByTextSearchTest` 的 `Definition` 过滤分支中显式断言命中 `book_of_the_curtain`。复核后定向执行 `icu.windea.pls.lang.search.*` 与 `icu.windea.pls.lang.index.*`，共 48 个测试类、289 条用例（`lang.index` 233 条、`lang.search` 56 条）全部通过（0 失败、0 错误、0 跳过）。

## 延伸事项：顺带暴露并修复的 11 处生产代码缺陷

第 1 类与第 3 类补测及对抗性复核过程中共暴露并就地修复了 11 处真实生产代码缺陷：

1. **`ParadoxScriptDataResolver.resolveBlock` 忽略构造参数（`13ab3c66cf`）**
   - **根因**：`resolveBlock` 硬编码调用 `element.members(conditional = true, inline = true)`，完全忽略了构造参数 `forward`、`conditional` 与 `inline`。
   - **修复**：改为传递 `element.members(conditional = conditional, inline = inline).context { forward(forward) }`。
   - **回归验证**：`ParadoxScriptDataResolverTest`。
   - **延伸待评估提示**：`ParadoxScriptDataResolver.DEFAULT` 默认 `conditional = false, inline = false`，`INLINE` 默认 `conditional = false, inline = true`。修复后生产调用方 `ParadoxTechnologyService`（使用 `DEFAULT`）、`ParadoxBaseDefinitionDataProvider`（使用 `INLINE`）与 `ParadoxRootMetadataUtil`（使用 `DEFAULT`）不再默认展开条件化块；后续需结合真实模组样本评估上述调用方是否依赖条件化块展开语义。
2. **`ParadoxTypeService.findTypeDeclarations` 属性键提前返回导致漏查复杂枚举值（`13ab3c66cf`）**
   - **根因**：处理 `ParadoxScriptPropertyKey` 时直接 `return findTypeDeclarations(element.parent)`，即使父节点结果为空也不再继续下探 `complexEnumValueInfo`。
   - **修复**：仅在 `fromParent.isNotEmpty()` 时提前返回，允许空结果继续走后续复杂枚举值声明查找分支。
   - **回归验证**：`ParadoxTypeServiceTest`。
3. **`ParadoxPsiService.inlineInlineScript` 在空文件或替换后为空白文本时抛异常（`8966384942`、`059f7148f3`）**
   - **根因**：目标内联脚本文件为空，或经参数替换后文本仅剩空白时，调用 `ParadoxScriptElementFactory.createRootBlockFromText(project, newText)` 会抛出 `IncorrectOperationException`。
   - **修复**：在带参替换解析与最终块解析前均增加 `newText.isNotBlank()` 守卫，空白场景直接删除原用法节点。
   - **回归验证**：`ParadoxPsiServiceTest`。
4. **`script/ReplaceScriptedVariableReferenceWithResolvedValueIntention` 去引号破坏带空格字符串（`5162b536ca`）**
   - **根因**：`getResult` 返回去引号后的 `resolved.value` 而非原始字面量 `resolved.text`，替换含空格的字符串变量后会丢失引号。
   - **修复**：改为返回 `resolved.text` 以保留原始字面量文本（含引号）。
   - **回归验证**：`ReplaceScriptedVariableReferenceWithResolvedValueIntentionTest`。
5. **`DeleteStringByElementTypeFix` 与 `UnsupportedParameterInspection` 误删结尾 `$`（`f535d2cd76`）**
   - **根因**：`DeleteStringByElementTypeFix` 始终包含结束词元 `endElementType` 删除区间，导致移除参数默认值时连带删掉了结尾的 `$`（`PARAMETER_END`）。
   - **修复**：为 `DeleteStringByElementTypeFix` 新增 `endInclusive: Boolean = true`（为 `false` 时取 `e2.prevSibling ?: return` 并守卫 `end.startOffset < e1.startOffset`），并在 `UnsupportedParameterInspection.getDeleteDefaultValueFix` 中传入 `endInclusive = false`。
   - **回归验证**：`UnsupportedParameterInspectionTest`。
6. **`EscapeCommandFix` 不支持 `ParadoxLocalisationConceptCommand`（`f535d2cd76`）**
   - **根因**：仅尝试将 `startElement.parent` 强转为 `ParadoxLocalisationCommand`，导致数据库对象概念命令上的快速修复静默失效。
   - **修复**：通过 `when` 分支同时支持 `ParadoxLocalisationCommand` 与 `ParadoxLocalisationConceptCommand`。
   - **回归验证**：`EscapeCommandFixTest`、`IncorrectDatabaseObjectExpressionInspectionTest`。
7. **本地化 `IncorrectScopeSwitchInspection` 报错作用域报告错误（`f535d2cd76`）**
   - **根因**：切换失败时传入消息模板的是切换后的 `outputScopeContext.scope` 对象，而非切换前的作用域 id。
   - **修复**：在更新上下文前暂存 `val currentScope = inputScopeContext.scope`，报错时传入 `currentScope.id`。
   - **回归验证**：`IncorrectScopeSwitchInspectionTest`。
8. **`ParadoxMeshLocatorMergedIndexSupport.buildDataFromResolved` 类型与索引模型复制粘贴错误（`b84ecee278`）**
   - **根因**：实现中误判断 `resolved !is ParadoxShaderEffectLightElement` 并产出 `ParadoxShaderEffectIndexInfo`，导致 `MeshLocator` 合并索引无法正确记录网格定位点。
   - **修复**：改为检查 `ParadoxMeshLocatorLightElement` 并构造 `ParadoxMeshLocatorIndexInfo(resolved.name, resolved.gameType)`。
   - **回归验证**：`ParadoxMergedIndexTest`、`ParadoxMeshLocatorSearchTest`。
9. **`ParadoxOnActionInEventMergedIndexSupport.getScopesElementOffset` 查询父键复制粘贴错误（`b84ecee278`）**
   - **根因**：定位 `fire_on_action` 块时误调用 `element.queryParentBy("*/id")`，导致无法解析携带 `scopes` 块的 `scopesElementOffset`。
   - **修复**：改为调用 `element.queryParentBy("*/on_action").asProperty()`。
   - **回归验证**：`ParadoxMergedIndexTest`。
10. **`ParadoxSearchScope` 中 `modWithDependenciesScope` 与 `gameWithDependenciesScope` 设置读取对调（`dfe06131e2`）**
    - **根因**：`modWithDependenciesScope` 误读 `gameSettings`（且未使用 `finalGameDirectory` 与 `getDependencyDirectories(settings, modDirectory)`），`gameWithDependenciesScope` 误读 `modSettings`。
    - **修复**：改为与 `ParadoxSearchScope.fromFile` 一致，`modWithDependenciesScope` 读取 `modSettings` 并传入 `finalGameDirectory` 与 `modDirectory`，`gameWithDependenciesScope` 读取 `gameSettings`。
    - **回归验证**：`ParadoxSearchScopeTest`。
11. **`ParadoxQueryImpl.find` 未在查询前重置默认回退值（`e656fed872`）**
    - **根因**：复用同一 `ParadoxSearchSelector` 实例连续查询时，前一次查询留下的 `defaultValue` 可能泄漏至后续空结果查询中（尤其在 `onlyMostRelevant(true)` 场景下）。
    - **修复**：在 `ParadoxQueryImpl.find()` 入口调用 `selector.resetDefaultValue()`，与 `ChronicleIndexService.processFirstElementByKeys` 契约对齐。
    - **回归验证**：`ParadoxSearchSelectorAndQueryTest`。
    - **备注**：这确实是有必要的，例如某些场景下，查询可能存在多步，而其中某步可能且应当保持在空结果查询。

## 待评估提示与复核结论

本批次审查中识别出以下 4 项兼容性或设计权衡项，经复核后已逐项收口：

- **`ChronicleIndexKeys.DefinitionForLocalisationIconResolvable` 历史拼写（已修复）**：原索引 ID 字面量 `"paradox.definition.index.localisaionIconResolvable"`（缺字母 `t`）已修正为 `"paradox.definition.index.localisationIconResolvable"`，并同步仅将相关的 `ChronicleIndexVersions.Definition` 自 `104`（`3.0.4`）递增至 `105`（`3.1.2`），由 `ParadoxDefinitionConstrainedIndexTest` 补充字面量断言。
- **`ParadoxScriptedVariableImplementationsSearcher` 的包含语义（已修复）**：为与其他 `*ImplementationsSearcher` 对齐，实现需包含源元素自身及同文件中的后续局部封装变量；已改为通过 `selectFile(sourceElement)` 传入 `VirtualFile` 调用 `ParadoxScriptedVariableSearch.selector(project, file)`（避免传入 `PsiElement`/`PsiFile` 时触发偏移量过滤），并同步更新 `ParadoxScriptedVariableImplementationsSearcherTest` 覆盖前置、自身、后续及全局同名封装变量。
- **`ParadoxSearchSelector` 默认回退值的并发锁边界（已修复）**：原实现中 `selectOne()` 在 `defaultValueLock` 保护下更新 `defaultValue` 与 `defaultValuePriority`，而 `resetDefaultValue()` 与 `getDefaultValue()` 未加锁；现已统一改为基于 `AtomicReference<DefaultValue<T>?>` 的无锁原子更新（`updateAndGet` / `get` / `set`），并在 `ParadoxSearchSelectorAndQueryTest` 中补充优先级覆盖、同优先级保留与重置用例。
- **`ParadoxScriptDataResolver` 默认 `conditional = false` 的影响（已评估，后续版本关注）**：第 1 类修复后，`ParadoxTechnologyService`、`ParadoxBaseDefinitionDataProvider` 与 `ParadoxRootMetadataUtil` 不再默认展开条件化块；经核查，这些场景通常不应也不能使用条件化块，因此对真实游戏与模组文件无实际影响，后续版本如确有需求再重新评估与设计。

## 后续评估和改进

### 非声明式内嵌提示预览偏移注入与探测机制

经调研核查（详见 [report-inlay-hints-preview-injection-v3.1.2.md](../reports/report-inlay-hints-preview-injection-v3.1.2.md)），当前目标平台 `IU-2026.3` 不为传统 `InlayHintsProvider` 提供预览标记剥离钩子，且仅 `ParadoxScopeContextInfoHintsProvider`（1/14）可在不损失图标与片段级颜色的前提下迁至声明式 API。

对于替代 `{providerId}.{offset}` 偏移映射的若干方向，经评估后暂不采用：

- 语义锚点键只是将维护数字偏移转为维护自定义键推导规则与重复出现序号，并未从根本上消除映射成本，反而会将集中于 `properties` 的坐标分散到 14 个 `collectForPreview` 实现中。
- 拦截 `NewInlayProviderSettingsModel` 的代码注入强耦合平台内部实现与调用时序，跨 IDE 大版本维护脆弱性过高。
- 构建期资源剥离与偏移生成脚本需额外处理 `.csv` / `.yml` 引号、编码边界与双语映射，复杂度高于当前收益（偏移漂移已由 `PreviewOffsetAnchorTest` 在单测层兜底）。
- 虽然 `preview.properties` 与 `preview_zh.properties` 存在一定冗余（每个偏移对应一条条目，且部分图标路径、作用域文本与双语混合示例在两份文件中重复），但中英双语资源是必要的：部分内嵌提示对语言环境敏感（locale-sensitive），需要随用户 IDE 界面语言在中文与英文之间切换；从这一角度看，声明式内嵌提示那种将提示文本写进单一预览文件的“特殊注释注入”方式同样不太合适。

本轮仅落地低风险的官方 API 加固：`ParadoxHintsService` 新增基于 `UserData` 的 `markPreview` / `isPreview` 替代堆栈帧探测 `detectPreview(file, 4)`，由 `ParadoxHintsProvider.preparePreview` 标记预览文件；同时将 `ParadoxHintsProvider` 中原 `protected` 的 `isAvailable`、`collectFromElement` 与 `collectForPreview` 调整为公开，消除预览测试中的反射调用并直接覆盖 `preparePreview` → `getCollectorFor` 链路。

## 实施状态汇总

本 ADR 所列 3 项实施类任务均已落地并完成验收（第 4 类 `chronicle/` 快照维持冻结）：

- [x] **第 2 类：`inlayHints/` 主题化测试数据整理与同步**（已按 `40bd778a7c`–`8188ca1259` 落地，定向测试 83/83 通过）。
- [x] **第 3 类：索引夹具整理与 `index`/`search` 补测**（已按 `00ddf7d4dc`–`2d7fd3a89b` 落地并通过审查验收）。
- [x] **复核结论落实**：已完成上方 3 项代码修复与对应测试更新（`lang.index` 25 类 233 条、`lang.search` 23 类 57 条，共 48 类 290 条用例全部通过），并归档 `ParadoxScriptDataResolver` 评估结论（后续版本按需重评）。

## 修订记录

- `2026-12-25`：创建本 ADR，确立 `v3.1.2` 测试数据清理与补测四类分层决策，归档第 1 类 6 轮与对抗性复核落地结果及顺带修复的 7 处生产代码缺陷。
- `2026-12-26`：归档第 3 类 `features/index/` 夹具重构、`lang/index/` 与 `lang/search/` 补测、顺带修复的 4 处生产代码缺陷（编号 8–11）、对抗性复核收口（`2d7fd3a89b`）及 3 项新增待评估提示。
- `2026-12-26`：根据审查结果修复 `ChronicleIndexKeys.DefinitionForLocalisationIconResolvable` 拼写并递增 `ChronicleIndexVersions.Definition`、`ParadoxScriptedVariableImplementationsSearcher` 改为 `selector(project, file)`（`VirtualFile`）以包含自身与同文件后续局部封装变量、`ParadoxSearchSelector` 默认回退值改为 `AtomicReference`；保留 `ParadoxQueryImpl.find` 备注与 `ParadoxScriptDataResolver` 评估结论，移除已处理 review 注释。
- `2026-12-26`：移除 `features/index/` 中测试数据文件的文件名中的 `.test` 后缀（约定主题化的测试数据统一不使用）。
- `2026-12-29`：归档第 2 类 `inlayHints/` 夹具解耦、27 个预览文件与 `collectForPreview` 补齐、DDS 图标解码及中性边界补测结果（`40bd778a7c`–`8188ca1259`，83/83 通过），状态更新为已完成。
- `2026-12-29`：补充非声明式内嵌提示预览偏移注入调研报告与「后续评估和改进」小节；记录 `ParadoxHintsService.markPreview` / `isPreview`、`ParadoxHintsProvider.preparePreview` 与成员可见性公开化加固结论。
