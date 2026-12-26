# 测试覆盖度分析报告 - `icu.windea.pls.lang` 第 3 部分（v3.1.1）

> - 版本：`v3.1.1`
> - 日期：`2026-12-12`
> - 状态：`调研快照`
> - 定位：立足 `v3.1.1` 代码基线摸清家底的只读调研快照，为后续版本逐步补测提供基线依据（当前版本不安排大规模第 3 部分补测）
> - 范围：`src/main/kotlin/icu/windea/pls/lang/` 下 `analysis/`、`data/`、`type/`、`codeInsight/completion/`、`index/`、`search/`、`select/`、`injection/`、`match/`、`overrides/`、`psi/`、`references/`、`resolve/`（含 `complexExpression/`、`util/` 及原配置上下文合并落位类）、`scope/` 共 14 个子包（`406` 个生产 `.kt` 文件），对应 `src/test/kotlin/icu/windea/pls/lang/` 直接测试、`src/test/testData/`、`src/test/resources/` 与 `src/test/kotlin/icu/windea/pls/test/issues/` 等跨包间接覆盖

---

## 1. 报告概述

### 1.1 调研范围与架构边界

本报告对 `icu.windea.pls.lang` 模块第 3 部分（核心语义解析、匹配、索引、上下文、搜索、代码补全与复杂表达式子系统）开展只读测试覆盖度与测试质量审计，与第 2 部分（`actions/`、`intentions/`、`inspections/`、`codeInsight/hints/`、`editor/`、`folding/`、`highlighting/`、`manipulation/`、`presentation/`、`refactoring/` 等语言编辑器与交互动作子系统）保持严格互补：

- **生产代码规模**：共覆盖 14 个目标子包、`406` 个 `.kt` 生产文件。其中体量最大的三个子系统为 `resolve/`（126 文件，含 `resolve/complexExpression/` 92 文件）、`search/`（71 文件，含 `search/searchers/` 31 文件、`search/scope/` 13 文件）与 `codeInsight/completion/`（44 文件），其次为 `index/`（42 文件）、`references/`（38 文件）、`psi/`（36 文件）与 `match/`（18 文件）。
- **配置上下文演进边界**：既有规划中提及的 `resolve/configContext/` 已重构并收敛为 `resolve/CwtConfigContext.kt`、`resolve/CwtDeclarationConfigContext.kt`、`match/CwtConfigMatchContexts.kt` 及 `ep/resolve/config/` 下的扩展提供者（`CwtConfigContextProvider`、`CwtDeclarationConfigContextProvider`、`CwtOverriddenConfigProvider`），本次盘点已按现行代码落位完整纳入 `resolve/` 与 `match/` 统计。
- **测试分布错位与跨包间接覆盖特征**：目标包内共有 `48` 个直接测试 `.kt` 文件（含 `1` 个抽象基类 `ParadoxComplexExpressionTest`）、`541` 个 `@Test` 方法。值得注意的是，`search/` 下的 11 个 `*SearchTest` 类（`114` 个 `@Test`）物理落位在 `src/test/kotlin/icu/windea/pls/lang/index/` 中；而表面上测试文件数为 `0` 的 `codeInsight/completion/`、`references/`、`injection/` 与 `data/`，实际上被 `src/test/kotlin/icu/windea/pls/test/issues/`（25 个文件 / 105 个 `@Test`）、`test/features/`（3 个文件 / 35 个 `@Test`）、`test/chronicle/`（4 个文件 / 10 个 `@Test`）及 `lang/refactoring/`、`lang/util/renderers/` 等跨包集成测试部分经过。本次盘点严格区分“直接专项覆盖”“跨包/回归间接覆盖”与“彻底盲区”。

### 1.2 总体统计与直接/间接覆盖全景

| 子包 | 生产 `.kt` | 直接测试 `.kt` | 直接 `@Test` | 跨包 / `issues/` 间接覆盖实况 | 整体覆盖评级 |
|---|---:|---:|---:|---|---|
| `analysis/` | 10 | 4 | 11 | `ChronicleTestScope` 与所有集成测试隐式经过 `ParadoxAnalysisManager` / `DataManager` / `InjectionManager`；`ParadoxAnalysisService` / `GameManager` 仅局部单测。 | **弱覆盖**（核心入口缺直接单测） |
| `data/` | 6 | 0 | 0 | `data/annotated/ParadoxAnnotatedDataFactory` 由 `ChronicleAnnotatedSnapshotTest` 与 `Paradox*TextAnnotatedRendererTest` 覆盖；`ParadoxScriptDataResolver` 由 `ParadoxRootMetadataUtilTest` 间接经过。 | **仅间接覆盖**（通用数据解析与缓存无直接测试） |
| `type/` | 2 | 0 | 0 | 几乎无直接或间接断言，属于功能导航与快速文档类型提取链路盲区。 | **彻底盲区** |
| `codeInsight/completion/` | 44 | 0 | 0 | `Issue369Test`、`Issue374Test`、`Issue430Test`、`SnippetMatchTest` 通过 `myFixture.complete(CompletionType.BASIC)` 覆盖少数脚本引用、枚举与模板片段补全；CWT、Localisation、CSV 及复杂表达式补全等其余 40 余文件基本空白。 | **极弱间接覆盖**（90%+ 盲区） |
| `index/` | 42 | 22（含 11 个 SearchTest；针对索引自身 11 类） | 79（索引自身） | 11 个专项索引类覆盖率高；`ParadoxDynamicValueSearchTest` 间接覆盖 `ParadoxMergedIndex` 中 `DynamicValue` 切片；`ParadoxLocalisationIndexConstraint` 受 `Issue385Test` 间接牵涉；其余 9 个合并索引切片、5 个受约束定义索引及 `StubBuilder` / `ChronicleIndexService` 缺直接验证。 | **核心基础高覆盖，边缘/合并切片缺失** |
| `search/` | 71 | 0（测试置于 `lang/index/`） | 114（`index/*SearchTest`） | 11 个 `*Search` 已测；`ParadoxDefinitionSearch` / `FilePathSearch` / `LocalisationSearch` 等亦被 `ParadoxOverrideServiceTest`、`Issue458Test`、`Issue464Test`、`RelatedItemsTest` 经过；`implementations/`、`usages/`、`scope/` 及 6 个专项 `*Search` 无直接测试。 | **核心实体搜索高覆盖，作用域/用法/实现搜索盲区** |
| `select/` | 4 | 2 | 32 | `ParadoxSelectDslTest` 与 `ParadoxSelectDslSemanticTest` 直接覆盖路径查询、过滤、名称元素、内联与条件化块；`Issue399Test`、`Issue458Test`、`Issue464Test`、`ParadoxDefinitionManagerTest` 广泛复用。 | **高覆盖** |
| `injection/` | 4 | 0 | 0 | `Issue412Test` 与 `Issue418Test` 通过高亮注解间接验证参数值脚本注入与本地化富文本注入；存在 2 处未暴露的注入文本范围缺陷。 | **极弱间接覆盖**（存在已定位实现缺陷） |
| `match/` | 18 | 1 | 7 | `ParadoxTemplateMatchServiceTest` 直接测模板匹配；`ParadoxScriptExpressionMatcherMockConfigTest`、`SnippetMatchTest` 与 `Issue142Test`/`284`/`288`/`374`/`389`/`430`/`468` 间接覆盖候选处理与部分表达式匹配；`ParadoxConfigMatchService`（类型/子类型/复杂枚举/CSV 行匹配）与 `ParadoxPatternMatchService` 缺直接单测。 | **部分间接覆盖，核心匹配矩阵缺失** |
| `overrides/` | 2 | 1 | 25 | `ParadoxOverrideServiceTest` 覆盖策略解析与常见覆写检查；`RelatedItemsTest`、`PresentableItemsTest` 与 `OverrideFor*InspectionTest` 间接触发排序器；`DUPL`/跨根 `isOverrideCorrect` 与 `ParadoxOverrideComparator` 缺直接测试。 | **中高覆盖** |
| `psi/` | 36 | 1 | 2 | `ParadoxPsiServiceTest` 仅测 2 个注释工具方法；`ParadoxPsiFileService`、`ParadoxPsiExtensions`、`ParadoxPsiService` 内联与重构方法被 `refactoring/rename/`、`Issue385Test`、`Issue387Test`、`Issue389Test`、`Issue451Test` 局部触发；`ParadoxPsiMatchService`、`ParadoxPsiPresentationService`、`ParadoxPsiTreeChangePreprocessor` 与 `Description/Presentation` 属盲区。 | **极弱覆盖** |
| `references/` | 38 | 0 | 0 | `Issue374Test`、`Issue383Test`、`Issue385Test`、`Issue387Test`、`Issue389Test`、`Issue451Test`、`SnippetMatchTest`、`refactoring/rename/` 覆盖部分脚本/本地化表达式与参数/枚举引用解析及重命名；`csv/`、`cwt/`、`paths/`、`EventNamespace`、`TypeKeyPrefix`、`DefinitionInjection` 等多类引用无直接测试。 | **仅局部间接覆盖** |
| `resolve/` | 126 | 15（含 1 抽象基类） | 221 | `complexExpression/`（92 文件）已有 12 类 158 `@Test` 深度覆盖解析树结构；`resolve/` 根包仅 `ParadoxMemberServiceTest`（52）与 `ParadoxImageServiceTest`（11）有直接测试；`Issue324Test`、`Issue383Test`、`Issue385Test`、`Issue412Test`、`Issue429Test`、`Issue458Test`、`Issue464Test`、`ParadoxDefinitionManagerTest` 间接经过核心解析服务；`resolve/util/` 与十余个领域解析服务缺直接单测。 | **复杂表达式高覆盖，领域服务多依赖间接覆盖** |
| `scope/` | 3 | 2 | 50 | `ParadoxScopeMatchServiceTest`（32）与 `ParadoxScopeMergeServiceTest`（18）对匹配与合并逻辑覆盖充分；`ParadoxScopeService`（621 行，上下文求值链）`0` 直接测试，仅由 `Issue383Test`、`ChronicleAnnotatedSnapshotTest` 及作用域检查间接经过。 | **匹配/合并高覆盖，求值服务盲区** |
| **合计** | **406** | **48** | **541** | 另有 `issues/`（25 类 105 `@Test`）、`features/`（3 类 35 `@Test`）、`chronicle/`（4 类 10 `@Test`）、`ep/match/`（1 类 3 `@Test`）、`expression/`（1 类 7 `@Test`）提供跨包集成保障。 | — |

### 1.3 跨包间接覆盖映射与彻底盲区辨析

| 覆盖层级 | 涉及子系统与具体模块 | 实际验证能力与代表来源 | 局限与不可替代性 |
|---|---|---|---|
| **直接测试驱动，基本独立完备** | `select/`（4 文件 32 `@Test`）、`scope/` 的 `Match`/`Merge`（50 `@Test`）、`overrides/ParadoxOverrideService`（25 `@Test`）、`resolve/complexExpression/` 解析树拆分（12 类 158 `@Test`）、`index/` 常规文件与 Stub 索引（11 类 79 `@Test`）、`search/` 核心实体检索（11 类 114 `@Test`） | 通过构造最小化的测试配置或单点输入，断言边界行为、优先级、错误容错与游戏类型隔离（Stellaris vs Vic3）。 | 对错误码收集、复杂表达式 `getAllReferences`/`getErrors`、`ParadoxOverrideComparator` 与作用域求值链仍留有明显缺口。 |
| **看似“0 测试”，实被 `issues/` 与快照测试部分覆盖** | `data/annotated/ParadoxAnnotatedDataFactory`、`injection/`（`ParadoxLanguageInjector` / `Service`）、`references/`（部分 Script/Localisation 表达式与复杂枚举引用）、`resolve/ParadoxConfigService` / `ParadoxDefinitionService` / `ParadoxLocationService` / `ParadoxModifierService` / `util/ParadoxParameterSupportFactory`、`match/ParadoxMatchCandidateService` | `ChronicleAnnotatedSnapshotTest`（61 份展示文件对拍）持续验证 `ParadoxAnnotatedDataFactory` 全部 5 类注解生成；`Issue142Test`/`284`/`288`/`369`/`374`/`383`/`385`/`386`/`387`/`389`/`412`/`418`/`429`/`430`/`451`/`458`/`464`/`468` 与 `SnippetMatchTest`、`PresentableItemsTest`、`RelatedItemsTest` 从高亮、引用与回归用例侧验证了关键修复路径。 | 这类测试仅验证“已修复的历史回归点”或正常展示文本，无法覆盖负向分支、边界异常输入、缓存失效或全分支参数矩阵，且存在两处 `injection/` 范围 bug 因未写细粒度断言而逃逸。 |
| **仅有极弱或偶发间接经过，实际接近盲区** | `codeInsight/completion/`（44 文件中仅 3 个 Issue 测试与 `SnippetMatchTest` 触发少数 `complete(BASIC)`）、`analysis/ParadoxAnalysisManager` 与 `ParadoxGameTypeManager`、`resolve/` 多数领域服务（`ParadoxEconomicCategoryService`、`ParadoxTechnologyService`、`ParadoxSyntaxService`、`ParadoxInlineScriptService`、`ParadoxLocalisationIconService`、`CwtConfigSymbolService`、`ReferenceLinkService` 等）、`match/ParadoxConfigMatchService`（子类型/复杂枚举结构匹配）与 `ParadoxPatternMatchService` | 仅在平台测试初始化或渲染/重构调用链中被顺带调用，未对其独立分支、异常输入与多游戏差异建立断言。 | 一旦出现静默空返回、边界越界或缓存污染，现有回归套件难以第一时间精确归因定位。 |
| **彻底测试盲区（直接与专项间接均为 0）** | `type/`（`CwtTypeService`、`ParadoxTypeService`）、`search/scope/`（`ParadoxSearchScopeProvider` 及 8 个游戏/模组/依赖作用域类）、`search/searchers/implementations/`（5 类）、`search/searchers/usages/`（8 类）、`search/` 6 个专项搜索（`InlineScriptUsage`、`LocalisationParameter`、`Parameter`、`MeshLocator`、`ShaderEffect`、`TargetByText`）、`index/` 7 个受约束索引中的多数与 `ParadoxMergedIndex` 10 个非动态值切片、`psi/` 的 `ParadoxPsiMatchService` / `ParadoxPsiPresentationService` / `ParadoxPsiTreeChangePreprocessor` / `Description` / `Presentation`、`scope/ParadoxScopeService`、以及 4 门语言的补全贡献者与大多数 `CompletionProvider` | 几乎无任何测试主动构造断言验证其契约（除部分 `refactoring/rename/` 可能在内部触发 `ReferencesSearch` 间接走查个别 `UsagesSearcher`）。 | 属于后续版本最需要结合优先级与可测性切口逐步建立专项防护的空白地带。 |

---

## 2. 潜在生产缺陷与既有测试隐患汇总

### 2.1 只读审计发现的潜在生产缺陷与代码异常

1. **参数值语言注入传入未去引号范围导致变量悬空**：`src/main/kotlin/icu/windea/pls/lang/injection/ParadoxLanguageInjectionService.kt` 第 72–75 行先调用 `val rangeInsideHost = argumentValueRangeInsideHost.unquote(argumentValue)` 计算去除两侧双引号后的内部区间，并用其判定 `parameterValueQuoted`，但第 75 行构造 `ParadoxParameterValueInjectionInfo` 时仍传入了原带引号区间 `argumentValueRangeInsideHost` 而非 `rangeInsideHost`，导致 `rangeInsideHost` 实际未作用于最终脚本注入切片（当传入值带引号且内部为脚本片段时，注入后的脚本仍包含外层引号）。
2. **本地化文本语言注入 `TextRange.from` 长度错位多含尾引号**：`src/main/kotlin/icu/windea/pls/lang/injection/ParadoxLanguageInjectionService.kt` 第 144 行使用 `TextRange.from(1, text.length - 1)`，而 `TextRange.from(startOffset, length)` 的第二个参数为长度而非结束偏移；对于两端带引号的字符串 `text`（长度为 `L`），`from(1, L - 1)` 生成区间 `[1, L)`，多包含了末尾右引号 `"`（正确应为 `TextRange.from(1, text.length - 2)` 或 `TextRange.create(1, text.length - 1)`），与注释 `// 不包含括起的双引号` 及 `ParadoxLocalisationTextInjectionInfo` 文档契约相违背。
3. **递归守卫键名拼写笔误**：`src/main/kotlin/icu/windea/pls/lang/match/ParadoxExpressionMatchService.kt` 第 92 行 `val guardName = "exprssion.matchesConstant"` 存在 `exprssion` 拼写笔误（当前仅用于该处局部守卫，无功能冲突，建议在后续重构时顺带规范）。

### 2.2 既有测试隐患与结构规范问题

1. **`ParadoxGameManagerTest` 嵌套参数化未接入外层运行器且存在恒假 `Assume` 守卫**：`src/test/kotlin/icu/windea/pls/lang/analysis/ParadoxGameManagerTest.kt` 外层类未标注 `@RunWith(Enclosed::class)`，导致内嵌 `@RunWith(Parameterized::class) class PerGameType` 在运行外层测试类时不会执行；更严重的是，第 71 行 `Assume.assumeTrue("Branch path for ${gameType.title}: (not found)", branchPath != null && rootPath.isRegularFile())` 误将 `branchPath.isRegularFile()` 写成了 `rootPath.isRegularFile()`（`rootPath` 在第 66 行已断言为目录），导致该守卫恒为 `false` 从而静默跳过；此外本地游戏目录检测未使用 `ChronicleAssume.includeLocalEnv()`。
2. **`ParadoxAnalysisServiceTest` 运行器注解与基类错位**：`src/test/kotlin/icu/windea/pls/lang/analysis/ParadoxAnalysisServiceTest.kt` 外层使用 `@RunWith(JUnit4::class)` 而非 `@RunWith(Enclosed::class)`，同样导致内嵌 `PerGameType` 参数化测试脱钩；`isIgnoredFile_topLevel` 与 `isIgnoredFile_forced` 仅测纯路径规则，却令外层类继承了 `BasePlatformTestCase`；`PerGameType.getRootMetadata` 亦未采用 `ChronicleAssume.includeLocalEnv()`。
3. **`ParadoxPsiServiceTest` 存在显著“一对多” `run {}` 堆叠**：`src/test/kotlin/icu/windea/pls/lang/psi/ParadoxPsiServiceTest.kt` 全部 2 个 `@Test` 方法分别堆叠了 2 个与 3 个互不相关的 `run { ... }` 场景，违反一对一/多对一粒度规范。
4. **`ParadoxTemplateExpressionTest` 存在依赖真实规则的 `Assume` 用例与仅打印型断言**：`src/test/kotlin/icu/windea/pls/lang/resolve/complexExpression/ParadoxTemplateExpressionTest.kt` 第 48–81 行的两个测试直接从内置规则挑选首个命中规则并以 `Assume.assumeTrue` 兜底，其中 `template_enum_placeholder_dumpOnly_test` 仅断言 `out.isNotBlank()`（属于诊断性打印残余）。此外该目录下 12 个测试类有 11 个缺少 `// region ... // endregion` 分组，且大量用例在测试体中调用 `exp.renderAndPrintln()` 向标准输出刷屏。
5. **`ParadoxImageServiceTest` 缺少 `@After` 临时目录清理**：`src/test/kotlin/icu/windea/pls/lang/resolve/ParadoxImageServiceTest.kt` 仅在 `@Before` 中清理 `build/tmp/paradox-image-service-test`，未在 `@After` 中收尾清理。
6. **其余局部测试结构细节**：`ParadoxScriptedVariableSearchTest.test_Local_withOverride` 包含 2 个活跃 `run {}` 块及 1 段注释掉的 `run {}` 代码；`ParadoxSelectDslTest` 与 `ParadoxSelectDslSemanticTest` 缺少 `// region` 分组，且部分方法（如 `nameElement_and_nameFieldElement_variants`）将多组无关联参数塞入单个方法；`ParadoxScopeMatchServiceTest` 与 `ParadoxScopeMergeServiceTest` 仅在 `doSetUp()` 中显式初始化了 `Stellaris` 规则分组，依赖 `Vic3` 无自定义作用域配置从而回退为空模型的隐式假设（虽然当前成立，建议显式初始化或加注释锁定前置条件）。

---

## 3. 分包逐子系统覆盖度深度盘点

### 3.1 `analysis/`（10 文件 | 4 直接测试类 | 11 `@Test`）

#### 生产架构与规模

`analysis/` 承担游戏与模组根目录元数据识别、文件路径与入口目录映射、语言环境/文件信息注入与缓存管理，是整个 `lang` 模块语义分析的前置底座：

- **元数据与根/文件解析**：`ParadoxAnalysisService`（文件忽略判定、根元数据、推断游戏类型、入口目录相对路径解析 `resolvePathAndEntry`、本地化语言环境快速提取）、`ParadoxAnalysisManager`（375 行，带缓存的 `getRootInfo`、`getFileInfo`、`getLocaleConfig`、`selectRootFile`/`selectFile`/`selectGameType`/`selectLocale`、`isEquivalent`、`getSelectedGameType` 等核心入口）。
- **注入与生命周期支撑**：`ParadoxAnalysisDataManager`（管理 `KeyRegistry` 缓存键、弱引用追踪文件表及全局测试注入标记）、`ParadoxAnalysisInjectionManager`（测试夹具/文件名推断游戏类型与元信息注入 API）、`ParadoxAnalysisScope`（Kotlin context receivers 内联作用域属性）、`ParadoxAnalysisLifecycleService`（`Disposable` 防内存泄漏清理）。
- **游戏与配置元数据工具**：`ParadoxGameManager`（游戏目录校验、版本比较 `compareGameVersion`、可执行文件路径与分支文件探测）、`ParadoxGameTypeManager`（加载 JSON 元数据映射、游戏/模组限定名格式化、入口路径遍历）、`util/ParadoxMetadataUtil`（启动器 V2/V3/V4+ `playlist.json` 与位置字段互转、Steam ID 与 `.mod` 描述符映射）、`util/ParadoxRootMetadataUtil`（读取 `launcher-settings.json`、`metadata.json` 与 `descriptor.mod`）。

#### 直接与间接覆盖实况

- **直接测试（4 类 11 `@Test`）**：`ParadoxAnalysisServiceTest`（3 `@Test`，仅 `isIgnoredFile_topLevel` 与 `isIgnoredFile_forced` 有效运行，内嵌 `PerGameType` 脱钩且受限本地环境）、`ParadoxGameManagerTest`（3 `@Test`，`compareGameVersion` 单方法测 17 组比较；内嵌 `PerGameType` 脱钩且 `getBranchPath` 因 `rootPath.isRegularFile()` 笔误恒跳过）、`ParadoxMetadataUtilTest`（2 `@Test`，基于 `src/test/resources/tools/` 测试 `detectLauncherPlaylistPositionIsInt`）、`ParadoxRootMetadataUtilTest`（3 `@Test`，基于 `src/test/resources/analysis/` 测试三种元数据文件正常读取）。
- **间接覆盖**：`ParadoxAnalysisManager`、`ParadoxAnalysisDataManager`、`ParadoxAnalysisInjectionManager` 与 `ParadoxAnalysisLifecycleService` 作为 `ChronicleTestScope` 底座被全仓几乎所有平台测试隐式使用；`Issue456Test` 间接使用了版本与路径元信息。

#### 盲区、风险与补测建议

- **主要盲区**：`ParadoxAnalysisService.resolveRootInfo` / `resolveFileInfo(VirtualFile/FilePath)`（特别是 `gameEntryPaths`/`modEntryPaths` 多入口与 `infoPresentablePath` 白名单、目录与被忽略文件分组回退）、`ParadoxAnalysisManager.selectGameType` / `selectLocale`（VCS `LightVirtualFile`、注入文件 `VirtualFileWindow`、`StubBasedPsiElementBase` 绿桩擦除回退）、`ParadoxGameTypeManager` 全类、`ParadoxGameManager.validateGameDirectory` / `isBinariesDirectoryPath`、`ParadoxMetadataUtil.parseLauncherV2PositionToInt` / `formatLauncherPosition` / `buildDescriptorMapping`、`ParadoxRootMetadataUtil` 异常 JSON 与缺省名称回退父目录名。
- **后续补测路径**：
  1. **纯单元测试切口（优先、极低成本）**：剥离 `ParadoxAnalysisServiceTest` 中的 `isIgnoredFile` 测试为无夹具纯单测；补齐 `ParadoxGameManager.compareGameVersion`（参数化矩阵）、`isBinariesDirectoryPath`、`ParadoxGameTypeManager`（`getGameQualifiedName`/`getModQualifiedName`/`metadataMap`）与 `ParadoxMetadataUtil.parseLauncherV2PositionToInt`/`formatLauncherPosition`/`buildDescriptorMapping`（基于 `@Rule TemporaryFolder`）。
  2. **平台集成测试**：为 `ParadoxAnalysisService.resolveFileInfo`、`ParadoxAnalysisManager`（缓存失效、`LightVirtualFile`、`selectLocale`、`selectGameType`）及 `ParadoxRootMetadataUtil` 缺失字段回退补充轻量 `BasePlatformTestCase` 测试，并修复 `ParadoxGameManagerTest` 与 `ParadoxAnalysisServiceTest` 的 `@RunWith(Enclosed::class)`、`ChronicleAssume.includeLocalEnv()` 及第 71 行 `branchPath.isRegularFile()` 错误。

---

### 3.2 `data/`（6 文件 | 0 直接测试类 | 0 `@Test`）

#### 生产架构与规模

- **脚本树通用模型与提取**：`ParadoxScriptData`（接口）、`ParadoxScriptDataImpl`（树节点与路径查找实现）、`ParadoxScriptDataResolver`（支持 `forward`、`conditional`、`inline` 开关遍历文件/块/值/属性）、`ParadoxScriptDataExtensions`（Kotlin 反射 `KType` 驱动的属性委托 `get` / `getAll` 与 `ParadoxScriptDataValueProvider` 缓存转换，支持基本类型、`Color`、`List`/`Collection` 及嵌套 `ParadoxDefinitionData`）、`ParadoxDefinitionDataService`（按 `ParadoxDefinitionDataProvider` EP 提取强类型定义数据）。
- **快照注解数据工厂**：`data/annotated/ParadoxAnnotatedDataFactory`（145 行，构建表达式类型、规则表达式、定义类型、覆盖策略与作用域上下文 5 类 `ParadoxAnnotatedData`）。

#### 直接与间接覆盖实况

- **直接测试**：`0` 个。
- **间接覆盖**：`ParadoxAnnotatedDataFactory` 已被 `ChronicleAnnotatedSnapshotTest`（基于 `src/test/testData/chronicle/` 61 个测试文件与 `.annotated` 对拍）以及 `lang/util/renderers/` 中的 `ParadoxScriptTextAnnotatedRendererTest`、`ParadoxCsvTextAnnotatedRendererTest` 高强度覆盖；`ParadoxScriptDataResolver.DEFAULT` 被 `ParadoxRootMetadataUtilTest` 间接经过（读取 `descriptor.mod`），`ParadoxDefinitionDataService` 则在渲染经济分类、科技树或文本图标提示时可能被业务测试顺带调用。

#### 盲区、风险与补测建议

- **主要盲区**：`ParadoxScriptDataResolver` 的 `INLINE`（内联脚本展开）、`conditional`（条件化块过滤）、`forward = false` 反向读取分支；`ParadoxScriptDataImpl.getData` / `getAllData` 多级路径查询与重复键语义；`ParadoxScriptDataValueProvider` 反射构建嵌套 `ParadoxDefinitionData`、`Color`、类型不匹配容错及用户数据缓存命中；`ParadoxDefinitionDataService` 的 `lenient = true/false` 行为；`ParadoxAnnotatedDataFactory` 在 CSV 表头跳过、空列回退及作用域未变化过滤分支。
- **后续补测路径**：在 `BasePlatformTestCase` 中新建 `ParadoxScriptDataResolverTest` 与 `ParadoxScriptDataExtensionsTest`（使用 `myFixture.configureByText` 即可覆盖 `ParadoxScriptDataResolver` 与反射委托契约，无需复杂外部夹具）。

---

### 3.3 `type/`（2 文件 | 0 直接测试类 | 0 `@Test`）

#### 生产架构与规模

- `CwtTypeService`（69 行）：负责 CWT 语言元素类型识别、向上查找 `CwtExpressionElement`、类型声明导航（`EnumValue`/`DynamicValue`）及表达式/规则类型提取。
- `ParadoxTypeService`（250 行）：负责 Paradox 三门语言的“类型/结构信息弹窗（Expression Type / Type Declaration）”底层支撑，整合 `ParadoxExpressionElement`、`ScriptedVariable`、本地化属性、参数类型判定、定义/复杂枚举类型声明跳转（`findTypeDeclarations`）、名称/定义类型/本地化类型/规则表达式/覆盖策略/作用域上下文的统一提取。

#### 直接与间接覆盖实况

- **直接测试**：`0` 个。
- **间接覆盖**：全仓测试中无任何针对 `CwtTypeService` 或 `ParadoxTypeService` 的直接调用或引用，`findTypedElements`（特别是内插参数 `elementAt == element.idElement` 精准边界）、`findTypeDeclarations` 与 `getConfigExpression` / `getScopeContext` 等均属于彻底盲区。

#### 盲区、风险与补测建议

- **主要盲区**：插值参数光标精准命中 `idElement` vs 命中 `$` 边界时的 `isTypedElement` 分流；定义名值（`isDefinitionName`）回溯到父定义并定位多子类型声明的逻辑；CSV 表头与数据列在 `getConfigExpression` 中的 `isMatchedColumnConfig` 过滤；CWT 中 `EnumValue` 与 `DynamicValue` 的父节点跳转。
- **后续补测路径**：高性价比平台集成测试——只需 `BasePlatformTestCase` + `ChronicleTestScope` 配置轻量内联脚本/CWT/CSV 文本即可系统覆盖两个服务的所有公开方法（优先补 `ParadoxTypeServiceTest`）。

---

### 3.4 `codeInsight/completion/`（44 文件 | 0 直接测试类 | 0 `@Test`）

#### 生产架构与规模

这是第 3 部分中完全缺少专门测试体系的最大子包（44 个 `.kt` 文件）：

- **通用与共享骨架（17 文件）**：`ParadoxCompletionManager`（528 行，统筹键补全、值补全、属性值补全、内联脚本用法、定义注入与基数出现次数检查 `shouldComplete`）、`ParadoxExpressionCompletionManager`（404 行，各类简单/引用表达式补全与作用域过滤 `isNextScopeMatched`）、`ParadoxComplexExpressionCompletionManager`（1,006 行，全部 12 类复杂表达式的不完整模式解析与逐段补全）、`ParadoxClauseTemplateCompletionManager`（283 行，带展开子句模板的 `LookupElement` 构建与实时模板交互）、`ParadoxExtendedCompletionManager`（扩展规则补全）、`ParadoxCompletionFactory`、`ParadoxCompletionContext`、`ParadoxCompletionPriorities`、`_accessors.kt` / `_extensions.kt`，以及 CWT 侧 6 个核心类（`CwtCompletionManager` 385 行、`CwtCompletionFactory`、`CwtCompletionTemplateExpression`、`CwtCompletionContext`、`CwtCompletionPriorities`、`CwtCompletionProvider`）。
- **四门语言贡献者与提供者（27 文件）**：
  - `script/`（12 文件）：`ParadoxScriptCompletionContributor` 及 11 个 Provider（关键字、脚本变量名/引用、定义名、定值名、变量名、事件命名空间、脚本参数、内联脚本用法、定义注入表达式、通用脚本表达式）。
  - `localisation/`（11 文件）：`ParadoxLocalisationCompletionContributor` 及 10 个 Provider（Locale、本地化名、颜色、参数、脚本变量引用、图标、概念、文本图标、文本格式、通用本地化表达式）。
  - `csv/`（2 文件）：`ParadoxCsvCompletionContributor`、`ParadoxCsvExpressionCompletionProvider`。
  - `cwt/`（2 文件）：`CwtCompletionContributor`、`CwtCompletionProvider`。

#### 直接与间接覆盖实况

- **直接测试**：`0` 个测试类、`0` 个 `@Test`。
- **间接覆盖（极局部）**：仅 4 个跨包测试触发了 `myFixture.complete(CompletionType.BASIC)`：
  - `Issue369Test`（2 个补全用例）：验证含空格定义名的引号自动补全。
  - `Issue374Test`（2 个补全用例）：验证 `union` 展开下的枚举值与动态值补全。
  - `Issue430Test`（6+ 个补全用例）：验证模板表达式常量片段与引用片段在 `incomplete` 模式下的补全、前缀重命名及多模板候选。
  - `SnippetMatchTest`（2 个补全用例）：验证定义引用片段与本地化引用片段补全。

#### 盲区、风险与补测建议

- **高风险盲区**：
  1. `ParadoxComplexExpressionCompletionManager`（1,006 行）：仅 `ParadoxTemplateExpression` 片段补全在 `Issue430Test` 有所验证；`ScopeField` / `ValueField` / `VariableField` / `Command` 链式补全（`.` 后继、作用域过滤与提示图标）、`DatabaseObject`、`DefineReference`、`ArrayDefineReference`、`Tags`（含 `not(...)`）、`NameFormat` 与 `ScriptValueReference` 参数补全全无补全测试。
  2. `ParadoxCompletionManager` 键/值补全、`shouldComplete`（基于 `occurrences` 过滤超基数项）、覆盖规则（`overriddenConfigs`）及脚本根级类型键补全均无直接测试。
  3. Localisation 10 个 Provider（颜色、图标、`Concept`、文本图标、文本格式、参数）、CSV 列/表头补全、CWT 基于 `schema` 的属性/选项补全、`ParadoxClauseTemplateCompletionManager` 模板展开与 `InsertHandler` 引号闭合/等号插入逻辑均处于全盲区。
- **后续补测路径**：建议分三层逐步建立测试：
  1. **优先级最高（核心补全引擎与常见脚本/复杂表达式补全）**：基于 `BasePlatformTestCase` + `ChronicleTestScope` 在 `lang/codeInsight/completion/` 下建立 `ParadoxScriptCompletionTest`（覆盖键/值/作用域过滤/参数/内联脚本/定义注入/覆盖基数限制）与 `ParadoxComplexExpressionCompletionTest`（覆盖链式作用域、值字段、命令、定义引用等前缀补全与 `InsertHandler` 文本结果）。
  2. **中高优先级（本地化与 CSV 补全）**：建立 `ParadoxLocalisationCompletionTest` 与 `ParadoxCsvCompletionTest`，验证各专属触发符号（`$`、`§`、`£`、`@`、`[`）下的补全清单与插入光标位置。
  3. **中优先级（CWT 补全与纯优先度/模板单测）**：测试 `CwtCompletionManager` 基于内部 schema 的键/值/选项补全；纯函数 `CwtCompletionTemplateExpression` / 优先级常量可按需作轻量验证。

---

### 3.5 `index/`（42 文件 | 11 索引直接测试类 + 11 搜索测试类 | 79 索引 `@Test`）

#### 生产架构与规模

- **核心基建与合并索引（11 文件）**：`ChronicleIndexKeys`、`ChronicleIndexVersions`、`ChronicleIndexService`（230 行，封装 `FileBasedIndex` 与 `StubIndex` 的 dumb-mode 守卫、防死锁两阶段键收集 `processElementsByKeys` 等）、`ChronicleIndexUtil`（键构造方法与目录排除判定）、`IndexInfoAwareFileBasedIndex` / `CwtConfigIndexInfoAwareFileBasedIndex` / `ParadoxIndexInfoAwareFileBasedIndex`（支持按游戏类型与路径过滤以及 `VirtualFileGist` 懒加载索引）、`ParadoxMergedIndex`（331 行，基于 `ParadoxMergedIndexOptimizer` 与 `ParadoxMergedIndexSupport` 在一次遍历中产出 11 类合并索引信息并对内联脚本/注入文件启用懒加载）、`ParadoxMergedIndexService` / `Context` / `ThreadContext` / `Type` / `Types`。
- **专项文件索引与 Stub 索引（18 文件）**：`CwtConfigSymbolIndex`、`ParadoxFileLocaleIndex`、`ParadoxFilePathIndex`、`ParadoxIncludedDirectoryIndex`、`ParadoxComplexEnumValueIndex`、`ParadoxDefineNamespaceIndex`、`ParadoxDefineVariableIndex`、`ParadoxDefinitionIndex`、`ParadoxDefinitionInjectionIndex`、`ParadoxInlineScriptUsageIndex`、`ParadoxInlineScriptArgumentIndex`、`ParadoxLocalisationNameIndex`、`ParadoxSyncedLocalisationNameIndex`、`ParadoxScriptedVariableNameIndex`，以及受约束加速索引 `ParadoxDefinitionConstrainedIndex`（5 个子类）与 `ParadoxLocalisationNameConstrainedIndex`（2 个子类）。
- **约束、统计与 Stub 支撑（13 文件）**：`constraints/`（3 文件）、`statistics/`（2 文件：`ChronicleIndexStatisticService` / `Result`）、`stubs/`（8 文件：Script 与 Localisation 的 `StubBuilder` / `Definition` / `Factory` / `Registry`）。

#### 直接与间接覆盖实况

- **直接测试（11 个索引专属测试类，共 79 `@Test`）**：`CwtConfigSymbolIndexTest`（3）、`ParadoxComplexEnumValueIndexTest`（23）、`ParadoxDefineIndexTest`（3）、`ParadoxDefinitionIndexTest`（24）、`ParadoxDefinitionInjectionIndexTest`（10）、`ParadoxFileLocaleIndexTest`（2）、`ParadoxFilePathIndexTest`（2）、`ParadoxIncludedDirectoryIndexTest`（3）、`ParadoxInlineScriptIndexTest`（5）、`ParadoxLocalisationIndexTest`（2）、`ParadoxScriptedVariableIndexTest`（2）。上述索引测试设计精细（包含子类型、文件级定义、`name_field`、`skip_root_key`、`type_key_prefix`、参数化跳过、隐藏/排除目录等），几乎逐项验证了索引键生成、偏移记录与多游戏隔离。
- **跨类/跨包间接覆盖**：`ParadoxDynamicValueSearchTest`（4 `@Test`）与 `SnippetMatchTest` / `RelatedItemsTest` / `PresentableItemsTest` / `Issue*Test` 间接经过 `ParadoxMergedIndex` 中的 `DynamicValue` 切片；`ParadoxLocalisationNameConstrainedIndex`（`ModifierIndex` 忽略大小写与 `EventIndex` 回退）在 `Issue385Test`、`Issue458Test` 与 `RelatedItemsTest` 中被间接调用；`ParadoxDefinitionConstrainedIndex`（`TextColor`/`TextIcon`/`TextFormat`/`LocalisationIconResolvable`/`EconomicCategory`）在 `ParadoxLocalisationTextHtmlRendererTest` / `QuickDocRendererTest` 与 `Issue464Test` 等高阶渲染测试中仅被稀疏路径触发；`stubs/` 随所有 `StubIndex` 测试与解析测试运行。

#### 盲区、风险与补测建议

- **主要盲区**：
  1. **`ParadoxMergedIndex` 缺专项测试**：除了 `DynamicValue` 外，其余 10 个 `ParadoxMergedIndexTypes`（`Parameter`、`LocalisationParameter`、`ParameterWithReadAccess`、`ShaderEffect`、`MeshLocator`、`ScopeInferrableDefinition`、`EventInOnAction`、`EventInEvent`、`OnActionInEvent`）、跨语言采集（Localisation 与 CSV 表达式）、`useLazyIndex`（内联脚本文件与注入文件的 `VirtualFileGist` 路径）、增量前缀压缩序列化 `saveValue`/`readValue` 及 `ParadoxMergedIndexService.compressData` 均缺少直接断言。
  2. **受约束索引的约束谓词与回退逻辑**：`ParadoxDefinitionIndexConstraint`（5 个枚举项的 `test()` 条件、大小写与游戏类型限制）与 `ParadoxLocalisationIndexConstraint`（`Modifier` 大小写不敏感、`Event` 正则匹配与 `inferred = true` 回退机制）及对应 7 个 `ConstrainedIndex` 子类缺少直接索引数据校验。
  3. **`ChronicleIndexService` 与 `ChronicleIndexUtil.isExcludedDirectory`**：`processAllFileData` / `processAllFileDataWithKey` / `processElementsByKeys` 在空作用域、Dumb 模式、缺失索引异常抛出的分支，以及 `ChronicleIndexUtil.isExcludedDirectory` 的祖先排除递归逻辑缺直接单测。
  4. **`stubs/` 过滤边界与 `statistics/`**：`ParadoxScriptStubBuilder` / `ParadoxLocalisationStubBuilder` 对注入文件/大文件或特定文件组跳过逻辑未单独断言；`ChronicleIndexStatisticService` 属轻量并发计数器无单测。
- **后续补测路径**：
  1. **纯单测切口**：为 `ParadoxLocalisationIndexConstraint.test`（特别是 `Event` 正则边界）、`ParadoxDefinitionIndexConstraint.test`、`ChronicleIndexUtil.create*Key` 与 `ChronicleIndexStatisticService` 编写无平台夹具纯单测。
  2. **平台集成测试**：新增 `ParadoxMergedIndexTest`（重点验证至少 5–6 类核心 `ParadoxMergedIndexTypes`、内联脚本 `useLazyIndex` 与序列化压缩往返）与 `ParadoxConstrainedIndexTest`（校验受约束定义/本地化索引键与忽略大小写规则）。

---

### 3.6 `search/`（71 文件 | 11 `*SearchTest` 置于 `lang/index/` | 114 `@Test`）

#### 生产架构与规模

`search/` 是第 3 部分文件数量第二大子包（71 文件），严格按“对外入口 `Paradox*Search` + 扩展点执行器 `searchers/` + 范围过滤器 `scope/` + 查询抽象 `util/`”四层组织：

- **统一查询入口（17 文件）**：`CwtConfigSearch`、`CwtConfigSymbolSearch`、`ParadoxComplexEnumValueSearch`、`ParadoxDefineNamespaceSearch`、`ParadoxDefineVariableSearch`、`ParadoxDefinitionInjectionSearch`、`ParadoxDefinitionSearch`、`ParadoxDynamicValueSearch`、`ParadoxFilePathSearch`、`ParadoxInlineScriptUsageSearch`、`ParadoxLocalisationParameterSearch`、`ParadoxLocalisationSearch`、`ParadoxMeshLocatorSearch`、`ParadoxParameterSearch`、`ParadoxScriptedVariableSearch`、`ParadoxShaderEffectSearch`、`ParadoxTargetByTextSearch`。
- **基础搜索器与实现/用法搜索器（31 文件）**：18 个基础 `searchers/`（含 `ParadoxTargetFromSubstringTextSearcher`）、5 个 `implementations/`（支持 Go to Implementation：`Definition`、`DefineVariable`、`File`、`Localisation`、`ScriptedVariable`）、8 个 `usages/`（支持 Find Usages / Rename：`CwtConfigSymbol`、`CwtConfig`、`Definition`、`File`、`LocalisationParameter`、`Localisation`、`Parameter`、`ParadoxFilteredRequestResultProcessor`）。
- **自定义搜索作用域（13 文件）**：`ParadoxSearchScopeProvider`、`ParadoxSearchScope` 及 5 个游戏/模组/依赖作用域（`Game`、`Mod`、`GameWithDependencies`、`ModWithDependencies`、`ModAndGame`）、3 个条件装饰作用域（`WithConfig`、`WithFileExtensions`、`WithFilePath`）、`ParadoxSearchScopeType` / `Types` / `Extensions`。
- **查询包装器与选择器（10 文件）**：`ParadoxQuery`（`find`、`findFirst`、`findAll`、`onlyMostRelevant`、`ParadoxTransformingQuery`）、`ParadoxSearchSelector` 与 `ParadoxSelectors`（按优先级计算 `defaultValue`、`contextSensitive`、`preferFile`、`preferRootFile`、`preferLocale`、`distinctBy`、`filterBy`、`withConstraint`、`withSearchScopeType` 等）。

#### 直接与间接覆盖实况

- **已有测试（11 个 `*SearchTest` 类，114 `@Test`，当前放在 `src/test/kotlin/icu/windea/pls/lang/index/`）**：`CwtConfigSearchTest`（2）、`CwtConfigSymbolSearchTest`（4）、`ParadoxComplexEnumValueSearchTest`（25）、`ParadoxDefineNamespaceSearchTest`（4）、`ParadoxDefineVariableSearchTest`（6）、`ParadoxDefinitionInjectionSearchTest`（13）、`ParadoxDefinitionSearchTest`（38）、`ParadoxDynamicValueSearchTest`（4）、`ParadoxFilePathSearchTest`（10）、`ParadoxLocalisationSearchTest`（4）、`ParadoxScriptedVariableSearchTest`（4）。
- **跨包间接覆盖**：`refactoring/rename/`（7 个重命名测试）与 `ParadoxDefinitionService`、`ParadoxOverrideServiceTest`、`ParadoxTechnologyService`、`Issue458Test`、`RelatedItemsTest` 间接触发了 `Definition` / `Localisation` / `File` / `ScriptedVariable` 等部分 `usages/` 搜索器以及 `preferLocale`、`contextSensitive`、`withConstraint`、`withSearchScopeType` 等选择器。

#### 盲区、风险与补测建议

- **主要盲区**：
  1. **6 个专项搜索入口与搜索器（0 直接测试）**：`ParadoxInlineScriptUsageSearch`（注：`ParadoxInlineScriptIndexTest` 只直接测 `StubIndex`，未走 `ParadoxInlineScriptUsageSearch`）、`ParadoxLocalisationParameterSearch`、`ParadoxParameterSearch`（含 `findContext` / `readWriteAccess`）、`ParadoxMeshLocatorSearch`、`ParadoxShaderEffectSearch`、`ParadoxTargetByTextSearch`（及 `ParadoxTargetFromSubstringTextSearcher`）。
  2. **`implementations/`（5 类）与 `usages/`（8 类）**：Go to Implementation（在多文件/多模组覆写链中定位所有实现定义/本地化/变量/文件）无任何直接测试；`CwtConfigSymbolUsagesSearcher`、`CwtConfigUsagesSearcher`、`ParadoxLocalisationParameterUsagesSearcher`、`ParadoxParameterUsagesSearcher` 与 `ParadoxFilteredRequestResultProcessor` 缺专项用法查找验证。
  3. **`search/scope/`（13 文件）与 `ParadoxQuery` 高阶特性**：`ParadoxSearchScopeProvider` 根据 `Game` / `Mod` 设置生成搜索作用域、游戏与模组依赖目录合并边界（`ModWithDependenciesSearchScope`、`GameWithDependenciesSearchScope`）、`ParadoxWithConfigSearchScope` / `ParadoxWithFilePathSearchScope`、`ParadoxQuery.onlyMostRelevant` + `ParadoxSearchSelector.defaultValuePriority` 优先级回退、以及 `ParadoxWithSearchScopeTypeSelector` 均缺专项单测。
- **后续补测路径**：先在平台测试中补齐 6 个缺失的 `*SearchTest`（重点是 `ParadoxParameterSearch`、`ParadoxInlineScriptUsageSearch`、`ParadoxTargetByTextSearch`）以及 `ParadoxQuery` / `ParadoxSearchSelector` 多维度选择器组合测试；随后针对 `implementations/` 与 `usages/` 建立轻量 `ReferencesSearch` / `DefinitionsScopedSearch` 集成用例，并验证 `ParadoxSearchScope` 派生类包含关系。测试类可保留在 `lang/index/` 或在后续整理中统一迁归 `lang/search/`。

---

### 3.7 `select/`（4 文件 | 2 直接测试类 | 32 `@Test`）

#### 生产架构与规模

- `ParadoxSelectDsl`（声明 `selectScope { ... }` 及按成员/路径/属性/值/块/定义/名称字段查询流式 DSL）、`ParadoxSelectScope`、`ParadoxSelectScopeImpl`（支撑 `inline` 内联脚本展开、`conditional` 条件化块穿透、`-` 直接值段与 `*` 通配匹配）、`_extensions.kt`。

#### 直接与间接覆盖实况

- **直接测试（2 类 32 `@Test`）**：
  - `ParadoxSelectDslTest`（19 `@Test`）：系统覆盖简单/通配/忽略大小写路径查询、`walkDown`、`members`/`properties`/`values`、`asBlock`、`-` 直接值段、多路径集合及无效路径过滤。
  - `ParadoxSelectDslSemanticTest`（13 `@Test`）：系统覆盖 `nameElement`/`nameFieldElement`、内联脚本单层/多层/循环安全忽略/带扩展名跳过/缺失跳过/多用法互不干扰、条件化块（`conditional = true/false`）与真实配置组合。
- **间接覆盖**：几乎全仓所有涉及 PSI 树提取的测试（`Issue399Test`、`Issue458Test`、`Issue464Test`、`ParadoxDefinitionManagerTest`、`ParadoxMemberServiceTest`、`ParadoxTechnologyService`）均高频使用 `selectScope`。

#### 盲区、风险与补测建议

- **主要盲区**：仅剩余少数边缘 API，如参数化键/值在 `ofKey` / `queryBy` 中的行为、Localisation / CSV 容器在 `selectScope` 下的边缘重载与 `parentDefinition` 在跨文件内联场景中的边界。
- **后续补测路径**：当前覆盖率已属第 3 部分标杆级；后续仅需补充 `// region` 分组、拆解极少数混合多个无关路径检查的方法，并可按需补 2–3 个极端边界用例。

---

### 3.8 `injection/`（4 文件 | 0 直接测试类 | 0 `@Test`）

#### 生产架构与规模

- `ParadoxLanguageInjector`（`MultiHostInjector`，向 `ParadoxScriptString` 与 `ParadoxScriptNormalParameterArgument` 注入 `ParadoxScriptLanguage` 参数值片段或 `ParadoxLocalisationLanguage` 本地化富文本片段，并在宿主含 `PsiErrorElement` 时跳过）。
- `ParadoxLanguageInjectionService`（计算参数值注入与参数默认值注入区间、启发式过滤空白/操作符样式 `acceptParameterValueInjection`、判定带引号本地化富文本注入条件 `acceptLocalisationTextInjection`）。
- `ParadoxLanguageInjectionManager`（回溯顶层宿主文件/元素 `findTopHostFileOrThis`/`findTopHostElementOrThis`、读取切片 `getShreds`、从注入文件反查 `ParadoxParameterValueInjectionInfo`）。
- `ParadoxLanguageInjectionKeys`（宿主 PSI userData 键注册）。

#### 直接与间接覆盖实况

- **直接测试**：`0` 个。
- **间接覆盖**：
  - `Issue412Test`（3 `@Test`）通过 `ParadoxScriptSemanticHighlightingAnnotator` 的 `inject()...injectEnd()` 区间间接验证了带参数脚本调用与 `inline_script` 传参注入后的参数语义高亮。
  - `Issue418Test`（2 `@Test`）通过语义高亮间接验证了 `ParadoxLanguageInjectionService.acceptLocalisationTextInjection` 对含命令本地化文本与非富文本的注入分流。

#### 盲区、风险与已暴露缺陷

- **已定位实现缺陷（未曾被现有测试捕获）**：
  1. `ParadoxLanguageInjectionService.kt:72-75` 在 `applyParameterValueInjectionForArgumentValue` 中计算了去引号区间 `rangeInsideHost` 却仍将带引号的 `argumentValueRangeInsideHost` 传给 `ParadoxParameterValueInjectionInfo`。
  2. `ParadoxLanguageInjectionService.kt:144` 在 `applyLocalisationTextInjection` 中误用 `TextRange.from(1, text.length - 1)` 导致注入区间多包含末尾右引号 `"`。
- **其他盲区**：参数默认值（`ParadoxScriptNormalParameterArgument`）注入、`acceptParameterValueInjection` 拦截空白与分隔符（`=`、`!=`、`?=` 等）、参数值含转义引号导致多 shred 切片时的 `getParameterValueInjectionInfoFromInjectedFile` 匹配行为、`findTopHostElementOrThis` 多层嵌套注入回溯，以及 `ChronicleSettings` 注入开关关闭分支。
- **后续补测路径**：高优先级补建 `ParadoxLanguageInjectionServiceTest`（`BasePlatformTestCase` + `ChronicleTestScope`），直接断言 `resolveAllParameterValueInjectionInfo` 与 `resolveAllLocalisationTextInjectionInfo` 返回的 `rangeInsideHost` 精确字符切片（先修复上述两处缺陷后再锁定预期范围），并覆盖参数默认值、操作符过滤及开关禁用场景。

---

### 3.9 `match/`（18 文件 | 1 直接测试类 | 7 `@Test`）

#### 生产架构与规模

`match/` 是插件规则引擎匹配层的核心大脑：

- **规则匹配与候选仲裁**：`ParadoxConfigMatchService`（666 行，负责定义类型 `matchesType` / `matchesTypeFast` / 注入型类型匹配 `matchesTypeForInjection`、子类型结构递归匹配 `matchesSubtype` / `matchesPropertiesForSubtype` / `matchesValuesForSubtype` / `matchesAliasForSubtype`、复杂枚举多层路径与字面量匹配 `matchesComplexEnum`、CSV 行/列配置匹配与文件级候选缓存）、`ParadoxMatchCandidateService`（223 行，按优先级层级 `ExactMatch` -> `LazyBlockAwareMatch` -> `LazyScopeAwareMatch` -> `DirectMatch` -> `WildcardMatch` -> `LenientWildcardMatch` -> `PartialMatch` -> `FallbackMatch` + `ParameterizedMatch` 仲裁候选项，并执行上限阈值截断回退）。
- **表达式、模式与模板匹配**：`ParadoxExpressionMatchService`（分派 `ParadoxScriptExpressionMatcher`/`ParadoxCsvExpressionMatcher` 与优化器 `ParadoxScriptExpressionMatchOptimizer`、标记动态上下文、`matchesConstant`）、`ParadoxPatternMatchService`（基于 `ParadoxPatternMatcher` 与 `startIndex` 的通配匹配及映射过滤）、`ParadoxTemplateMatchService`（多片段模板匹配）。
- **上下文、结果与出现次数模型（13 文件）**：`CwtConfigMatchContexts`、`ParadoxExpressionMatchContext`、`ParadoxPatternMatchContext`、`ParadoxMatchCandidate`、`ParadoxMatchOccurrence` / `ParadoxMatchOccurrenceService`、`ParadoxMatchOptions` / `ParadoxMatchOptionsService`、`ParadoxMatchResult` / `ParadoxMatchResultService`、`ParadoxMatchFactory`、`ParadoxMatchResultFactory`、`_extensions.kt`。

#### 直接与间接覆盖实况

- **直接测试（1 类 7 `@Test`）**：`ParadoxTemplateMatchServiceTest`（7 `@Test`），覆盖定义引用片段、动态值片段、混合片段与无效单片段模板匹配。
- **跨包与 `issues/` 间接覆盖（较广但碎片化）**：
  - `ParadoxScriptExpressionMatcherMockConfigTest`（3 `@Test`，位于 `ep/match/`）：验证 `config == null` 兜底构造 mock 规则的模板/标签/命名格式匹配。
  - `SnippetMatchTest`（14 `@Test`）：覆盖定义与本地化片段匹配。
  - `Issue142Test`、`Issue284Test`、`Issue288Test`（专项验证 `ParadoxMatchCandidateService.process` 保留 `LazyBlockAwareMatch` 与 `ParadoxMatchOccurrenceService`）、`Issue374Test`、`Issue389Test`（专项验证 `matchesEnumNameForComplexEnum` 支持数字/布尔字面量）、`Issue430Test`、`Issue468Test`（专项验证 `ParadoxMatchResultFactory.forTemplate`）均对特定缺陷分支形成了有力回归防护。
  - `ParadoxDefinitionManagerTest` 与 `ParadoxDefinitionInjectionManagerTest` 间接经过 `ParadoxConfigMatchService.getMatchedTypeConfig` 与 `matchesSubtype`。

#### 盲区、风险与补测建议

- **主要盲区**：
  1. `ParadoxMatchCandidateService` 的完整仲裁优先级链与边界：同级多个 `LazyBlockAwareMatch` / `LazyScopeAwareMatch` 全部不通过时的首项回退、`maxMatchCandidateSize` / `maxProcessedMatchCandidateSize` 阈值溢出回退到 `wildcardAny`/`wildcardAnyProperty`、`collectOnlyPrioritizedCandidate` 多 `FallbackMatch` 择优均无直接单元测试。
  2. `ParadoxConfigMatchService` 的深层分支：`matchesSubtype` 中含 `alias` / `single_alias` / 嵌套块及基数校验；`matchesComplexEnum` 的 `startFromRoot`、同级多属性约束、嵌套块条件；`matchesTypeFast` 中 `startsWith` + `typeKeyRegex` + `typeKeyFilter` + `skipRootKey`（多级列表与通配符）+ `typeKeyPrefix` 组合。
  3. `ParadoxPatternMatchService`（`startIndex > 0` 前缀严格区分大小写 vs 后续 `ignoreCase`、`find`/`filter`）与 `ParadoxExpressionMatchService.matchesConstant`（含 `UnionValue` 递归展开）。
  4. `ParadoxMatchOptionsService` 选项组合（`lenient`、`forExpression`、`forDeclarationRoot`、`skipBlock` 等）。
- **后续补测路径**：
  1. **纯单元测试切口**：`ParadoxMatchOptionsService`、`ParadoxMatchResultService`、`ParadoxMatchCandidateService.process` / `collectOnlyPrioritizedCandidate` 可使用轻量 mock `CwtMemberConfig` 构造纯单元测试矩阵，低成本锁定仲裁优先级顺序与阈值截断。
  2. **平台集成测试**：新增 `ParadoxConfigMatchServiceTest` 与 `ParadoxPatternMatchServiceTest`，集中补齐 `skip_root_key` 列表/通配符、子类型嵌套别名、复杂枚举同级属性约束与 `startIndex` 模式匹配。

---

### 3.10 `overrides/`（2 文件 | 1 直接测试类 | 25 `@Test`）

#### 生产架构与规模

- `ParadoxOverrideService`（198 行）：依据 `ParadoxOverrideStrategyProvider` 解析目标或查询参数的覆写策略（`FIOS` / `LIOS` / `DUPL` / `ORDERED`），计算根目录在上下文中的加载顺序 `getOrderInContext`，检测文件、全局封装变量、定义、定值变量的覆写结果，并校验覆写合法性 `isOverrideCorrect`。
- `ParadoxOverrideComparator`（74 行）：按“同路径按加载顺序逆序（后加载优先）-> 不同路径按覆写策略（`FIOS`/`ORDERED` 字典升序，`LIOS`/`DUPL` 字典逆序）”对查询结果排序。

#### 直接与间接覆盖实况

- **直接测试（1 类 25 `@Test`）**：`ParadoxOverrideServiceTest`（25 `@Test`）全面验证了 `getOrderInContext`（游戏目录/多依赖模组/自身模组/未知路径）、`getOverrideStrategy`（6 种目标与 4 种搜索参数）、4 类 `getOverrideResultFor*` 以及基础 `isOverrideCorrect`。
- **间接覆盖**：`ParadoxDefinitionSearchTest`、`RelatedItemsTest`、`PresentableItemsTest` 与 `lang/inspections/overrides/` 测试类（6 个覆写检查测试）间接经过了 `ParadoxOverrideComparator` 与 `isOverrideCorrect`。

#### 盲区、风险与补测建议

- **主要盲区**：
  1. `ParadoxOverrideService.isOverrideCorrect` 对 **`DUPL` 策略**（对比 `ParadoxRootInfo.Game` 原版文件同路径）及 **`FIOS`/`LIOS` 跨不同根目录**（`isSameRootDirectory` 返回 `false`）尚未在 `ParadoxOverrideServiceTest` 中直接测试。
  2. `ParadoxOverrideComparator` 缺少直接单元测试，包括 `file1 == file2`、`fileInfo == null` 回退、同路径不同根优先级逆序、以及 `FIOS`/`LIOS`/`DUPL`/`ORDERED` 四种策略对不同相对路径排序方向的直接断言。
- **后续补测路径**：在 `ParadoxOverrideServiceTest` 中补充 `DUPL`（构造 `ParadoxRootInfo.Game` vs `Mod` 文件夹具）与跨根 `FIOS`/`LIOS` 校验用例，并新建轻量 `ParadoxOverrideComparatorTest`（可通过注入 `fileInfo` 或轻量 `BasePlatformTestCase` 覆盖全部排序分支）。

---

### 3.11 `psi/`（36 文件 | 1 直接测试类 | 2 `@Test`）

#### 生产架构与规模

- **核心 PSI 服务与扩展（12 文件）**：`ParadoxPsiService`（371 行，注释提取 + 脚本变量/触发器/效果/内联脚本/本地化内联改写 + 引入局部/全局封装变量 + 定义就地重命名检验与执行 + 表达式元素重命名处理）、`ParadoxPsiFileService`（252 行，各语言按偏移/标志位查找 PSI 节点）、`ParadoxPsiMatchService`（315 行，带 Kotlin Contract 的语义类型判定）、`ParadoxPsiPresentationService`（200 行，带 Contract 的展示名提取）、`ParadoxPsiExtensions`（283 行，值解析 `booleanValue`/`numberValue`/`intValue`/`floatValue`/`stringValue`/`colorValue`/`evaluateValue` 与 `members()`/`properties()`/`values()`/`resolved()`）、`ParadoxPsiTreeChangePreprocessor`（58 行，按文件扩展/路径模式精准递增 `ChronicleModificationTrackers`）、`ParadoxPsiElementVisitor`、`ParadoxPsiFileMatchService`。
- **描述与展示提供者（6 文件）**：`CwtConfigElementDescriptionProvider`/`Service`、`CwtConfigElementPresentationService`、`ParadoxElementDescriptionProvider`/`Service`、`ParadoxElementPresentationService`。
- **抽象/标记接口与 Stub（5 文件）**：`ParadoxDefinitionElement`、`ParadoxExpressionElement`、`ParadoxExternalReferenceElement`、`ParadoxFile`、`ParadoxLanguageInjectionHost`、`ParadoxScriptedVariableReference`、`ParadoxSnippetElement`、`stubs/ParadoxLocaleAwareStub`、`stubs/ParadoxStub`。
- **虚拟轻元素 `psi/light/`（13 文件）**：`CwtConfigLightElementBase`、`CwtConfigSymbolLightElement`、`CwtMemberConfigLightElement`、`ParadoxLightElementBase` 及 9 类语义轻元素（复杂枚举值、定义片段、本地化片段、动态值、本地化参数、网格定位器、修正、脚本参数、着色器效果）。

#### 直接与间接覆盖实况

- **直接测试（1 类 2 `@Test`）**：仅 `ParadoxPsiServiceTest`（2 `@Test`，且均含多段 `run {}`），只覆盖了 `getOwnedComments` 与 `getLineCommentText`。
- **跨包间接覆盖**：
  - `lang/refactoring/rename/`（7 类 16 `@Test`）通过 `myFixture.renameElementAtCaretUsingHandler` 间接经过了 `ParadoxPsiService.renameDefinition`、`handleExpressionElementRename` 与若干 `psi/light/` 的 `setName`/`equals`/`isEquivalentTo`。
  - `Issue385Test`、`Issue387Test`、`Issue389Test`、`Issue451Test`、`SnippetMatchTest` 间接校验了部分轻元素的 `name` 与类型；`ParadoxSelectDslSemanticTest` 与 `ParadoxDefinitionManagerTest` 经过了 `ParadoxPsiExtensions.members()` / `properties()` / `values()` / `resolved()`。

#### 盲区、风险与补测建议

- **主要盲区**：
  1. `ParadoxPsiService` 中 5 个内联重构方法（`inlineScriptedVariable`、`inlineScriptedTrigger` 含 `= no` 转 `NOT = { ... }` 与 `optimize_memory` 删除、`inlineScriptedEffect` 含 `= no` 删除整条、`inlineInlineScript`、`inlineLocalisation`）与 2 个引入方法（`introduceLocalScriptedVariable`、`introduceGlobalScriptedVariable`）在单元测试中基本空白。
  2. `ParadoxPsiFileService` 各项按位选项（`BY_NAME`、`BY_TYPE_KEY`、`BY_EXPRESSION`、`BY_REFERENCE`）与跨语言查找。
  3. `ParadoxPsiExtensions` 中的数值/颜色/内联数学求值解析扩展、`ParadoxPsiTreeChangePreprocessor` 按 Ant 路径模式触发增量 `ModificationTracker`、以及 `ParadoxPsiMatchService` / `ParadoxPsiPresentationService` / `ElementDescriptionProvider` / `ElementPresentationService` 全量行为。
- **后续补测路径**：先拆分 `ParadoxPsiServiceTest` 中的一对多 `run {}` 方法，并补齐 `ParadoxPsiService` 的内联/引入/重命名行为测试（`BasePlatformTestCase`）；随后按需新增 `ParadoxPsiFileServiceTest` 与 `ParadoxPsiTreeChangePreprocessorTest`（通过文档修改断言 `ChronicleModificationTrackers` 计数递增与路径匹配隔离）。

---

### 3.12 `references/`（38 文件 | 0 直接测试类 | 0 `@Test`）

#### 生产架构与规模

- **公共抽象（5 文件）**：`CwtConfigBasedPsiReference`、`CwtConfigBasedPsiPolyVariantReference`、`ParadoxComplexEnumValuePsiReference`、`ParadoxConstrainedPsiReference`、`ParadoxScriptedVariablePsiReference`。
- **分语言 PSI 引用提供者与实现（33 文件）**：
  - `script/`（14 文件）：`ParadoxScriptPsiReferenceContributor`、5 个 Provider 与 8 个 Reference（脚本参数、条件参数、表达式、事件命名空间、类型键前缀、定义注入模式、定义注入目标、标签感知接口）。
  - `localisation/`（11 文件）：`ParadoxLocalisationPsiReferenceContributor`、2 个 Provider 与 8 个 Reference（本地化表达式、颜色、图标、语言环境、参数、文本颜色、文本格式、文本图标、通用本地化引用）。
  - `csv/`（3 文件）：`ParadoxCsvPsiReferenceContributor` / `Provider` / `Reference`。
  - `cwt/`（3 文件）：`CwtConfigPsiReferenceContributor` / `Provider` / `Reference`。
  - `paths/`（2 文件）：`ParadoxPathReferenceProvider`、`ParadoxPathReference`（驱动特殊路径/图标等链接跳转）。

#### 直接与间接覆盖实况

- **直接测试**：`0` 个测试类、`0` 个 `@Test`。
- **间接覆盖**：
  - `Issue374Test`、`Issue383Test`、`Issue385Test`、`Issue387Test`、`Issue389Test`、`Issue451Test`、`SnippetMatchTest` 通过 `myFixture.findReferenceAtCaret()` 检验了脚本表达式、复杂枚举（`Read`/`Write`）、脚本参数、本地化参数及命令内层复合引用的 `resolve()` 与引用类类型。
  - `lang/refactoring/rename/` 间接经过了部分 `handleElementRename` 与 `isReferenceTo`（`ParadoxScriptPropertyKey` 兼容）。

#### 盲区、风险与补测建议

- **主要盲区**：
  1. `csv/`（`ParadoxCsvExpressionPsiReference`）、`cwt/`（`CwtConfigSymbolPsiReference` 的 `resolve()`/`isReferenceTo()`/`handleElementRename()`）与 `paths/`（`ParadoxPathReference`）几乎完全未在测试中被直接解析或验证 `getUnresolvedMessagePattern()`。
  2. `script/` 中的 `ParadoxEventNamespacePsiReference`、`ParadoxScriptTypeKeyPrefixPsiReference`、`ParadoxDefinitionInjectionModePsiReference`、`ParadoxDefinitionInjectionTargetPsiReference`、`ParadoxScriptConditionParameterPsiReference`（尤其跨文件条件化块参数定位）以及 `ParadoxConstrainedPsiReference.canResolveFor` 过滤逻辑无直接测试。
  3. `localisation/` 中的 `ParadoxLocalisationTextColorPsiReference`、`ParadoxLocalisationTextFormatPsiReference`、`ParadoxLocalisationTextIconPsiReference`、`ParadoxLocalisationIconPsiReference`、`ParadoxLocalisationLocalePsiReference`、`ParadoxLocalisationConceptPsiReference` 的直接引用解析与 `multiResolve` 行为无专项断言。
- **后续补测路径**：在 `lang/references/` 下按语言与特征分批建立轻量 `BasePlatformTestCase` 集成测试（`ParadoxScriptPsiReferenceTest`、`ParadoxLocalisationPsiReferenceTest`、`ParadoxCsvAndCwtPsiReferenceTest`），用 `findReferenceAtCaret()` 集中断言 `resolve()`、`multiResolve()`、`isReferenceTo()`、`rangeInElement`（含引号偏移边界）及 `handleElementRename()`。

---

### 3.13 `resolve/`（126 文件 | 15 直接测试类含 1 抽象基类 | 221 `@Test`）

`resolve/` 是整个 `lang` 模块体量最大、语义密度最高的子包（126 个生产文件），内部清晰划分为 **复杂表达式子系统（92 文件）** 与 **语义上下文及领域解析服务（34 文件）** 两大板块：

#### 板块 A：`resolve/complexExpression/`（92 文件 | 13 测试类含 1 基类 | 158 `@Test`）

- **生产架构**：12 种强类型复杂表达式（`ScopeField`、`ValueField`、`VariableField`、`Command`、`DynamicValue`、`ScriptValueReference`、`DefineReference`、`ArrayDefineReference`、`Tags`、`DatabaseObject`、`NameFormat`、`Template`）及其统一接口 `ParadoxComplexExpression`、`ParadoxComplexExpressionBase`、`ParadoxLinkedExpression`、`attributes/`（2 文件，节点级 `DYNAMIC_DATA_INVOLVED` 与 `LENIENT_DYNAMIC_DATA_INVOLVED` 属性评估）、`dsl/`（3 文件，测试辅助 DSL 构建器/检查器/渲染器）、`util/`（4 文件，错误码与错误工厂 `ParadoxComplexExpressionErrors`、校验器作用域、递归访问器）与 `nodes/`（67 个精细 AST 节点类）。
- **直接测试（12 具体类，158 `@Test`）**：全部 12 种具体复杂表达式均拥有独立测试类，以自定义 DSL 精确验证节点层级、节点类型与精确起止偏移（含正常链路、参数化、动态节点、错误节点及 `incomplete` 补全模式）：
  - `ParadoxArrayDefineReferenceExpressionTest`（11）、`ParadoxCommandExpressionTest`（18）、`ParadoxDatabaseObjectExpressionTest`（4）、`ParadoxDefineReferenceExpressionTest`（6）、`ParadoxDynamicValueExpressionTest`（6）、`ParadoxNameFormatExpressionTest`（26）、`ParadoxScopeFieldExpressionTest`（18）、`ParadoxScriptValueReferenceExpressionTest`（6）、`ParadoxTagsExpressionTest`（13）、`ParadoxTemplateExpressionTest`（17）、`ParadoxValueFieldExpressionTest`（24）、`ParadoxVariableFieldExpressionTest`（9）。
- **跨包间接覆盖**：`ParadoxLiteralNodeQuotePatternTest`（7 `@Test`）测试了引号节点模式；`Issue387Test`（命令节点引用解析）、`Issue430Test`（模板表达式）与 `lang/inspections/script/complexExpression/`（虽然目前无 `IncorrectValueFieldExpressionInspectionTest` 等专门单测，仅由 `Issue430Test`/`Issue468Test` 间接触发）经过部分运行时校验。
- **盲区与风险**：
  1. **错误收集与引用暴露未在 `complexExpression/` 直接验证**：`getErrors(element)`、`getAllErrors(element)` 与 `getAllReferences(element)` 在 12 个表达式测试类中命中数为 `0`（仅测试了 AST 节点切分，未直接断言错误代码与 `PsiReference` 列表）。
  2. **`ParadoxComplexExpressionAttributesEvaluator` 零直接测试**：`isDynamicDataInvolved` 与 `isLenientDynamicDataInvolved`（判定末位单个动态数据链接节点）无直接测试。
  3. **`ParadoxComplexExpression.resolve(element, configGroup)` 与 `resolveByConfig(...)` 统一分派入口**无直接测试。
- **补测建议**：在现有 `complexExpression/` 测试体系中补充 `ParadoxComplexExpressionAttributesEvaluatorTest`（纯内存节点树测试，无需复杂外部夹具），并在各类表达式测试中增补少量 `getErrors` / `getAllReferences` 断言；同时清理 `ParadoxTemplateExpressionTest` 的 `dumpOnly` 仅打印测试用例并收拢 `// region` 分组。

#### 板块 B：`resolve/` 根包（30 文件）与 `resolve/util/`（4 文件）（合计 34 文件 | 2 测试类 | 63 `@Test`）

- **生产架构**：
  - 上下文与核心解析总线：`CwtConfigContext`（225 行）、`CwtDeclarationConfigContext`（107 行）、`ParadoxConfigService`（477 行，驱动 `getConfigContext`、`getConfigs`、扁平化打平 `flattenConfigsForConfigContext`、规则覆盖与双层缓存）、`ParadoxExpressionService`（454 行，统一文本/范围/参数偏移提取及 Script/Localisation/CSV 表达式解析、多解析、补全、注解与引用创建）、`ParadoxExtendedConfigService`、`ParadoxMemberService`（177 行，成员路径/类型键/根键/前缀提取）。
  - 领域语义解析服务（24 文件）：`ParadoxDefinitionService`（279 行）、`ParadoxDefinitionInjectionService`（99 行）、`ParadoxInlineScriptService`（173 行）、`ParadoxInlineService`、`ParadoxParameterService`（243 行）、`ParadoxParameterContextService`、`ParadoxModifierService`（209 行）、`ParadoxModifierCategoryService`、`ParadoxLocalisationService`、`ParadoxLocalisationIconService`、`ParadoxLocalisationParameterService`、`ParadoxLocationService`（231 行）/`ParadoxLocationResolveResult`、`ParadoxImageService`（176 行）、`ParadoxDefineService`、`ParadoxComplexEnumValueService`、`ParadoxEconomicCategoryService`（146 行）、`ParadoxEventService`（107 行）、`ParadoxTechnologyService`（89 行）、`ParadoxSnippetService`、`ParadoxSyntaxService`（187 行，运算符合法性与比较语义检查）、`CwtConfigSymbolService`（207 行）、`ReferenceLinkService`（43 行）、`_accessors.kt`。
  - 工厂与读写访问工具 `resolve/util/`（4 文件）：`ParadoxExpressionSupportFactory`（313 行）、`ParadoxModifierSupportFactory`（286 行）、`ParadoxParameterSupportFactory`（483 行）、`ParadoxReadWriteAccessFactory`。
- **直接测试（2 类 63 `@Test`）**：
  - `ParadoxMemberServiceTest`（52 `@Test`）：系统且高密度地覆盖了 `getPath`、`getRootKeys`、`getKeyPrefix`、`getTypeKey` 等路径与前缀算法（含参数化、`maxDepth`、`limit`、`-` 直接值与注入根键）。
  - `ParadoxImageServiceTest`（11 `@Test`）：覆盖图片文件判断、PNG/DDS/TGA `resolveByFile`、`ImageFrameInfo` 与 3 种渲染失败策略（`AcceptBroken`/`RemoveImage`/`Placeholder`）。
- **跨包与 `issues/` 间接覆盖**：
  - `lang/util/` 中的 `ParadoxDefinitionManagerTest`（24）、`ParadoxDefinitionCacheTest`（16）、`ParadoxDefinitionInjectionManagerTest`（11）、`ParadoxExpressionManagerTest`（34）、`ParadoxParameterContextManagerTest`（1）以及 `lang/manipulation/ParadoxConfigExpansionServiceTest`（7）高频穿透并验证了 `ParadoxDefinitionService`、`ParadoxDefinitionInjectionService`、`ParadoxExpressionService` 与 `ParadoxConfigService` 的核心逻辑。
  - `Issue324Test`、`Issue383Test`、`Issue385Test`、`Issue412Test`、`Issue429Test`、`Issue458Test`、`Issue464Test`、`MarkdownCodeFenceInjectedFileProcessorTest` 针对性地验证了 `ParadoxConfigService.getConfigsForConfigContext`（动态缓存隔离）、`ParadoxDefinitionService` 懒加载子类型派生属性、`ParadoxLocationService.resolve`、`ParadoxModifierService` 大小写忽略及 `ParadoxParameterSupportFactory.resolveParameterForDefinition` 对定义注入名称的处理。
- **主要盲区与高风险点**：
  1. **`ParadoxConfigService` 与 `ParadoxExpressionService` 缺独立边界单元测试**：`ParadoxConfigService` 的递归守卫（`withRecursionGuard`）、`dynamic` 上下文缓存失效、`-` 与 `Any`/`WildcardAny` 回退（`#386`）、以及 `ParadoxExpressionService.getExpressionRangeInExpression` / `getExpressionRangeInElement` / `getParameterRangesInExpression` 的边界计算均无专项单测。
  2. **高业务复杂度领域服务缺乏专项验证**：`ParadoxEconomicCategoryService`（146 行，Stellaris 经济分类派生修正笛卡尔积与父图标标志）、`ParadoxTechnologyService`（89 行，前置/后续科技依赖检索）、`ParadoxEventService`（事件命名空间与多类型推断）、`ParadoxSyntaxService`（比较运算符、数值可表征性与安全赋值检查）、`CwtConfigSymbolService`（CWT 符号扫描与读写识别）、`ParadoxInlineScriptService`（LighterAST 与 PSI 双向表达式提取、递归内联安全）、`ParadoxLocalisationIconService` 与 `ReferenceLinkService`（43 行，链接前缀分派与默认错误信息）均无直接单元测试。
  3. **`resolve/util/` 四个大工厂类（1,117 行代码）**仅 `ParadoxParameterSupportFactory.resolveParameterForDefinition` 在 `Issue429Test` 获回归验证，其余大量复杂路径（`ParadoxExpressionSupportFactory`、`ParadoxModifierSupportFactory`、`ParadoxReadWriteAccessFactory`）缺专项覆盖。
- **后续补测路径**：
  1. **轻量/纯逻辑切口**：先在 `BasePlatformTestCase` 中为 `ParadoxExpressionService`（范围偏移与参数区间计算）、`ParadoxSyntaxService`（文法/语义运算符校验）、`ReferenceLinkService` 与 `ParadoxReadWriteAccessFactory` 建立轻量测试。
  2. **领域核心测试**：分批补建 `ParadoxConfigServiceTest`（重点测 `dynamic` 缓存、递归截断、`lenient` / `forExpression` 回退）、`ParadoxInlineScriptServiceTest`、`ParadoxEconomicCategoryServiceTest` 与 `ParadoxTechnologyServiceTest`。

---

### 3.14 `scope/`（3 文件 | 2 直接测试类 | 50 `@Test`）

#### 生产架构与规模

- `ParadoxScopeMatchService`（182 行）：作用域与作用域组匹配引擎，兼容通配符（`any` / `?`）、别名、继承树双向并集匹配与 `promotions` 提升匹配。
- `ParadoxScopeMergeService`（120 行）：作用域与作用域上下文合并引擎，支持通配符收敛、多级父作用域最小公共父级提升、`orUnknown` 填充与 `this`/`root`/`from*`/`prev*` 键逐项合并。
- `ParadoxScopeService`（621 行）：作用域上下文求值核心，覆盖定义支持的作用域、定义自身与多 EP 冲突合并推断作用域上下文、成员属性/值（`ScopeField` / `replace_scopes` / `push_scope` / `overriddenScopeContext`）、动态值作用域上下文、以及面向复杂表达式节点（系统作用域、静态/动态/参数化作用域与本地化命令节点）的链式求值。

#### 直接与间接覆盖实况

- **直接测试（2 类 50 `@Test`）**：
  - `ParadoxScopeMatchServiceTest`（32 `@Test`）：以高覆盖密度系统测试了 `matchesScopeId`、`matchesScope`（`ParadoxScope` / `ParadoxScopeContext` / `Set<String>`）与 `matchesScopeGroup`，涵盖通配、大小写敏感、别名、单/多级父子、循环父关系、`promotions` 及跨游戏类型（Stellaris vs Vic3）隔离。
  - `ParadoxScopeMergeServiceTest`（18 `@Test`）：系统覆盖了 `mergeScopeId`、`mergeScope`、`mergeScopeContextMap`、`mergeScopeContext` 在同类场景及 `orUnknown`、`prevStack` 丢弃行为上的边界。
- **间接覆盖**：`ParadoxScopeService` 为 `0` 直接测试，仅在 `ChronicleAnnotatedSnapshotTest`（通过 `ParadoxAnnotatedDataFactory.createScopeContext`）、`Issue383Test`（校验 `complex_trigger_modifier` 内部作用域）及 `lang/inspections/script/scope/` 运行时被间接调用（注意第 2 部分测试中 `inspections/script/scope/` 目前也尚无专项测试类）。

#### 盲区、风险与补测建议

- **主要盲区**：`ParadoxScopeService`（621 行）的全部关键路径均无直接单测，包括：
  1. `getInferredScopeContext` 多 EP 合并与 `hasConflict == true` 直接中止返回 `null`。
  2. `evaluateScopeContextFromMember` 中 `ScopeField` 键表达式解析、`replace_scopes` 优先于 `parentScopeContext`、内联前 vs 内联后 `push_scope` 回退优先级。
  3. `evaluateScopeContextForNode` 对 `ParadoxParameterizedScopeNode`（基于 `extendedParameters` 推断 `scope[...]` 与 `push_scope`）、`ParadoxDynamicScopeNode`（`ScopeField` 嵌套如 `hidden:event_target:...` 与 `DynamicValue` 链接作用域传递）、`ParadoxSystemScopeAwareLinkNode`（`This`/`Root`/`Prev*`/`From*`）及 `ParadoxErrorScopeNode` 的求值。
  4. `evaluateSupportedScopesForNode` 与 `isScopeContextSupportedForMember`（定义级 `supportScope` / `indirect`、根配置 `alias_keys_field` 与祖先别名链判定）。
- **后续补测路径**：高优先级新建 `ParadoxScopeServiceTest`（`BasePlatformTestCase` + `ChronicleTestScope`），复用 `features/scope/.config` 或轻量内联规则，重点断言成员 `replace_scopes`/`push_scope`、参数化节点推断、`event_target:` 动态作用域传递、系统作用域链回溯及多推断冲突中止逻辑。

---

## 4. 既有测试结构规范审计（48 个直接测试文件）

对照现行 [testing.md](../guidelines/testing.md) 及第 1 阶段核校口径（仅在测试类对应明确具名类/接口/对象时标 `@see`；仅在需要文件/根注入或配置分组初始化时按需混入 `ChronicleTestScope`；纯单测矩阵优先 `@RunWith(Parameterized::class)`，重夹具平台矩阵采用延迟失败收集器），对目标包内 48 个测试文件的审计结果如下：

1. **`@see` 标注合规定位**：全部 48 个直接测试文件均已标注 `@see`，且目标均为明确的服务、管理器或复杂表达式类，无 `@see *.kt` 误写警告风险。
2. **`ChronicleTestScope` 按需混入情况**：`index/`（22 类）、`match/`（1 类）、`overrides/`（1 类）、`psi/`（1 类）、`resolve/`（15 类含 `ParadoxComplexExpressionTest` 基类）、`scope/`（2 类）、`select/`（2 类）均正确混入了 `ChronicleTestScope`；`analysis/` 中 4 个类未混入且无需规则分组与文件注入，符合“按需混入”规范。
3. **测试粒度（一对一 / 多对一）与拆分建议**：
   - `ParadoxPsiServiceTest`（全部 2 个方法共 5 个 `run {}` 块）需拆分为 5 个独立 `@Test`。
   - `ParadoxScriptedVariableSearchTest.test_Local_withOverride` 应移除已注释掉的死 `run {}` 代码（或移为独立记录），并将剩余两个 `run {}` 拆为 `test_Local_findFirst` 与 `test_Local_findAll`。
   - `ParadoxIncludedDirectoryIndexTest.testEdge_ExcludedTopDirectory` 中仅含 1 处辅助作用域 `run {}`（用于注入父目录元信息），无多测试点混杂，可保留或抽为辅助函数。
   - `ParadoxSelectDslTest` 与 `ParadoxSelectDslSemanticTest` 中部分聚合多个无关场景的方法（如 `nameElement_and_nameFieldElement_variants`、`queryBy_usePattern_and_emptyPath`、`inline_simple`）可在后续顺手拆细并补全 `// region ... // endregion`。
   - `ParadoxAnalysisServiceTest.isIgnoredFile_*` 与 `ParadoxGameManagerTest.compareGameVersion` 每个方法包含 10–17 条同类输入断言，未来若改为 `@RunWith(Parameterized::class)` + `@RunWith(Enclosed::class)`（同时修复内嵌 `PerGameType` 脱钩问题），可使每组参数在测试运行器中独立报告。
4. **`// region` 分组与输出清理**：`analysis/`（4 类）、`select/`（2 类）、`resolve/ParadoxImageServiceTest` 与 `resolve/complexExpression/`（11 个具体类）尚未统一补全 `// region ... // endregion`；`ParadoxComplexExpressionTest` 子类普遍存在的 `renderAndPrintln()` 建议在后续重构中按需精简或静默，避免 CI 日志冗余。
5. **受限本地环境测试与临时目录卫生**：`ParadoxAnalysisServiceTest.PerGameType` 与 `ParadoxGameManagerTest.PerGameType` 应统一迁移至 `ChronicleAssume.includeLocalEnv()`，修复 `ParadoxGameManagerTest.kt:71` 的 `rootPath.isRegularFile()` 逻辑笔误，并在外层添加 `@RunWith(Enclosed::class)`；`ParadoxImageServiceTest` 应补充 `@After` 清理 `build/tmp/paradox-image-service-test`。

---

## 5. 供后续版本参考的分层补测路线建议

结合生产架构风险、现有间接覆盖缓冲厚度与测试改造成本，建议在后续版本（如 `v3.1.2+` 或 `v3.2.0`）按以下四级梯度有序推进第 3 部分补测与规范治理：

### 5.1 P0：缺陷止血与测试隐患修复

| 目标对象 | 缺陷 / 隐患事实 | 建议行动 | 推荐测试形态 |
|---|---|---|---|
| `ParadoxLanguageInjectionService`（`:72-75` 与 `:144`） | 参数值注入传入未去引号的 `argumentValueRangeInsideHost`；本地化文本注入误用 `TextRange.from(1, text.length - 1)` 多含末尾引号。 | 核对两处区间语义并修复后，新建 `ParadoxLanguageInjectionServiceTest` 断言精准 `rangeInsideHost`、参数默认值注入与操作符过滤。 | `BasePlatformTestCase` + `ChronicleTestScope` |
| `ParadoxGameManagerTest`（`:71`）与 `ParadoxAnalysisServiceTest` | `rootPath.isRegularFile()` 误写导致恒跳过；外层缺少 `@RunWith(Enclosed::class)` 使 `PerGameType` 脱钩；未使用 `ChronicleAssume.includeLocalEnv()`；纯路径测试误继承平台夹具。 | 拆出纯单测基类，修复 `branchPath.isRegularFile()` 笔误，统一接入 `@RunWith(Enclosed::class)` 与 `ChronicleAssume.includeLocalEnv()`。 | 纯单测（JUnit4 `Parameterized` + `Enclosed`） |

### 5.2 P1：高核心耦合且缺乏直接保障的引擎级盲区

1. **`ParadoxScopeServiceTest`（`scope/`）**：补齐 `getInferredScopeContext` 冲突中止、成员 `replace_scopes`/`push_scope`、参数化作用域节点与 `event_target:` 动态作用域链求值。
2. **`ParadoxConfigServiceTest` 与 `ParadoxExpressionServiceTest`（`resolve/`）**：补齐 `ParadoxConfigService` 动态上下文缓存、递归截断、`Any`/`WildcardAny` 回退，以及 `ParadoxExpressionService` 偏移/参数范围提取。
3. **`ParadoxConfigMatchServiceTest` & `ParadoxMatchCandidateServiceTest`（`match/`）**：纯逻辑层面校验 `ParadoxMatchCandidateService` 优先级仲裁与阈值截断（可纯单测）；平台层面补齐 `skip_root_key` 组合、子类型嵌套 `alias`/`single_alias`、复杂枚举约束与 `ParadoxPatternMatchService`（`startIndex`）。
4. **`ParadoxMergedIndexTest` & `ParadoxConstrainedIndexTest`（`index/`）**：补齐 `ParadoxMergedIndex` 其余关键索引切片（`Parameter`、`LocalisationParameter`、`ShaderEffect`/`MeshLocator`、事件联动）、内联脚本 `useLazyIndex`、`saveValue`/`readValue` 压缩序列化与 7 个受约束索引的谓词/回退边界。
5. **`codeInsight/completion/` 核心补全基线**：优先建立 `ParadoxScriptCompletionTest` 与 `ParadoxComplexExpressionCompletionTest`（`BasePlatformTestCase` + `myFixture.complete(CompletionType.BASIC)`），保障键/值基数过滤、作用域匹配、链式表达式补全及引号/等号 `InsertHandler`。

### 5.3 P2：零测试空白子系统与专项搜索/引用补全

1. **补齐 `codeInsight/completion/` 其余语言**：新增 `ParadoxLocalisationCompletionTest`、`ParadoxCsvCompletionTest` 与 `CwtCompletionTest`，覆盖富文本触发符、CSV 列与 CWT Schema 补全。
2. **补齐 `references/` 专项解析测试**：按语言建立 `ParadoxScriptPsiReferenceTest`、`ParadoxLocalisationPsiReferenceTest`、`ParadoxCsvAndCwtPsiReferenceTest`（含 `ParadoxPathReference`），校验 `resolve`、`multiResolve`、`isReferenceTo` 与 `handleElementRename`。
3. **补齐 `search/` 缺测入口与行为查找**：补充 6 个缺测的 `*SearchTest`（`ParadoxParameterSearch`、`ParadoxInlineScriptUsageSearch`、`ParadoxLocalisationParameterSearch`、`ParadoxTargetByTextSearch`、`ParadoxMeshLocatorSearch`、`ParadoxShaderEffectSearch`），并针对 `implementations/`、`usages/` 与 `search/scope/` 建立轻量集成测试及 `ParadoxQuery.onlyMostRelevant` 单元测试。
4. **补齐 `type/`、`data/`、`psi/` 与 `overrides/` 剩余缺口**：新增 `ParadoxTypeServiceTest`、`CwtTypeServiceTest`、`ParadoxScriptDataResolverTest`、`ParadoxPsiService` 内联/引入测试、`ParadoxPsiFileServiceTest`、`ParadoxPsiTreeChangePreprocessorTest` 与 `ParadoxOverrideComparatorTest`（及 `DUPL`/跨根 `isOverrideCorrect`）。
5. **补齐 `resolve/` 领域服务与 `complexExpression/` 错误/引用断言**：为 `ParadoxEconomicCategoryService`、`ParadoxTechnologyService`、`ParadoxSyntaxService`、`ParadoxInlineScriptService`、`ReferenceLinkService`、`ParadoxComplexExpressionAttributesEvaluator` 与复杂表达式 `getErrors`/`getAllReferences` 补充定向测试用例。

### 5.4 P3：既有测试纯化与结构规范收口

1. **纯单元测试化与矩阵标准化**：将 `ParadoxAnalysisService.isIgnoredFile`、`ParadoxGameManager.compareGameVersion` / `isBinariesDirectoryPath`、`ParadoxGameTypeManager`、`ParadoxMetadataUtil` 位置解析/格式化、`ParadoxLocalisationIndexConstraint` 等纯逻辑统一剥离为无 `BasePlatformTestCase` 的 JUnit4 纯单测或 `Parameterized` 矩阵，降低平台夹具启动开销。
2. **一对多拆解与输出规范化**：拆分 `ParadoxPsiServiceTest`、`ParadoxScriptedVariableSearchTest`（并清理注释死代码）与 `ParadoxSelectDsl*Test` 少数混测方法；为 `ParadoxImageServiceTest` 补齐 `@After` 清理；统一补全 `analysis/`、`select/` 与 `resolve/complexExpression/` 的 `// region` 分组并清理 `dumpOnly` / 冗余 `renderAndPrintln()` 输出。

---

## 6. 报告数据来源与方法说明

- **数据采集范围与方法**：本次调研基于当前工作区源码与测试代码的静态盘点与语义索引核验；利用 IntelliJ 语义索引工具（`ide_search_text`、`ide_find_file`、`ide_find_symbol`、`ide_find_references`、`ide_diagnostics`）对 14 个目标子包的生产文件、直接测试类、跨包与 `issues/` 回归测试的调用与引用关系进行了全库检索，并逐一阅读了核心生产服务、全部 25 个 `issues/` 测试、代表性 `features/` / `chronicle/` 测试与核心直接测试类。
- **统计口径与局限说明**：所有文件计数（`406` 个生产 `.kt` 文件、`48` 个直接测试 `.kt` 文件、`541` 个直接 `@Test`、以及 `issues/` 25 类 105 `@Test`、`features/` 3 类 35 `@Test`、`chronicle/` 4 类 10 `@Test`）均直接来源于代码库静态统计；调研严格保持只读模式，未修改任何生产/测试/配置源码，也未运行 `./gradlew test` 或采集运行时字节码行覆盖率指标。
