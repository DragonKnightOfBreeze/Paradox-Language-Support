# 测试体系治理、规范校准与覆盖率提升规划（v3.1.1）

> - 模块：测试与全仓覆盖度治理
> - 版本：`v3.1.1`
> - 日期：`2026-12-12`
> - 状态：进行中（第 1 部分调研与规范底座已收敛，待分批进入实施阶段）
> - 标签：`testing` / `coverage` / `guidelines` / `refactoring` / `v3.1.1`
> - 现行规范：[testing.md](../guidelines/testing.md)
> - 调研基线：[core / base / model](../reports/report-test-coverage-core-base-model-3.1.1.md)、[inject](../reports/report-test-coverage-inject-3.1.1.md)、[config](../reports/report-test-coverage-config-3.1.1.md)、[语言基础设施](../reports/report-test-coverage-languages-3.1.1.md)、[images / extensions / integrations](../reports/report-test-coverage-extensions-integrations-3.1.1.md)、[ai](../reports/report-test-coverage-ai-3.1.1.md)

---

## 1. 动机与目的

随着 `Paradox Chronicle` 源码规模增长至约 27.2 万行（`src/main` 约 19.7 万行、`src/test` 约 7.2 万行 / 443 个测试文件），既有测试体系逐步暴露出几类积累性问题：

- **覆盖分布不均与局部盲区**：纯工具层（`core/`）与最新重构的 `ai/` 覆盖较为密集，而 `model/`（106 文件）、`config/` 匹配与选项元数据、`inject/` 运行期注入验证、`images/dds/info/` 及部分语言编辑器特性仍存在大面积零测试或假绿风险。
- **测试粒度与夹具规范参差**：部分早期测试将多组互不相关的 `run { ... }` 场景塞入单个 `@Test`（一对多），部分纯单测误继承 `BasePlatformTestCase`，另有一些测试存在依赖执行顺序、直连宿主机路径或 `if (!hasEp()) return` 静默跳过隐患。
- **既有死代码与规范尺度偏差**：`src/test/unused/` 与 `src/test/kotlin/icu/windea/pls/misc/` 混杂着早期的实验碎片，干扰测试检索与统计；同时 `testing.md` 对 `@see`、`ChronicleTestScope` 与组合矩阵测试的边界说明不够明确，容易导致机械化拆测或过度包装。

本 ADR 旨在：

1. 建立分三部分渐进推进的测试覆盖率盘点与补充总蓝图，将每轮只读调研与实际执行解耦并集中跟踪进度。
2. 结合第 1 部分 6 份覆盖度报告暴露的真实缺陷与误报，核校并更新现行测试规范。
3. 将第 1 部分发现的拼写错误、错位问题、严重缺陷、测试隐患、高性价比补测及 `ai` 测试夹具改进按梯度编排为可落地执行的任务清单。

---

## 2. 任务范围与总体方法

### 2.1 三阶段总体划分

- **第 1 部分（`lang` 以外模块，本轮主力范围）**：覆盖根级 `Chronicle*.kt`、`core`、`base`、`model`、`inject`、`config`、`cwt`、`script`、`localisation`、`csv`、`images`、`extensions`、`integrations` 与 `ai`。
- **第 2 部分（`lang` 较简单子系统，后续评估）**：聚焦 `icu.windea.pls.lang` 中边界清晰的动作（`actions`）、意向动作（`intentions`）与大部分代码检查（`inspections`）。
- **第 3 部分（`lang` 较复杂子系统，后续评估）**：聚焦补全（`completion`）、规则匹配与上下文（`resolve` / `configContext`）、索引与搜索（`index` / `search`）及复杂表达式体系。

### 2.2 明确排除与控制边界

- **`ep/` 模块**：不单独为 `icu.windea.pls.ep` 编写脱离调用链的空泛测试，优先通过实际调用点与扩展实现所在模块的集成测试覆盖。
- **`tools/` 模块**：当前规则生成器存在较多历史缺陷，暂不纳入本轮补测范围，留待后续专题集中改造。
- **`expression/` 根包**：目前仅作占位保留，核心复杂表达式位于 `lang.resolve.complexExpression`，留待后续重构及第 3 部分跟进。
- **受控测试数据边界**：涉及特定预设展示树（如 `src/test/testData/chronicle/`）及相关核心特性夹具的增删改由维护者把控，常规补测或重构不得擅自改动其内容。

### 2.3 工作流方法

每个阶段严格按以下闭环推进：

1. **只读调研与快照归档**：分模块开展静态语义检索与逐文件盘点，输出只读覆盖度调研报告至 `documents/notes/reports/`。
2. **评审核校与梯度排期**：结合报告识别规范偏差、生产缺陷与 ROI 分层，沉淀或更新本 ADR 任务清单。
3. **分批实施与定向验证**：按优先级小步修复、重构与补测，每批完成后运行定向 `./gradlew test --tests ... --no-daemon --console=plain` 验证通过并独立提交，随进度勾选本 ADR 任务列表。

---

## 3. 现状概述（第 1 部分盘点基线）

第 1 部分全部 6 组只读覆盖度调研已于 `2026-12-12` 完成并归档至 `documents/notes/reports/`（[reports.md](../reports.md)）：

| 调研分组 | 生产规模 | 现有测试规模 | 核心现状与关键发现 |
| --- | --- | --- | --- |
| `core` / `base` / `model` / 根级 | 357 `.kt` | 113 测试类（1,141 `@Test`）+ `misc/` 6 类 | `core/` 可测逻辑覆盖超 85%，留有 `math/evaluateOrNull`、`accessor/`、`psi/PsiService` 与 `DocumentationBuilder` 等缺口；`base/` 缺 `settings`、`help`、`data` 专项单测；`model/` 零专项测试（21 含逻辑文件空白，85 纯载体无需测）；发现包落位错位 3 处及 `ChronicleSqliteServiceTest` 过重继承。 |
| `inject`（已先期试水清理） | 39 `.kt`（41 `<codeInjector>`） | 7 测试类（33 `@Test`） | 已直接移除未使用的 `ForPropertyKey` 与 `ForPropertyValue` PSI 注入器；41 个注入器仅 1 个有专用测试，且单元测试模式下未触发 `CodeInjectorLifecycleListener` 导致下游未实测字节码注入。 |
| `config` | 144 `.kt`（51 载体 / 93 逻辑） | 24 专项类（300 `@Test`） | 直接覆盖 18/93（~19.4%）；`option/` 与 `scopes/` 零直接测试；`CwtConfigMatchService`、`CwtConfigInlineService`、`CwtConfigManipulationService` 合并矩阵与 3 个属性评估器空白；`CwtTemplateExpressionTest` 存在 11 处 `if (!hasEp()) return` 假绿守卫。 |
| `cwt` / `script` / `localisation` / `csv` | 338 手工文件（含 `.bnf`/`.flex`） | 37 直接类（442 活跃 `@Test` + 2 注释死测试） | 编辑器侧 `wordSelection`/`Mover`/`QuoteHandler`/`EnterHandler`/`BraceMatcher`/`StructureView`/`ElementFactory` 与 `ParadoxLocalisationSmartEnterProcessor`/`ParadoxCsvHighlightingAnnotator` 空白；静态审计直接抓出 9 处 P0/P1 生产缺陷及 `cwt.editor.worldSelection` 包名拼写错误。 |
| `images` / `extensions` / `integrations` | 143 `.kt`（34 载体 / 16 高 UI 胶水） | 29 测试类（225 `@Test`） | 46 个离线可测逻辑文件空白，集中于 `images/dds/info/`、`integrations/lints/` 离线解析与校验（含 `Eu5`/`Hoi4`）、`ImageRenderService`/`ImageService`/`ImageToolService` 并发守卫、`extensions/markdown/` 遗漏点与 `extensions/diagram/` 模型；`ImageToolProviderExternalTest` 误将内置策略锁进外部工具门控、`ImageFormatConversionTest` 缺 `ImageContext.init()`。 |
| `ai` | 99 `.kt`（33 载体 / 12 高 UI 胶水） | 14 测试类（94 `@Test`）+ 23 夹具 | 离线盲区集中在 `dialects/`、`AiSettingsOperations` 与 `AiCredentialManager`、`AiTokenEstimator`/`AiErrorParser`/`*StreamDecoder` 及传输/管理器故障分支；`HOI4_LOCALISATION` 描述符与语料（图标特征）不同步；`stellaris_localisation/` 待扩充同文件多分组混排样本并清理 `wilderness` 旧夹具。 |

---

## 4. 测试规范核校与关键决策

### 4.1 现行测试规范修订与报告误判核校

基于调研过程中暴露的尺度偏差，同步修订 [testing.md](../guidelines/testing.md) 与 `AGENTS.md`，并对既有快照报告中的个案误判作如下明确核校：

1. **`@see <testTarget>` 仅约束具名类型目标**：仅当测试类对应明确的单个或少数几个具名类、接口或对象时在 KDoc 中标 `@see`。针对 Kotlin 顶层函数文件（如 `...ExtensionsTest`）或跨多文件整合的基础套件豁免强制 `@see`，且禁止写 `@see SomeExtensions.kt`（IDE 代码检查会报未解析符号警告）。
2. **CWT 语法级测试无需混入 `ChronicleTestScope`**：`ChronicleTestScope` 仅按需混入用于文件/根信息注入或初始化 `CwtConfigGroup`。对于输入扩展名为 `.cwt` 且不加载规则分组的纯语法、词法或基础编辑器测试，无需混入 `ChronicleTestScope`。据此**正式核校 [report-test-coverage-languages-3.1.1.md](../reports/report-test-coverage-languages-3.1.1.md) 第 3.3 节**：该报告将 `CwtParsingTest`、`CwtUnwrappersTest`、`CwtCommenterTest`、`CwtFoldingBuilderTest`、`CwtFormatterTest` 列为“缺失 `ChronicleTestScope`”属于规范口径误判，实施阶段不为其强行混入 `ChronicleTestScope`。
3. **“一对多”测试的理性例外边界**：常规测试仍坚守“测试方法与测试点一对一或多对一”，重点拆解由多段 `run { ... }` 堆砌或混杂不相关职责的方法；同时允许两类理性例外——同一输入上的对称可逆原语往返校验，以及下文规范的受控矩阵测试。

### 4.2 矩阵测试统一策略与 `*PrintTest` 规范

针对“配置 / 协议 / 游戏类型 × 数据集”的组合矩阵与参数化遍历测试，全仓经校准后统一采用单一规范，不再保留“纯单测用 `@RunWith(Parameterized::class)`、平台测试用收集器”的双轨做法：

- **全仓统一使用 `MatrixFailureCollector`**：无论纯单元测试还是依赖 `BasePlatformTestCase` 的平台集成测试，所有参数化、多组合及多 `ParadoxGameType` 遍历测试统一使用 `collectMatrixFailures` + `runCase(caseName)` 收集全部失败单元格并在结尾聚合抛出（不再使用 `@RunWith(Parameterized::class)`）。仅在需要区分无夹具单测与 `BasePlatformTestCase` 平台测试或隔离受限环境组时保留 `@RunWith(Enclosed::class)`。
- **本地受限循环与单款游戏跳过**：遍历本地游戏目录等循环时，前置整体门控（如 `ChronicleAssume.includeLocalEnv()`）置于 `collectMatrixFailures` 外层；单款未安装游戏应直接跳过并统计有效检查数，仅当零款游戏可用时在循环外统一跳过，避免在 `runCase` 内抛 `AssumptionViolatedException` 中断后续游戏。
- **`*PrintTest` 诊断打印约定**：专用于本地路径、远端 URL 状态或已安装游戏元数据诊断输出的打印测试独立拆为 `*PrintTest`（遵循 `@see`、`// region ... // endregion` 与 `ChronicleAssume` 门控），常规 `*Test` 专注确定性断言并在失败信息中附带状态码与错误上下文。
- **辅助位置与命名边界**：延迟统一报错等矩阵辅助工具直接放在 `icu.windea.pls.test` 包下，定位为通用轻量测试工具，不加 `Chronicle` 前缀，也不并入 `ChronicleTestScope`。

### 4.3 `misc/` 与 `unused/` 历史测试的归档清理方案

经核查，仓库内目前同时存在 `src/test/unused/`（14 个早期废弃/暂存文件）与 `src/test/kotlin/icu/windea/pls/misc/`（6 个技术实验与原型文件：`ByteBuddyTest1/2`、`ColorConversionTest`、`FastTypeCheckTest`、`LambdaTest`、`SortedSetTest`）。这类文件虽有一定历史参考价值，但长期不参与维护或脱离主线语义，不应继续留在日常开发分支并干扰测试覆盖统计。

决定采用**独立只读归档分支方案**：

1. 将包含 `src/test/unused/` 与已归拢进 `src/test/unused/icu/windea/pls/misc/` 的快照切出为独立分支 `archive/unused-tests`（基线提交 `3f63023735`）并推送到远程仓库保留。
2. 该归档分支定位为只读历史快照，后续不向主干或开发分支合并。
3. 在 `dev/3.1.1-dev` 及后续活跃分支中直接删除 `src/test/unused/` 与 `src/test/kotlin/icu/windea/pls/misc/` 两个目录。

---

## 5. 任务计划草稿与待办清单

### Phase 0：调研基线、规范底座与历史代码清理

- [x] `inject` 试水调研与冗余 PSI 代码注入器（`ForPropertyKey`、`ForPropertyValue`）移除（`6e73550641`、`ecc97be030`）。
- [x] 完成第 1 部分其余 5 组只读覆盖度调研并更新 `reports.md` 索引（`c797653cd6`）。
- [x] 修订 [testing.md](../guidelines/testing.md) 与 `AGENTS.md`，创建并索引本 ADR。
- [x] 切出并推送只读快照分支 `archive/unused-tests`（`3f63023735`），随后在 `dev/3.1.1-dev` 删除 `src/test/unused/` 与 `src/test/kotlin/icu/windea/pls/misc/`，并在本 ADR 记录快照基线 commit。

### Phase 1：拼写错误修正

- [x] 将 `src/main/kotlin/icu/windea/pls/cwt/editor/worldSelection/` 包名及 5 个实现类声明重构为 `icu.windea.pls.cwt.editor.wordSelection`，同步更新 `src/main/resources/META-INF/chronicle-cwt.xml` 注册与相关注释/引用（`a338306232`）。
- [x] 全仓复核 `script`、`localisation`、`csv` 同类包名、注册项及测试类 KDoc 笔误（如 `ParadoxCsvUnwrappersTest` 错写为 CWT 的 KDoc），并顺带修正 `ChronicleDataPathService.lintResultsPath` KDoc 路径笔误（`lintResults` -> `lint-results`），均已修正（`a338306232`、`bd0c5c053c`）。

### Phase 2：错位问题修正

- [x] 修正测试包落位错位：将 `core/DelegatedIconTest` 与 `core/UiExtensionsTest` 迁至 `core/ui/`，将 `core/op/OptionProviderTest` 对齐至 `core/options/`（`e1ee23bfde`）。
- [x] 修正基类与门控错位：移除 `base/io/ChronicleSqliteServiceTest` 的 `BasePlatformTestCase` 继承改为纯单测；将 `ImageToolProviderExternalTest` 中 `ChronicleAssume.includeExternalTools()` 从 `@Before` 类级门控下沉至外部工具方法并移除重复的内置策略用例；将四门语言 `*CommenterTest` 改组为 `@RunWith(Enclosed::class)` 并剥离静态常量/纯文本检查至无平台夹具的 `UnitTests`（`56550c14cf`）。
- [x] 修正风格与路径约定不一致：统一 `ChronicleIcons.Nodes` 中 `DefinitionGroup`、`ShaderEffect`、`MeshLocator` 的前导 `/` 路径风格，并将全仓 9 处 `@TestDataPath("/testData")` 统一为 `@TestDataPath("\$CONTENT_ROOT/testData")`（`bd0c5c053c`）。
- [x] 修正 `@see` 目标错位与遗漏以及区域分组错位：对照 `testing.md` 规范修正或补全 `core`/`base`/`inject`/`config`/语言模块/`images`/`extensions/markdown`/`ai` 中明确具名目标测试类的 `@see` 标注（如 `AiSettingsTest`、`CwtConfigInjectionTest`、`CwtConfigSelectDslTest`、`ImageMetadataServiceTest`、`ImageRenderServiceTest`、`ImageServiceTest`、`ImageFormatConversionTest`、`MarkdownInlineCodeReferenceProviderTest`、`CodeInjectorsTest`、`*ParsingTest`、`*FoldingBuilderTest` 等；豁免 `...ExtensionsTest` 类），并修正 `AiProviderRequestsAndModelsTest` 中 `// region AiModelSelector Heuristics` 错位（`a952619b67`）。

### Phase 3：明显/严重的 BUG 与生产缺陷修复

- [x] 修复 `ParadoxCsvElementFactory.createColumn` 自身无限递归缺陷并补充创建单测（`8c051fdccf`）。
- [x] 修复 `ParadoxCsvRowRemover.removeLineEnd` 对目标行自身误删改缺陷，同步补全 `ParadoxCsvUnwrappersTest.testRowRemover_trailingSpaces` 真实含尾随空格的夹具与空行删除用例（`8c051fdccf`）。
- [x] 修复 `CwtImplementationTextSelectioner` 与 `ParadoxScriptImplementationTextSelectioner` 中 `getTextEndOffset` 误调 `getTextStartOffset` 缺陷，并补充对应范围测试（`8c051fdccf`）。
- [x] 修复 `ParadoxScriptElementFactory` 两处工厂实现错误（`createScriptedVariableValueFromText` 与 `createProperty` 多写 `$`）并补充工厂构建测试（`8c051fdccf`）。
- [x] 核对游戏语义预期后统一 `ParadoxLocalisationPsiImplUtil` 与 `ParadoxLocalisationFoldingBuilder` 对概念命令文本占位符的条件分支，并补充对应折叠与展示文本测试（`1d266164ed`）。
- [x] 修复 `ParadoxLocalisationPsiService` 第 48 行 `nextElement` 类型误检、`ParadoxLocalisationLocaleStub.toString()` 类名笔误、`ParadoxScriptConditionalExpression.getPresentableText` `NOT_SIGN` 判别误写、`ParadoxScriptTokenSets` `SAFE_ASSIGN_SIGN` 重复条目与 `ParadoxScriptLexerFactory.registerLiteralLexer` 字面量词法器误用，并补充对应回归测试（`1d266164ed`）。
- [x] 核查并处理 `StellarisTechTreeDiagramSettings` 第 98 行 `retainSettings` 误用、`CwtConfigMatchService` 中 `CwtLocalisationCommandConfig` 匹配分支缺失 `::class.java`、`CwtRowConfigAttributesEvaluator` 空结果误比较 `CwtTypeConfigAttributes.EMPTY`（同步核实 `CwtTypeConfigAttributesEvaluator` 等其余 3 个评估器均已正确使用自身 `EMPTY`），并一并修复 `CwtLinkConfig.doResolve` 误用 `apply`、`CwtOptionMetadataService` 将 `"inherit"` 误设为 `primary`、`CwtDataTypeSets.Expandable` 重复条目与 `ImageRenderService.renderImage` 同目标路径并发互斥及异常分支防误删（`b6b4afa112`、`455abc0027`）。

### Phase 4：高优先级测试隐患消除与矩阵基础设施

- [x] 移除 `CwtTemplateExpressionTest` 中 11 处 `if (!hasEp()) return` 静默假绿守卫，改为硬性扩展断言与平台夹具暴露（`0421b09550`）。
- [x] 为 `ImageFormatConversionTest` `@Before` 补充 `ImageContext.init()` 并统一补齐临时目录清理，消除对其他测试运行顺序的隐式耦合（`9c4625cdcc`）。
- [x] 修复 `FlowExtensionsTest` 末两个测试方法输入重复问题（`withStartLineBreak` 改为实际测开头换行）；补全 `ImageCacheCleanerTest`、`ImageRenderServiceTest`、`ImageMetadataServiceTest`、`ExternalToolDownloadServiceTest` 与 `CommandLineBasedImageToolProviderTest` 临时目录前后清理；为 `ChronicleDataPathServiceImpl` 增加 `@JvmOverloads` `userHome` 默认参数并在 `ChronicleDataPathServiceTest` 中注入临时目录以解耦宿主机 `~/.windea/chronicle`；隔离 `SimilarityMatchServiceBenchmarkTest` 状态恢复并移除多余系统属性标记；清理 `ParadoxScriptSyntaxAnnotatorTest` 与 `StdlibExtensionsTest` 中注释掉的死 `@Test` 代码及注释断言（`0421b09550`）。
- [x] 在 `icu.windea.pls.test` 下实现轻量延迟统一报错辅助工具 `MatrixFailureCollector`（含 KDoc 与 `MatrixFailureCollectorTest` 自测），并在重夹具平台矩阵测试 `LocalisationAiOfflineMatrixTest` 与 `ImageFormatConversionTest` 中试点接入（`9c4625cdcc`）。

### Phase 5：高性价比离线补测

- [x] **`model/` 零测试破冰**：为 `model/` 中 21 个含核心解析/匹配/转换逻辑的文件补齐纯单元测试（重点涵盖 `model/expressions/`、`model/paths/`、`model/scope/ParadoxScopeResolver`、`ReferenceLinkType`、`ParadoxGameType`、`ParadoxFileGroup`、`constraints/` 与 `type/` 解析器）。
- [x] **`base/` 纯逻辑补齐**：新增 `ChronicleHelpProviderTest`、`ChronicleJsonServiceTest`（验证内置 JSON5 资源加载反序列化）及 `ChronicleSettings` / `ChronicleProfilesSettings` 纯状态计算单测。
- [x] **`ai/` 离线核心补齐**：补齐 `provider/dialects/`（`OpenAi`、`Qwen`、`DeepSeek` 等）、`AiProviderSupport`、`AiSettingsOperations`（`fetchModels` / `testConnection` 故障链路）、`AiCredentialManager` 优先链、`AiTokenEstimator`、`AiErrorParser`、`*StreamDecoder` 边缘、`AiHttpTransport` 与 `LocalisationAiManager` 异常/断流分支及 `AiContextManager` / `audit/` 幂等边界。
- [x] **`images/` 与 `integrations/` 离线核心补齐**：补齐 `images/dds/info/` 二进制头解析纯单测、`integrations/lints/` 离线解析与校验（含 `TigerLintResult`、`TigerLintToolUtil` 与剥离出的 `TigerLintToolProvider` 校验含 `Eu5`/`Hoi4`）、`ImageRenderService` / `ImageService` / `ImageToolService` 守卫与并发合并分支及 `TranslationToolService` 离线单测。
- [x] **`core/` 与 `config/` 高优先级补测**：补齐 `core/math/` 遗漏的 `evaluateOrNull` 与评估异常边界、`core/accessor/` 容错吞错与类型不匹配边界、`core/match/MatchService`、`core/psi/PsiService` 前半部分 API 与 `PsiFileService`、`DocumentationBuilderTest`；补齐 `config/` 中 `CwtConfigMatchService`、`CwtOptionMetadataService` / `CwtOptionMetadataResolutionScope`、`CwtConfigManipulationService` 合并矩阵与 `CwtConfigInlineService` 及其余 3 个属性评估器。

### Phase 6：`ai` 模块测试数据改进与重构

- [x] 删除 `src/test/testData/ai/wilderness_l_simp_chinese_stellaris.test.yml`，移除 `AiTestDatasets.STELLARIS_WILDERNESS` 及 `LocalisationAiContextTest` 对其键名的内联耦合依赖。
- [x] 重构 `src/test/testData/ai/stellaris_localisation/` 主文件，扩充至 24–30 条并采用“同文件内 4 分组混排”结构（连续前缀聚合组、点分命名空间级联解析组、多类型混排与孤立前缀组、长文本与转义边界及无译文锚点组），补齐对应 `.txt` / `.cwt` 支撑与第三语言参考文件。
- [x] 核对并修正 `AiTestDatasets.HOI4_LOCALISATION.expectedRichTextFeatures` 与测试语料实际富文本特征的同步偏差。

### Phase 7：其余中低优先级事项与规范收口

- [x] **第 1 部分中低优先级补测**：按投入产出比补全语言编辑器基础能力（`ParadoxLocalisationSmartEnterProcessor`、`ParadoxCsvHighlightingAnnotator`、四门语言 `wordSelection` / `QuoteHandler` / `EnterHandler` / `BraceMatcher` / `StructureView` / `ParsingTestCase` 语法快照盲区）、`configGroup/` 生命周期与 `delegated/` 复杂解析器、`extensions/markdown/` 遗漏点与 `extensions/diagram/` 可测数据模型。
- [x] **既有测试结构规范化**：按核校后的规范，分批拆分显著“一对多”测试（优先 `PsiServiceTest`、`*SyntaxAnnotatorTest`、`*CommenterTest`、`ChronicleGitServiceTest`、`AiProviderRequestsAndModelsTest`、`AiSettingsTest` 等），为长测试类补全 `// region ... // endregion` 与缺失的有效 `@see` 标注，并将全仓参数化与多游戏类型矩阵测试统一迁移至 `MatrixFailureCollector`（同时将诊断打印用例独立拆为 `*PrintTest`）。
- [x] **第 2 部分 Batch 2A（`lang` 根级与编辑器/高亮/折叠/codeInsight 核心基础）**：补齐 `lang` 根级（`ParadoxFileChangeCollectorTest`、`ParadoxFileTypeOverriderTest`、`ParadoxThreadContextTest`）、`vfs/`、`editor/`、`highlighting/`、`folding/` 与非补全 `codeInsight/` 核心子包（含 `color/`、`highlighting/`、`parameterInfo/`、`type/`、`template/`）共 27 个测试类（100 个测试用例），均通过 `ide_diagnostics` 检查与定向 Gradle 验证。
- [x] **第 2 部分 Batch 2B-1（`inspections/script`、`overrides/`、`suppress/` 与核心 `fixes/`）**：补齐 `inspections/script/` 7 个子包未测具体检查类、`OverrideForFileInspection`、3 项 `InspectionSuppressor` 及核心 `fixes/` 与 `fixes/error/` 共 49 个测试类（156 个测试用例），同步修复内联脚本递归/冲突检测、间接递归判别与 CSV 抑制修复动作等 6 处底层实现问题；全部新增与修改文件通过 `ide_diagnostics` 零告警检查，定向套件与快照回归全绿。
- [x] **第 2 部分 Batch 2B-2（`inspections/{localisation,csv}`、`fixes/navigation/` 与 `codeInsight/{documentation,generation,markers,hints}`）**：补齐 `inspections/localisation/common/` 余下 12 类、`localisation/complexExpression/`（2 类）、`localisation/scope/`（3 类）、`inspections/csv/common/`（2 类）、`fixes/navigation/`（3 类）、`codeInsight/documentation/`（3 类）、`codeInsight/generation/`（1 类）、`codeInsight/markers/`（3 类覆盖 13 个行标记提供器与 `ParadoxGotoRelatedItem`）以及 14 个传统内嵌提示提供器（4 类），并将既有 13 个声明式内嵌提示测试扩展为语义与截断选项边界测试（共 33 个新增测试类 112 个新增 `@Test` 用例，13 个既有声明式提示测试扩展至 47 个用例）；同步修复 `csv`/`script` 两处 `UnmatchedFileInspection` 基类错用、`CwtDocumentationManager` 选项标志分派条件及 `ParadoxLocalisationGenerationService` `FromLocale` 文本去引号缺陷；`ide_diagnostics` 与定向 Gradle 验证全绿。
- [x] **第 2 部分 Batch 2C-1（`manipulation/`、`refactoring/`、`actions/` 与 `intentions/`）**：补齐 `manipulation/`（5 类）、`refactoring/`（5 个 `*InlineProcessor`、`ParadoxNameSuggestionProvider`、全部 5 个 `*RenameInputValidator` 及 2 个引入变量处理器共 13 类）、`actions/`（5 个路径/URL/限定名提供器、2 个创建目录补全贡献器及 `csv/` 行列操作动作共 9 类）与 `intentions/`（`ParadoxCopyIntentionService`、三门语言 `CopyOnElementIntentions`、2 个本地化复制意图与 `EvaluateInlineMathIntention` 共 7 类），共新增 34 个测试类 112 个 `@Test` 用例并在 `ParadoxCsvElementFactoryTest` 补充 1 个回归用例（合计 113 个新增用例）；同步修复 5 个 `*InlineProcessor.findUsages` 提前中止搜索、`ParadoxPsiService` 引入变量锚点未下钻 `ParadoxScriptRootBlock`、`ParadoxScopeCallStatementManipulationService.canConvertToSafeForm` 参数遮蔽、`IntroduceLocalScriptedVariableHandler` 模板替换丢失 `@` 前缀及 `ParadoxCsvElementFactory.createSeparator` 构造异常等 5 处底层缺陷；`ide_diagnostics` 与定向 Gradle 验证全绿。
- [x] **第 2 部分 Batch 2C-2（`findUsages/`、`usages/`、`navigation/`、`codeInsight/navigation/`、`hierarchy/`、`presentation/`、`roots/`、`listeners/`、`editor/` 与 `util/` 余项）**：补齐 `findUsages/`（4 个 `*FindUsagesProvider`、4 个 `*WordScanner` 与 `ParadoxFindUsagesHandlerFactory` 共 9 类）、`usages/`（5 类）、`navigation/`（8 类）、`codeInsight/navigation/`（10 类）、`hierarchy/`（4 类）、`presentation/`（2 类）、`roots/`（2 类）、`listeners/`（1 类）、`editor/`（2 个游戏类型通知提供器测试）、`util/`（5 个核心管理器/校验器、2 个求值器与 `ParadoxLocalisationTextInlayRendererTest` 共 8 类）合计 51 个测试类（124 个 `@Test` 用例），搭配独立中性规则夹具 `src/test/testData/features/navigation_usages/.config/core/navigation_usages_test.test.cwt`（解耦 `chronicle/.config`）；同步修复 `ParadoxCalleeHierarchyTreeStructure` 本地化子节点沿用脚本上下文过滤与 `CwtConfigSymbolChooseByNameContributor` 错用 `ComplexEnum.id` 索引键的 2 处底层缺陷；`ide_project_diagnostics`（56 文件 0 问题）与定向 Gradle 回归（52 类全绿）全部通过，第 2 部分高性价比补测至此阶段性完成。
- [x] **第 3 部分 Batch 3A（`scope/`）**：新增 `ParadoxScopeServiceTest`（42 个 `@Test` 用例）与独立中性规则夹具 `src/test/testData/features/scope/.config/core/scope_service.test.cwt`（`9c10d9476a`）；同步修复动态作用域解析、推断作用域索引绑定及别名子名属性评估等底层缺陷（`fa209e82a6`）。
- [x] **第 3 部分 Batch 3B（`match/`）**：新增 `ParadoxConfigMatchServiceTest`、`ParadoxExpressionMatchServiceTest`、`ParadoxMatchCandidateServiceTest`、`ParadoxMatchOptionsServiceTest`、`ParadoxMatchResultServiceTest` 与 `ParadoxPatternMatchServiceTest` 共 6 个测试类（53 个 `@Test` 用例，并在 `OptimizerTest` 补充 1 个回归用例）及独立中性规则夹具 `src/test/testData/features/match_service/.config/core/match_service.test.cwt`（`2a8fc5c9ce`）；同步修复子类型属性匹配顺序与 `StringSetOptimizer` 哈希驻留缺陷（`a5a9aaab43`）。
- [x] **第 3 部分 Batch 3C（`resolve/` 根包、`resolve/util/` 与 `codeInsight/completion/`）**：在 `resolve/` 与 `resolve/util/` 新增 28 个测试类（91 个 `@Test` 用例）及 `features/resolve_service/.config/`（`ef1da1968b`），在 `codeInsight/completion/` 新增 5 个测试类（59 个 `@Test` 用例，覆盖四门语言与复杂表达式补全）及 `features/completion/.config/`（`74e1e98ae4`）；同步修复参数上下文 `isContext` 预检取反与条件块替换 PSI 变更（`8cba3e6c8d`），以及补全越界守卫、作用域/规则过滤、`Stub` 访问父 PSI、`not(...)` 偏移与脚本值参数上下文等 12 处问题（`06bc958259`）。
- [x] **第 3 部分 Batch 3D（`references/`）**：新增 `ParadoxScriptPsiReferenceTest`（10）、`ParadoxComplexExpressionPsiReferenceTest`（9）、`ParadoxLocalisationPsiReferenceTest`（8）、`ParadoxCsvAndCwtPsiReferenceTest`（3）与 `ParadoxPathReferenceTest`（4）共 5 个测试类（34 个 `@Test` 用例）及独立中性规则夹具 `src/test/testData/features/references/.config/`（`e0c4c40c26`）；同步修复 `ParadoxEventManipulationService` 查找事件规则分组漏传 `element.project`、`CwtConfigSymbolService` 重复收集类型表达式、`ParadoxComplexExpression.resolveByConfig` 缺失 `ScriptValueReference` 分支及本地化概念命令重命名链路 3 处缺陷（`cdfb312be8`）。
- [ ] **第 3 部分其余板块与最终收口（搁置待审定）**：本轮仅选择性覆盖上述 `scope/`、`match/`、`resolve/` 根包与 `resolve/util/`、`codeInsight/completion/` 及 `references/`，其余第 3 部分板块（`analysis/` 其余缺口、`data/`、`type/`、`index/` 其余切片、`search/` 其余搜索器与作用域、`injection/` 其余分支、`overrides/` 其余分支与 `psi/` 等）按评估保持搁置；`v3.1.1` 测试数据与测试用例最终收口留待维护者人工审定。

---

## 6. 修订记录

- `2026-12-12`：创建本 ADR；汇总第 1 部分全部 6 组只读测试覆盖度调研基线，确立 `testing.md` 与 `AGENTS.md` 四项规范校准、“一对多”理性例外与矩阵测试分层策略、以及 `misc/` 与 `unused/` 归档至 `archive/unused-tests` 的清理方案，并排出 Phase 0–7 梯度执行清单。
- `2026-12-12`：完成 `archive/unused-tests`（`3f63023735`）归档与远端推送，并在 `dev/3.1.1-dev` 清理 `src/test/unused/` 与 `src/test/kotlin/icu/windea/pls/misc/`，Phase 0 全部完成。
- `2026-12-12`：完成 Phase 1 拼写错误修正（`a338306232`）与 Phase 2 错位问题治理（`e1ee23bfde`、`56550c14cf`、`bd0c5c053c`、`a952619b67`），额外核查并统一了 `ChronicleIcons` 前导 `/` 路径、`ChronicleDataPathService` KDoc 路径笔误、9 处 `@TestDataPath` 写法、`AiProviderRequestsAndModelsTest` 区域错位及 6 份覆盖度报告中其余具名测试类的 `@see` 标注，定向测试均验证通过。
- `2026-12-12`：完成 Phase 3 严重缺陷修复（`8c051fdccf`、`1d266164ed`、`b6b4afa112`、`455abc0027`）与 Phase 4 测试隐患消除及矩阵失败收集器落地（`0421b09550`、`9c4625cdcc`），额外核查并修复了 6 份覆盖度报告指出的 `ParadoxScriptLexerFactory.registerLiteralLexer`、`CwtLinkConfig.doResolve`、`CwtOptionMetadataService`（`inherit`）、`CwtDataTypeSets.Expandable`、`CwtRowConfigAttributesEvaluator` 与 `ImageRenderService.renderImage` 同目标路径并发写缺陷，补充并验证对应定向回归测试、临时目录清理、`ChronicleDataPathServiceImpl` 构造解耦及 `MatrixFailureCollector` 在 `LocalisationAiOfflineMatrixTest` 与 `ImageFormatConversionTest` 的试点接入。
- `2026-12-12`：完成 Phase 5 高性价比离线补测的五个批次——Batch 5A `model/`（`a89df92bf6`）、Batch 5B `base/`（`ca44a0703e`）、Batch 5C `ai/` 离线核心（`362b1b1cca`）、Batch 5D `images/` 与 `integrations/`（`56703267b9`，并顺带修复 `TigerLintResult.itemGroups` 因同一文件混用不同路径分隔符而被拆分为多个条目的缺陷），以及本提交 Batch 5E `core/` 与 `config/`（补齐 `PsiFileService`、`DocumentationBuilder` 拼接、`MatchService` 匹配入口、`evaluateOrNull` 与评估异常边界、`accessor/` 容错吞错与类型不匹配、`PsiService` 结构视图与边界 API，以及 `CwtConfigMatchService` 路径匹配与 `CwtLocalisationCommandConfig` 分派、`CwtOptionMetadataService` / `CwtOptionMetadataResolutionScope`、`CwtConfigManipulationService` 合并矩阵、`CwtConfigInlineService` 内联模式与其余 3 个属性评估器），定向 `core.*` / `config.*` 测试全绿。
- `2026-12-12`：完成 Phase 6 `ai` 模块测试数据改进与重构——删除 `src/test/testData/ai/wilderness_l_simp_chinese_stellaris.test.yml`、移除 `AiTestDatasets.STELLARIS_WILDERNESS` 与 `LocalisationAiContextTest` 旧名耦合（并拆解多维度混测用例、补全 `@see` 与 `// region` 分组）；将 `src/test/testData/ai/stellaris_localisation/` 主语料扩充至 28 条同文件 4 分组混排结构（含连续前缀邻近窗口、点分命名空间级联解析、多类型混排与孤立前缀过滤、`MAX_PREFIX_HINTS = 5` 截断、超长单条分块、转义边界与不可处理纯图标占位条目），并补齐对应脚本定义与 `l_japanese` 第三语言局部参考文件；同步补充 `AiTestDatasets.HOI4_LOCALISATION.expectedRichTextFeatures` 中的 `ICON` 特征声明并对齐 `LocalisationAiDatasetContextTest` 断言，全量离线 `icu.windea.pls.ai.*` 测试验证全绿。
- `2026-12-12`：完成 Phase 7 前两项（第 1 部分阶段性告一段落）——Batch 7A-1（`60a0e3446d`，补全 `ParadoxLocalisationSmartEnterProcessor`、`ParadoxCsvHighlightingAnnotator` 及四门语言 `wordSelection` / `QuoteHandler` / `EnterHandler` / `BraceMatcher` / `StructureView` / `ParsingTestCase` 边缘快照，严格隔离纯语法测试不混入 `ChronicleTestScope` 与 `BasePlatformTestCase`）、Batch 7A-2（`d11d1ddfe4`，补齐 `configGroup/` 生命周期与事件联动、`delegated/` / `detached/` / `internal/` / `extended/` 解析器、`extensions/markdown/` 符号与引用校验及 `extensions/diagram/` 可测数据模型与根 VFS 解析器）、Batch 7B-1（`d5c65d033b`，拆分 `PsiServiceTest`、`*PsiServiceTest`、`*SyntaxAnnotatorTest`、`CwtConfigResolverServiceTest`、`Cwt*ConfigTest`、`ChronicleGitServiceTest`、`AiSettingsTest`、`LocalisationAiPromptManagerTest` 等显著多点混测，将纯单测矩阵改造为 JUnit4 `Parameterized` + `Enclosed`，为 `ConvertImageFormatActionTest` 矩阵接入 `MatrixFailureCollector` 并清理 `InlinedDelegateFieldCodeInjectorSupportTest` 死注释代码），以及本提交 Batch 7B-2（将 `CwtConfigServiceTest` 中的纯单测拆入无平台夹具的 `UnitTests`，核查并补全非 `lang` 长测试类的 `// region ... // endregion` 分组与 `@see` 合规核验，全部修改通过 `ide_diagnostics` 检查，第 1 部分离线主要模块回归套件全量通过）。
- `2026-12-12`：完成第 1 部分独立对抗性复核后的整改——`ImageRenderService.renderImage` 仅在临时文件校验通过并原子落位成功后返回、失败时不再删除已存在的目标文件，`DefaultImageSupport` / `ToolBasedImageSupport` / `ImageService` 同步改为“先写临时文件校验后原子落位”以保护旧目标，`TigerLintResult.fromPath` 复用 `normalizePath` 与 `itemGroups` 键保持一致，SSE `retry:` 对非负整数以外的值按规范忽略并保留原值，`MatrixFailureCollector.collectMatrixFailures` 在矩阵块逃逸异常时仍执行校验并保留原始异常；同时清理 `build.gradle.kts` 中已删除的 `src/test/unused` 源集、以显式 `Assume` 替代注入器测试的静默返回、将本地规则仓库校验收敛为 `ChronicleAssume.includeLocalEnv()` 门控、为 `ChronicleGitServiceTest` 补充临时目录清理，并修正 `ParadoxScriptTokenSetsTest` 的重复条目检测、补全 `ParadoxScriptQuoteHandlerTest`、补齐 `LocalisationAiContextTest` 元信息用例的配置分组初始化，以及解除折叠开关全局状态泄漏与若干断言/导入/缩进瑕疵。定向 `images` / `integrations` / `ai` / `script` / `test` / `config` / `base` / `inject` / `core` / `model` / `cwt` / `localisation` 相关测试与 `ide_diagnostics` 均验证通过。

- `2026-12-12`：完成第 1 部分复核的剩余无歧义项——新增 `AiHttpTransportEdgeTest` 真实读超时回归（本地阻塞响应头，断言 `AiError.Transport.isTimeout`）；将 `CwtConfigMatchServiceTest` 改为按确定性名称 `GetName` 查找本地化命令；为 `inject/` 补充 `hasReceiver` 扩展接收者端到端、`applyCodeInjectors` 异常隔离与取消透传、`execute` / `reportError` 去重、`@FieldCache` 无清理方法分支与 `injectors/fix/*` 装配校验，并为 `CodeInjectorContext` 增加测试可见的错误计数；同时核实 `ImageRenderServiceGuardsAndCoalescingTest` 已用 `assertSame` 断言同键请求复用同一任务、完善 `KeyAccessorsTest` 的 KDoc 说明，并为 `ChronicleSqliteServiceTest` 增加 `@Suppress("SqlResolve")` 以干净消除动态建表导致的 IDE SQL 告警。定向 `ai.transport` / `config.match` / `inject` / `core.util` / `base.io` / `images` 测试与 `ide_diagnostics` 均验证通过。
- `2026-12-13`：完成第 2 部分（`lang` 边界清晰子系统）主要问题集中修复、测试隐患治理与专门回归补测——修复 `ParadoxLocalisationCodeInsightContextFactory`（`fromModifier` 取反与 `checkPrimaryForDefinitions` 误读）、本地化包 `ReplaceScriptedVariableReferenceWithResolvedValueIntention`（改用本地化文本工厂替换外层 `ParadoxLocalisationParameter`）、`SpecialPathServiceImpl.resolveSteamPathFromRegistry`（修正 `key32`）与 `ParadoxLocalisationArgumentManager.getFormattingTagInfos`（修正 `%%` 索引步进）；同步修正 `ParadoxDefinitionReferenceInfoHintsProviderTest` 文件与类名错位、`ParadoxMarkerManager.isLeftMarker` / `isLeftOrRightMarker` 命名及全仓调用点、`ParadoxLocalisationGenerationService` 键名拼写，以及 `ParadoxAccessInspectionService`、`ParadoxConditionalStatementManipulationService`、`ParadoxScopeCallStatementManipulationService` 注释与 KDoc 笔误；补充 `ParadoxLocalisationCodeInsightContextFactoryTest`、`MissingLocalisationInspectionTest`、`ReplaceScriptedVariableReferenceWithResolvedValueIntentionTest`、`ParadoxLocalisationArgumentManagerTest` 与 `ParadoxMarkerManagerTest` 专门回归测试，完成 `SpecialPathServiceTest` / `SpecialUrlServiceTest` 离线断言化与本地/远端门控隔离，拆解 6 个“一对多”测试（含将 `ParadoxLocalisationManagerTest` 矩阵化，后统一迁移至 `MatrixFailureCollector`），并为 14 个长测试类补全 `// region ... // endregion` 分组；全部修改文件通过 `ide_diagnostics` 检查且定向测试套件全绿。
- `2026-12-13`：完成第 3 部分（`lang` 核心解析、匹配、索引、上下文、搜索与复杂表达式子系统）主要问题集中修复、专门回归补充与既有测试治理——修复 `ParadoxLanguageInjectionService` 参数值注入未传递去引号区间 `rangeInsideHost` 且误用已去引号 `argumentValue` 判定引号边界、本地化富文本注入 `TextRange.from(1, text.length - 1)` 多含尾引号，以及 `ParadoxExpressionMatchService` 中 `"exprssion.matchesConstant"` 守卫键名拼写；新建 `ParadoxLanguageInjectionServiceTest`（验证带引号/非引号参数值切片、空白与操作符过滤、参数默认值注入、本地化富文本去引号切片与设置开关关闭分支）并同步验证 `Issue412Test` / `Issue418Test` / `Issue390Test`；同时将 `ParadoxGameManagerTest` 改造为 `@RunWith(Enclosed::class)` + 版本比较矩阵（后统一迁移至 `MatrixFailureCollector`）+ `PerGameType`（修复 `branchPath.isRegularFile()` 笔误并接入 `ChronicleAssume.includeLocalEnv()`），将 `ParadoxAnalysisServiceTest` 重组为 `@RunWith(Enclosed::class)`（剥离纯 provider 规则至无平台夹具的 `UnitTests`，保留需 EP 与应用服务的 `isIgnoredFile_*` 与 `getRootMetadata_localEnv` 于 `PlatformTests`），拆分 `ParadoxPsiServiceTest`、`ParadoxScriptedVariableSearchTest`（清理注释死代码）、`ParadoxSelectDslTest` 与 `ParadoxSelectDslSemanticTest` 混测方法，移除 `ParadoxTemplateExpressionTest` 依赖内置规则的 `Assume` 与 `dumpOnly` 用例并在 `ParadoxComplexExpressionTest` 默认静默 `renderAndPrintln()`，补充 `ParadoxImageServiceTest` `@After` 清理与 `analysis/` / `select/` / `ParadoxImageServiceTest` / `complexExpression/` 12 个测试类的 `// region ... // endregion` 分组，并在 `ParadoxScopeMatchServiceTest` / `ParadoxScopeMergeServiceTest` 显式仅注入初始化 `Vic3` 以锁定空自定义作用域前置条件；全部修改与新增文件通过 `ide_diagnostics` 检查且定向测试全绿。
- `2026-12-13`：完成全仓测试体系规范对齐与遗留修正——修订 [testing.md](../guidelines/testing.md)、`AGENTS.md`、`MatrixFailureCollector` KDoc 与本 ADR（§4.2 / §5），将全仓参数化及多 `ParadoxGameType` 遍历矩阵测试统一收口至 `MatrixFailureCollector`（`collectMatrixFailures`），移除全部残留 `@RunWith(Parameterized::class)` 与不必要的 `@RunWith(Enclosed::class)` 包装；将 `SpecialPathServiceTest`、`SpecialUrlServiceTest`、`ParadoxAnalysisServiceTest`、`ParadoxGameManagerTest` 中的多游戏类型/URL 遍历全面接入 `collectMatrixFailures`（外层统一 `ChronicleAssume` 门控，单款未安装游戏跳过不中断后续游戏，失败信息保留 `gameType.id`、URL 与 HTTP 状态码），恢复重构中遗漏的原有意注释与常量说明，并独立拆分新增 `SpecialPathServicePrintTest`、`SpecialUrlServicePrintTest`、`ParadoxAnalysisServicePrintTest` 与 `ParadoxGameManagerPrintTest` 专用诊断打印测试；全部修改与新增文件通过 `ide_diagnostics` 检查且定向测试套件全绿。
- `2026-12-13`：完成第 2 部分 Batch 2A（`lang` 根级 VFS/语言基础、`vfs/`、`editor/`、`highlighting/`、`folding/` 与非补全 `codeInsight/` 核心基础子包）高性价比补测——新增 27 个测试类（共 100 个测试用例）与 4 个 `src/test/testData/features/` 下独立 `.test.cwt` 规则夹具，分 3 笔本地提交落盘（`6352af6a6f`、`938edcd22e`、`c57ae42ad9`）；`ide_diagnostics` 检查全部新增测试文件零告警零错误，且定向 Gradle 测试套件 100/100 全绿。
- `2026-12-13`：完成第 2 部分 Batch 2B-1（`inspections/script/`、`overrides/OverrideForFileInspection`、`suppress/` 与核心 `fixes/`）高性价比补测——补齐 `script/common/`（9 类）、`script/event/`（2 类）、`script/statement/`（6 类含 `ModCommand` 校验）、`script/definitionInjection/`（2 类）、`script/inlineScript/`（4 类）、`script/scope/`（4 类）、`script/complexExpression/`（10 类）、`OverrideForFileInspectionTest`（1 类）、`suppress/`（3 类）、`fixes/`（6 类）与 `fixes/error/`（2 类）共 49 个测试类（156 个新增 `@Test` 用例），并在 `src/test/testData/features/inspections_script/` 下建立独立规则夹具；同步修复 `ParadoxConfigService` 与 `ParadoxInlineScriptService` 中的内联脚本递归/冲突状态传播、`ConflictingInlineScriptUsageInspection` / `RecursiveInlineScriptUsageInspection` 配置上下文预解析、`UnsupportedRecursionInspection` 间接递归谓词及 `ParadoxCsvInspectionSuppressor` 文件级抑制动作目标文件类型错误，分 3 笔本地提交落盘（`23e5777ff8`、`f91a9d0935`、`010e77e66f`）；`ide_diagnostics` 检查全部新增与改动 Kotlin 文件 0 问题，涵盖全套新增测试与 `ChronicleInspectionBasedSnapshotTest` 的定向 Gradle 校验（60 个测试类 / 221 个用例）全部通过。
- `2026-12-13`：完成第 2 部分 Batch 2B-2（`inspections/{localisation,csv}`、`fixes/navigation/` 与 `codeInsight/{documentation,generation,markers,hints}`）高性价比补测——补齐 `localisation/common/` 余下 12 类、`localisation/complexExpression/`（2 类）、`localisation/scope/`（3 类）、`csv/common/`（2 类）与 `fixes/navigation/`（3 类），补齐 `codeInsight/documentation/`（3 类）、`codeInsight/generation/`（1 类）、`codeInsight/markers/`（3 类覆盖 13 个行标记提供器与 `ParadoxGotoRelatedItem`）与 4 个传统提示测试类（覆盖 14 个 `ParadoxHintsProvider`），并将既有 13 个声明式内嵌提示测试扩展为语义与截断选项边界测试（共新增 33 个测试类 112 个新增 `@Test` 用例，13 个既有声明式提示测试类扩展至 47 个用例），同时在 `src/test/testData/features/` 下建立 `inspections_localisation_csv`、`codeInsight_markers`、`codeInsight_hints` 三个独立中性规则夹具；同步修复 `csv/common/UnmatchedFileInspection` 与 `script/common/UnmatchedFileInspection` 误继 `InlineScriptInspectionBase` 导致无视设置跳过检查（改回 `LocalInspectionTool`）、`CwtDocumentationManager.buildForValue` 将选项标志误判为 `element.isOptionValue()` 而非 `element.parent is CwtOptionComment` 及 `ParadoxLocalisationGenerationService.getLocalisationText` `FromLocale` 策略误用 `propertyValue?.text` 含双引号而非 `localisation?.value` 的 4 处底层缺陷，分 3 笔本地提交落盘（`b9417bc2b8`、`96f0266eb3`、`b9bccb5959`）；全部新增与改动 Kotlin 文件经 `ide_diagnostics` 检查均为 0 问题，定向 Gradle 回归（共 51 个测试类 / 174 个用例，含 `UnmatchedFileInspectionTest` 与 `ChronicleInspectionBasedSnapshotTest`）全部通过。
- `2026-12-13`：完成第 2 部分 Batch 2C-1（`manipulation/`、`refactoring/`、`actions/` 与 `intentions/`）高性价比补测——补齐 `manipulation/`（`ParadoxEventManipulationServiceTest`、`ParadoxSyntaxManipulationServiceTest`、`ParadoxScopeAwareManipulationServiceTest`、`ParadoxConditionalStatementManipulationServiceTest`、`ParadoxScopeCallStatementManipulationServiceTest` 共 5 类 30 用例）、`refactoring/`（5 个 `*InlineProcessorTest`、`ParadoxNameSuggestionProviderTest`、全部 5 个 `*RenameInputValidatorTest` 及 `IntroduceLocalScriptedVariableHandlerTest` / `IntroduceGlobalScriptedVariableHandlerTest` 共 13 类 39 用例）、`actions/`（`CopyPathFromEntryProviderTest`、`CopyPathFromRootProviderTest`、`CopySteamPageUrlProviderTest`、`ParadoxQualifiedNameProviderTest`、`CwtQualifiedNameProviderTest`、`ParadoxCreateDirectoryCompletionContributorTest`、`ParadoxEntryCreateDirectoryCompletionContributorTest` 与 `csv/` 两组行列操作测试共 9 类 27 用例）与 `intentions/`（`ParadoxCopyIntentionServiceTest`、三门语言 `CopyOnElementIntentionsTest`、`CopyLocalisationIntentionTest`、`CopyLocalisationFromLocaleIntentionTest` 与 `EvaluateInlineMathIntentionTest` 共 7 类 16 用例），同时在 `src/test/testData/features/intentions_copy/` 下建立独立中性规则夹具并在 `ParadoxCsvElementFactoryTest` 补充 `createSeparator` 回归用例（合计新增 34 个测试类 / 113 个新增 `@Test` 用例）；同步修复 5 个 `*InlineProcessor.findUsages` 在 `ReferencesSearch.search(...).process` 回调中误返回 `usages.add(...)` 导致首个重复命中后提前中止搜索、`ParadoxPsiService` 引入封装变量锚点搜索未下钻 `ParadoxScriptRootBlock`、`ParadoxScopeCallStatementManipulationService.canConvertToSafeForm` 局部 `gameType` 遮蔽参数、`IntroduceLocalScriptedVariableHandler.invokeAction` 模板替换整节点导致丢失前导 `@`，以及 `ParadoxCsvElementFactory.createSeparator` 单分号文本无法解析而抛出 `IncorrectOperationException` 的 5 处底层缺陷，分 3 笔本地提交落盘（`4724eae96c`、`9f9907da55`、`b0458d4c19`）；全部 44 个新增与改动 Kotlin 文件经 `ide_diagnostics` 检查均为 0 问题，定向 Gradle 回归（覆盖 `manipulation.*`、`refactoring.*`、`actions.*`、`intentions.*` 与 `ParadoxCsvElementFactoryTest`，共 64 个测试类 / 318 个用例）全部通过。
- `2026-12-13`：完成第 2 部分 Batch 2C-2 验收收口（第 2 部分高性价比补测至此阶段性完成）——补齐 `findUsages/`（4 个 `*FindUsagesProviderTest`、4 个 `*WordScannerTest` 与 `ParadoxFindUsagesHandlerFactoryTest` 共 9 类）、`usages/`（`CwtConfigUsageTypeProviderTest`、`ParadoxUsageTypeProviderTest` 与 3 个 `*FileStructureGroupRuleProviderTest` 共 5 类）、`navigation/`（`ChronicleChooseByNameUtilTest`、`NavigationElementsTest` 及全部 6 个 `*ChooseByNameContributorTest` 共 8 类）、`codeInsight/navigation/`（9 个 `Goto*HandlerTest` 与 `GotoSuperDefinitionActionHandlerTest` 共 10 类）、`hierarchy/`（`ParadoxHierarchyManagerTest`、`ParadoxCalleeHierarchyTreeStructureTest`、`ParadoxCallerHierarchyTreeStructureTest`、`ParadoxDefinitionHierarchyTreeStructureTest` 共 4 类）、`presentation/`（`ParadoxDefinitionPresentationServiceTest`、`ParadoxDefinitionPresentationUtilTest` 共 2 类）、`roots/`（`CwtConfigGroupLibraryTest`、`ParadoxLibraryTest` 共 2 类）、`listeners/`（`ParadoxUpdateSettingsOnRootInfoChangedListenerTest` 1 类）、`editor/`（2 个游戏类型通知提供器测试）、`util/`（`ParadoxFileManagerTest`、`ParadoxLocaleManagerTest`、`ParadoxNameValidatorsTest`、`ParadoxRecursionManagerTest`、`ParadoxTextColorManagerTest`、`ParadoxEvaluationServiceTest`、`ParadoxComplexExpressionEvaluatorTest` 与 `ParadoxLocalisationTextInlayRendererTest` 共 8 类），累计新增 51 个测试类（124 个 `@Test` 用例）与独立中性规则夹具 `src/test/testData/features/navigation_usages/.config/core/navigation_usages_test.test.cwt`（将 `ParadoxEvaluationServiceTest` 与 `ParadoxComplexExpressionEvaluatorTest` 从 `chronicle/.config` 彻底解耦）；排错修正 `ParadoxDefinitionPresentationUtilTest`（改用本地文件系统临时内容根使 `.dds` 支持 `toNioPath()`）、`CwtConfigSymbolChooseByNameContributorTest` / `CwtConfigUsageTypeProviderTest`（文件置于注入规则目录内以解析规则分组）、`ParadoxUsageTypeProviderTest`（按 `Stellaris` / `Vic3` 拆分游戏受限本地化富文本语法）、`ParadoxFindUsagesHandlerFactoryTest`（改在全局封装变量目录声明 `@shared_var`）、`ParadoxRecursionManagerTest`（使用合法脚本语法 `@[ ... ]`）与 `ParadoxEvaluationServiceTest`（验证命令参数内与非参数内 `|` 的语法边界）；同步修复 `ParadoxCalleeHierarchyTreeStructure` 遍历本地化子节点时误用 `ParadoxScriptPsiService.isStrictMemberContext` 过滤富文本（改按语言分派 `ParadoxLocalisationPsiService.isStrictRichTextContext`）及 `CwtConfigSymbolChooseByNameContributor` 误用 `CwtConfigTypes.ComplexEnum.id` 检索而非与索引一致的 `CwtConfigTypes.Enum.id`（并按 `CwtConfigManager.getConfigType` 精确筛选 `ComplexEnum`）的 2 处底层缺陷，分 3 笔本地提交落盘（`e8e69806d5`、`112237d5c7`、`581b4b61ae`）；全部新增与改动文件经 `ide_project_diagnostics` 检查 56 个文件 0 错误 0 告警，定向 Gradle 回归（全部 51 个新增类 124 个用例及 `CwtConfigSymbolSearchTest`，共 52 个测试类）100% 全绿通过。
- `2026-12-13`：完成第 2 部分独立对抗式复核整改——修复 `ParadoxScriptedEffectInlineActionHandler` / `ParadoxScriptedTriggerInlineActionHandler` 递归谓词与 `UnsupportedRecursionInspection` 不一致导致间接递归漏检的问题，并为 `CwtConfigContext` 新增 `hasInlineScriptRecursion()` / `hasInlineScriptConflict()` 显式封装（内部先 `getConfigs()`），同步替换内联脚本动作与两项内联脚本检查中的裸标志读取，补充未运行检查器时的递归识别回归测试；测试侧修正远端 URL 探测“连接失败即通过”的假绿语义、localEnv 用例零断言、`IncorrectSyntaxInspectionTest` 设置恢复、条件断言、多光标与“一对多”拆测、长测试类 region 分组、弱非空断言与 `*PrintTest` 仅打印定位；并对齐 ADR/roadmap/CHANGELOG 日期及 `MatrixFailureCollector` 迁移描述。全部改动文件通过 `ide_diagnostics` 且定向梯度回归全绿。
- `2026-12-13`：完成第 3 部分选择性补测 Batch 3A–3D（仅覆盖选定的 `scope/`、`match/`、`resolve/` 根包与 `resolve/util/`、`codeInsight/completion/` 及 `references/`，其余第 3 部分板块保持搁置）——Batch 3A `scope/`（`fa209e82a6`、`9c10d9476a`）新增 1 类 42 用例并修复动态作用域与推断作用域索引绑定缺陷；Batch 3B `match/`（`a5a9aaab43`、`2a8fc5c9ce`）新增 6 类 53 用例及 1 个 `OptimizerTest` 回归用例并修复子类型属性匹配顺序与 `StringSetOptimizer` 哈希驻留缺陷；Batch 3C `resolve/` + `codeInsight/completion/`（`8cba3e6c8d`、`ef1da1968b`、`06bc958259`、`74e1e98ae4`）新增 33 类 150 用例并修复参数上下文预检、条件块 PSI 变更与多处补全边界/过滤/`Stub` 父元素访问缺陷；Batch 3D `references/`（`cdfb312be8`、`e0c4c40c26`）新增 5 类 34 用例（覆盖四门语言 PSI 引用、复杂表达式节点引用、`CwtConfigSymbolPsiReference`、`ParadoxPathReference` 与 `ParadoxConstrainedPsiReference.canResolveFor`）并修复 `ParadoxEventManipulationService` 缺省 `project` 规则查找、`CwtConfigSymbolService` 重复收集类型表达式、`ParadoxComplexExpression.resolveByConfig` 遗漏 `ScriptValueReference` 分支及本地化概念命令重命名链路 3 处缺陷；Batch 3A–3D 合计新增 45 个测试类（280 个新增 `@Test` 用例）及 5 组独立中性规则夹具，全部新增与改动文件经 `ide_diagnostics` 零问题且定向回归全绿。

#### 后续评估与改进（第 1 部分复核遗留）

- `ParadoxLocalisationPsiService.isLocalisationLocaleLike`：全仓调用方（`ParadoxLocalisationLocaleCompletionProvider`、`ParadoxLocalisationNameCompletionProvider`）均传入 `parameters.position` 叶子，`nextSibling` 尾随判别分支对 `PROPERTY_KEY_TOKEN` 实际不可达；需在“简化删除”与“改按父节点重新实现尾随校验”之间做设计取舍，作为本轮唯一保留的语义/设计歧义项。
