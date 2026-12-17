# 测试体系治理、规范校准与覆盖率提升规划（v3.1.1）

> - 模块：测试与全仓覆盖度治理
> - 版本：`v3.1.1`
> - 日期：`2026-12-12`（最近更新：`2026-12-17`）
> - 状态：第 1–2 部分、第 3 部分选定板块补测、两轮审查/待评估定案整改及 `syntaxHighlighter` 专题优化已落地，待开展杂项清理、`A9` 数据集补齐与发版收尾
> - 标签：`testing` / `coverage` / `guidelines` / `refactoring` / `v3.1.1`
> - 现行规范：[testing.md](../guidelines/testing.md)
> - 调研基线：[core / base / model](../reports/report-test-coverage-core-base-model-3.1.1.md)、[inject](../reports/report-test-coverage-inject-3.1.1.md)、[config](../reports/report-test-coverage-config-3.1.1.md)、[语言基础设施](../reports/report-test-coverage-languages-3.1.1.md)、[images / extensions / integrations](../reports/report-test-coverage-extensions-integrations-3.1.1.md)、[ai](../reports/report-test-coverage-ai-3.1.1.md)、[lang 第 2 部分](../reports/report-test-coverage-lang-part2-3.1.1.md)、[lang 第 3 部分](../reports/report-test-coverage-lang-part3-3.1.1.md)

---

## 1. 动机与目的

随着 `Paradox Chronicle` 源码规模增长至约 27.2 万行（`src/main` 约 19.7 万行、`src/test` 约 7.2 万行 / 443 个测试文件），既有测试体系逐步暴露出几类积累性问题：

- **覆盖分布不均与局部盲区**：基础工具层（`core/`）与早期快照覆盖较为密集，而 `model/`、`config/` 匹配与选项元数据、`inject/` 运行期注入、`images/dds/info/`、部分语言编辑器特性以及 `lang` 下大量高复杂度子系统（如代码检查、重构、代码补全、PSI 引用、作用域求值、规则匹配与核心解析服务）长期缺乏直接测试或存在静默跳过与假绿风险。
- **测试粒度与夹具规范参差**：部分早期测试将多组互不相关的 `run { ... }` 场景塞入单个 `@Test`（一对多），部分纯单元测试误继承 `BasePlatformTestCase`，另有一些测试存在依赖执行顺序、直连宿主机路径或 `if (!hasEp()) return` 静默跳过隐患；此外，仓内混用着 `@RunWith(Parameterized::class)` 与矩阵失败收集两套机制。
- **历史死代码、测试数据耦合与规范尺度偏差**：`src/test/unused/` 与 `src/test/kotlin/icu/windea/pls/misc/` 混杂早期实验碎片，部分既有测试夹具同时承载多类展示/特征规则而不宜随意改造，同时 `testing.md` 对 `@see`、`ChronicleTestScope` 与组合矩阵测试的边界说明不够明确，容易导致机械化拆测或过度包装。

本 ADR 旨在：

1. 建立分三部分（`lang` 以外模块、`lang` 边界清晰子系统、`lang` 核心语义子系统）渐进推进的覆盖率盘点与补充总蓝图，将只读调研、规范核校、生产缺陷止血与分批补测解耦并集中跟踪进度。
2. 结合各阶段覆盖度调研暴露的真实缺陷与误报，核校并统一全仓测试规范（`@see`、`ChronicleTestScope`、一对一粒度、`MatrixFailureCollector` 与 `*PrintTest`）。
3. 通过系统性补测将散落在 `psi`、`config`、`match`、`scope`、`resolve`、`completion`、`references`、`inspections` 与 `refactoring` 等链路的隐蔽生产缺陷暴露并固定为回归契约，同时清晰沉淀待人工审查的后续修订、未决设计边界与版本收尾安排，为后续 `v3.1.2+` 索引优化与架构重构建立稳固基线。

---

## 2. 任务范围与总体方法

### 2.1 三阶段总体划分

- **第 1 部分（`lang` 以外全部模块）**：覆盖根级 `Chronicle*.kt`、`core`、`base`、`model`、`inject`、`config`、`cwt`、`script`、`localisation`、`csv`、`images`、`extensions`、`integrations` 与 `ai`。本部分 6 组只读调研、主要缺陷修复、离线高性价比补测、`ai` 测试数据重构、规范统一与对抗式复核整改已全部完成。
- **第 2 部分（`lang` 边界清晰子系统，656 生产 `.kt`）**：覆盖 `lang` 根级 `*.kt`、`actions/`、`intentions/`、`inspections/`、`fixes/`、`editor/`、`highlighting/`、`folding/`、`diff/`、`findUsages/`、`hierarchy/`、`navigation/`、`presentation/`、`projectView/`、`usages/`、`manipulation/`、`refactoring/`、`tools/`、`util/`、`listeners/`、`roots/`、`vfs/`、`ui/` 及 `codeInsight/` 下除 `completion/` 外的全部子包（含 `color/`、`documentation/`、`generation/`、`highlighting/`、`hints/`、`markers/`、`navigation/`、`parameterInfo/`、`template/`、`type/`）。本部分高性价比及较明确补测、对抗式复核整改与预发布回归验证已全部完成。
- **第 3 部分（`lang` 核心语义与深水区子系统，406 生产 `.kt`）**：覆盖 `analysis/`、`data/`、`type/`、`codeInsight/completion/`、`index/`、`search/`、`select/`、`injection/`、`match/`、`overrides/`、`psi/`、`references/`、`resolve/`（含 `complexExpression/` 与 `util/`）及 `scope/`。结合第 3 部分覆盖度基线与夹具耦合边界，本版本采取**选择性推进**策略：
  - **本轮已选定并落地补测**：前置修复 `injection/`、`analysis/`、`psi/`、`select/` 等主要问题后，分 4 批补充了可完全脱离既有受控夹具的 5 个核心高性价比板块——`scope/`、`match/`、`resolve/` 根包与 `resolve/util/`、`codeInsight/completion/` 及 `references/`（含脚本与本地化复杂表达式节点 PSI 引用）。
  - **本轮保持冻结或延后评估**：`chronicle/` 关联展示夹具、`index/`、`search/`、`inlayHints/`、`evaluators/`、`renderers/` 已有镜像夹具，以及其余未纳入本轮的 `analysis/` 缺口、`data/`、`type/`、`injection/` 边缘分支、`overrides/` 余项与 `psi/` 余项均留待后续版本按需收束。

### 2.2 明确排除与控制边界

- **`ep/` 模块**：不单独为 `icu.windea.pls.ep` 编写脱离调用链的空泛测试，优先通过实际调用点与扩展实现所在模块的集成测试覆盖（部分独立可测匹配器与上下文提供器已在所属调用链回归中覆盖）。
- **根级 `tools/` 模块（`icu.windea.pls.tools`）**：规则生成器存在较多历史结构待重构之处，暂不纳入本轮补测范围，留待后续专题改造（注意区分已于第 2 部分完成离线化与 `*PrintTest` 拆分的 `lang/tools/`）。
- **`expression/` 根包**：目前仅作占位保留，核心复杂表达式位于 `lang/resolve/complexExpression/`，第 3 部分中已从 `references/` 与 `completion/` 侧补充其引用与补全覆盖。
- **高 UI 胶水子包**：`lang` 模块下重度依赖 Swing 弹窗与编辑区交互的 `ui/`、`diff/` 与 `projectView/` 维持低投入边界，不强求编写脆弱的 UI 模拟测试。
- **既有夹具隔离边界**：涉及特定展示快照目录（如 `src/test/testData/chronicle/`）及相关成套特征夹具（如 `features/index/`、`features/inlayHints/`）保持只读冻结，不在常规补测中擅自修改其结构或内容；本轮第 2、第 3 部分新增测试统一采用内联文本或在 `src/test/testData/features/` 下新建独立中性规则目录。

### 2.3 工作流方法

每个阶段严格按以下闭环推进：

1. **只读调研与快照归档**：分模块开展静态语义检索与逐文件盘点，输出只读覆盖度调研报告至 `documents/notes/reports/`。
2. **评审核校与梯度排期**：结合报告识别规范偏差、生产缺陷与投入产出比分层，更新本 ADR 任务清单。
3. **分批实施与定向验证**：按模块边界小步修复与补测，通过 `ide_diagnostics`（零问题）与定向 `./gradlew test --tests ... --no-daemon --console=plain` 验证后独立拆分提交（`[fix]` 与 `[test/...]` 分离）。
4. **独立对抗式复核与预发布验证**：在阶段节点开展独立对抗式审查、修复确定性或 CI 暴露问题，并视需要推进预发布构建验证。
5. **人工审查与收尾决策**：对本轮伴随测试暴露并修复的生产代码改动开展人工审查与探讨，决策未决边界问题并完成清理后正式发版。

---

## 3. 现状概述（三部分盘点基线与推进全貌）

### 3.1 第 1 部分盘点基线（2026-12-12）

第 1 部分全部 6 组只读覆盖度调研已于 `2026-12-12` 完成并归档至 `documents/notes/reports/`（[reports.md](../reports.md)）：

| 调研分组 | 生产规模 | 初始测试规模 | 初始核心现状与关键发现 |
| --- | --- | --- | --- |
| `core` / `base` / `model` / 根级 | 357 `.kt` | 113 测试类（1,141 `@Test`）+ `misc/` 6 类 | `core/` 可测逻辑覆盖超 85%，留有 `math/evaluateOrNull`、`accessor/`、`psi/PsiService` 与 `DocumentationBuilder` 等缺口；`base/` 缺 `settings`、`help`、`data` 专项单测；`model/` 零专项测试（21 含逻辑文件空白，85 纯载体无需测）；发现包落位错位 3 处及 `ChronicleSqliteServiceTest` 过重继承。 |
| `inject`（已先期试水清理） | 39 `.kt`（41 `<codeInjector>`） | 7 测试类（33 `@Test`） | 已直接移除未使用的 `ForPropertyKey` 与 `ForPropertyValue` PSI 注入器；41 个注入器仅 1 个有专用测试，且单元测试模式下未触发 `CodeInjectorLifecycleListener` 导致下游未实测字节码注入。 |
| `config` | 144 `.kt`（51 载体 / 93 逻辑） | 24 专项类（300 `@Test`） | 直接覆盖 18/93（~19.4%）；`option/` 与 `scopes/` 零直接测试；`CwtConfigMatchService`、`CwtConfigInlineService`、`CwtConfigManipulationService` 合并矩阵与 3 个属性评估器空白；`CwtTemplateExpressionTest` 存在 11 处 `if (!hasEp()) return` 假绿隐患。 |
| `cwt` / `script` / `localisation` / `csv` | 338 手工文件（含 `.bnf`/`.flex`） | 37 直接类（442 活跃 `@Test` + 2 注释死测试） | 编辑器侧 `wordSelection`/`Mover`/`QuoteHandler`/`EnterHandler`/`BraceMatcher`/`StructureView`/`ElementFactory` 与 `ParadoxLocalisationSmartEnterProcessor`/`ParadoxCsvHighlightingAnnotator` 空白；静态审计直接抓出 9 处 P0/P1 生产缺陷及 `cwt.editor.worldSelection` 包名拼写错误。 |
| `images` / `extensions` / `integrations` | 143 `.kt`（34 载体 / 16 高 UI 胶水） | 29 测试类（225 `@Test`） | 46 个离线可测逻辑文件空白，集中于 `images/dds/info/`、`integrations/lints/` 离线解析与校验（含 `Eu5`/`Hoi4`）、`ImageRenderService`/`ImageService`/`ImageToolService` 并发守卫、`extensions/markdown/` 遗漏点与 `extensions/diagram/` 模型；`ImageToolProviderExternalTest` 误将内置策略锁进外部工具门控、`ImageFormatConversionTest` 缺 `ImageContext.init()`。 |
| `ai` | 99 `.kt`（33 载体 / 12 高 UI 胶水） | 14 测试类（94 `@Test`）+ 23 夹具 | 离线盲区集中在 `dialects/`、`AiSettingsOperations` 与 `AiCredentialManager`、`AiTokenEstimator`/`AiErrorParser`/`*StreamDecoder` 及传输/管理器故障分支；`HOI4_LOCALISATION` 描述符与语料（图标特征）不同步；`stellaris_localisation/` 待扩充同文件多分组混排样本并清理旧夹具。 |

### 3.2 第 2 部分盘点基线（2026-12-12）

`lang` 第 2 部分只读覆盖度调研（[report-test-coverage-lang-part2-3.1.1.md](../reports/report-test-coverage-lang-part2-3.1.1.md)）共盘点 `656` 个生产 `.kt` 文件，初始仅存在 `90` 个直接测试类（`692` 个 `@Test`），8 个子包已有直接测试、16 个子包/根包直接测试为零：

- **初始集中盲区**：`actions/`、`fixes/`、`editor/`、`highlighting/`、`folding/`、`findUsages/`、`hierarchy/`、`navigation/`、`usages/`、`listeners/`、`roots/`、`vfs/`、根级 `*.kt` 以及 `codeInsight/` 下除 13 个声明式内嵌提示之外的 10 个子包（`color/`、`documentation/`、`generation/`、`highlighting/`、`markers/`、`navigation/`、`parameterInfo/`、`template/`、`type/` 与 14 个传统提示提供器）均为零直接测试；`inspections/script/` 与 `inspections/localisation/`、`manipulation/`、`refactoring/inline/` & `actions/` 与 `util/` 余项存在大面积缺口。
- **本轮推进后**：在 Phase 8–10 中累计新增 **194** 个测试类、**605+** 个新增 `@Test` 用例（并扩展既有 13 个声明式提示测试至 47 个用例），同时在 `Phase 8–10` 顺带修复多批底层缺陷并通过预发布云端 CI 验证。

### 3.3 第 3 部分盘点基线与选定补测推进（2026-12-12 – 2026-12-13）

`lang` 第 3 部分只读覆盖度调研（[report-test-coverage-lang-part3-3.1.1.md](../reports/report-test-coverage-lang-part3-3.1.1.md)）共盘点 `406` 个生产 `.kt` 文件，初始仅存在 `48` 个直接测试类（`541` 个 `@Test`，其中 11 个 `*SearchTest` 物理落位于 `index/`）及若干跨包 `issues/` 间接覆盖：

- **初始核心缺口**：`scope/ParadoxScopeService`（621 行）0 直接测试；`match/` 仅 `ParadoxTemplateMatchServiceTest`（7 用例）；`resolve/` 根包 30 文件与 `resolve/util/` 4 工厂仅 `ParadoxMemberServiceTest`（52）与 `ParadoxImageServiceTest`（11）有直接测试；`codeInsight/completion/`（44 文件）与 `references/`（38 文件）均为 0 直接测试；另有 `injection/` 存在 2 处未暴露的文本切片缺陷。
- **本轮推进后**：在 Phase 8 与 Phase 11 中先修复 `injection/` 缺陷并落地 `ParadoxLanguageInjectionServiceTest`，随后针对上述 5 个选定板块分 4 批累计新增 **45** 个测试类、**278** 个新增 `@Test` 用例（`scope/` 增至 92 `@Test`、`match/` 增至 60 `@Test`、`resolve/` 根包与 `util/` 增至 311 `@Test` 含 `complexExpression/`、`codeInsight/completion/` 达 59 `@Test`、`references/` 达 34 `@Test`），并同步修复 5 批生产实现缺陷；`index/`、`search/`、`chronicle/`、`inlayHints/`/`evaluators/`/`renderers/` 与其余子包保持冻结或留待后续版本收束。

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

经核查，仓库内原存在 `src/test/unused/`（14 个早期废弃/暂存文件）与 `src/test/kotlin/icu/windea/pls/misc/`（6 个技术实验与原型文件：`ByteBuddyTest1/2`、`ColorConversionTest`、`FastTypeCheckTest`、`LambdaTest`、`SortedSetTest`）。这类文件虽有一定历史参考价值，但长期不参与维护或脱离主线语义，不应继续留在日常开发分支并干扰测试覆盖统计。

决定采用**独立只读归档分支方案**：

1. 将包含 `src/test/unused/` 与已归拢进 `src/test/unused/icu/windea/pls/misc/` 的快照切出为独立分支 `archive/unused-tests`（基线提交 `3f63023735`）并推送到远程仓库保留。
2. 该归档分支定位为只读历史快照，后续不向主干或开发分支合并。
3. 在 `dev/3.1.1-dev` 及后续活跃分支中直接删除 `src/test/unused/` 与 `src/test/kotlin/icu/windea/pls/misc/` 两个目录。

### 4.4 第 3 部分选择性补测与独立夹具隔离决策

在进入第 3 部分补测前对既有多组测试夹具的耦合情况进行核对后，确立以下隔离策略：

- **独立中性规则夹具解耦**：所有第 3 部分新补测均不得沿用 `markRootDirectory("chronicle")` 或继续向 `features/index/`、`features/inlayHints/` 追加规则与文件；统一改为全内联文本或在 `src/test/testData/features/` 下按板块新建独立中性目录（如 `scope_service/`、`match_service/`、`resolve_service/`、`completion/`、`references/`）。
- **版本内选择性收口边界**：优先落位无夹具主题耦合且作为语义基础设施最核心盲区的 5 个板块（`scope/`、`match/`、`resolve/` 根包与 `resolve/util/`、`codeInsight/completion/`、`references/`）；其余强依赖既有特定主题夹具或主题归属尚未最终收束的板块（如 `index/`、`search/`、`chronicle/`、`inlayHints/`、`evaluators/`、`renderers/` 等）留待后续版本专题规划后再行处理。

---

## 5. 任务计划与阶段性执行清单

### Phase 0：调研基线、规范底座与历史代码清理

- [x] `inject` 试水调研与冗余 PSI 代码注入器（`ForPropertyKey`、`ForPropertyValue`）移除（`6e73550641`、`ecc97be030`）。
- [x] 完成第 1 部分其余 5 组只读覆盖度调研并更新 `reports.md` 索引（`c797653cd6`）。
- [x] 修订 [testing.md](../guidelines/testing.md) 与 `AGENTS.md`，创建并索引本 ADR。
- [x] 切出并推送只读快照分支 `archive/unused-tests`（`3f63023735`），随后在 `dev/3.1.1-dev` 删除 `src/test/unused/` 与 `src/test/kotlin/icu/windea/pls/misc/`。

### Phase 1：第 1 部分拼写错误修正

- [x] 将 `src/main/kotlin/icu/windea/pls/cwt/editor/worldSelection/` 包名及 5 个实现类声明重构为 `icu.windea.pls.cwt.editor.wordSelection`，同步更新 `src/main/resources/META-INF/chronicle-cwt.xml` 注册与相关注释/引用（`a338306232`）。
- [x] 全仓复核 `script`、`localisation`、`csv` 同类包名、注册项及测试类 KDoc 笔误，并修正 `ChronicleDataPathService.lintResultsPath` KDoc 路径笔误（`a338306232`、`bd0c5c053c`）。

### Phase 2：第 1 部分错位问题修正

- [x] 修正测试包落位错位：`core/DelegatedIconTest` 与 `UiExtensionsTest` 迁至 `core/ui/`，`core/op/OptionProviderTest` 对齐至 `core/options/`（`e1ee23bfde`）。
- [x] 修正基类与门控错位：移除 `base/io/ChronicleSqliteServiceTest` 的 `BasePlatformTestCase` 继承，下沉 `ImageToolProviderExternalTest` 外部工具门控，将四门语言 `*CommenterTest` 剥离纯静态单测（`56550c14cf`）。
- [x] 修正风格与路径约定不一致：统一 `ChronicleIcons.Nodes` 前导 `/` 路径风格，统一全仓 9 处 `@TestDataPath("\$CONTENT_ROOT/testData")`（`bd0c5c053c`）。
- [x] 核校并修正 `core`/`base`/`inject`/`config`/语言模块/`images`/`extensions/markdown`/`ai` 测试类 `@see` 标注及 `AiProviderRequestsAndModelsTest` 区域注释错位（`a952619b67`）。

### Phase 3：第 1 部分明显/严重的 BUG 与生产缺陷修复

- [x] 修复 `ParadoxCsvElementFactory.createColumn` 无限递归、`ParadoxCsvRowRemover.removeLineEnd` 误删改目标行、`CwtImplementationTextSelectioner` / `ParadoxScriptImplementationTextSelectioner` 结束偏移错误及 `ParadoxScriptElementFactory` 工厂实现缺陷（`8c051fdccf`）。
- [x] 修复 `ParadoxLocalisationPsiImplUtil` 与 `ParadoxLocalisationFoldingBuilder` 概念命令文本占位符条件反转、`ParadoxLocalisationPsiService` 相邻元素误检、`ParadoxLocalisationLocaleStub.toString()` 类名笔误、`ParadoxScriptConditionalExpression.getPresentableText` `NOT_SIGN` 误写、`ParadoxScriptTokenSets` 重复条目与 `ParadoxScriptLexerFactory.registerLiteralLexer` 词法器误用（`1d266164ed`）。
- [x] 修复 `StellarisTechTreeDiagramSettings` 状态保持错误、`CwtConfigMatchService` 缺失 `CwtLocalisationCommandConfig::class.java`、`CwtRowConfigAttributesEvaluator` 空结果误比较、`CwtLinkConfig.doResolve` 误用 `apply`、`CwtOptionMetadataService` 将 `"inherit"` 误设为 `primary`、`CwtDataTypeSets.Expandable` 重复条目与 `ImageRenderService.renderImage` 同目标路径并发互斥（`b6b4afa112`、`455abc0027`）。

### Phase 4：第 1 部分测试隐患消除与矩阵基础设施

- [x] 移除 `CwtTemplateExpressionTest` 中 11 处 `if (!hasEp()) return` 静默假绿守卫，改为硬性扩展断言与平台夹具暴露（`0421b09550`）。
- [x] 为 `ImageFormatConversionTest` `@Before` 补充 `ImageContext.init()` 并统一补齐临时目录清理；解耦 `ChronicleDataPathServiceImpl` 宿主机路径、修复 `FlowExtensionsTest` 重复输入并清理死注释测试代码（`9c4625cdcc`、`0421b09550`）。
- [x] 在 `icu.windea.pls.test` 下实现轻量延迟统一报错辅助工具 `MatrixFailureCollector`（含 `MatrixFailureCollectorTest` 自测）并完成重夹具矩阵测试试点接入（`9c4625cdcc`）。

### Phase 5：第 1 部分高性价比离线补测

- [x] Batch 5A `model/` 零测试破冰：为 21 个含核心逻辑的文件补齐纯单元测试（`a89df92bf6`）。
- [x] Batch 5B `base/` 纯逻辑补齐：覆盖 `ChronicleHelpProvider`、`ChronicleJsonService`、`ChronicleSettings` 与 `ChronicleProfilesSettings`（`ca44a0703e`）。
- [x] Batch 5C `ai/` 离线核心补齐：覆盖 `dialects/`、`AiProviderSupport`、`AiSettingsOperations`、`AiCredentialManager`、`AiTokenEstimator`、`AiErrorParser`、`*StreamDecoder`、`AiHttpTransport` 与 `audit/`（`362b1b1cca`）。
- [x] Batch 5D `images/` 与 `integrations/` 离线核心补齐：覆盖 `images/dds/info/`、`integrations/lints/`、`Image*Service` 守卫与 `TranslationToolService`（`56703267b9`）。
- [x] Batch 5E `core/` 与 `config/` 高优先级补测：覆盖 `core/math/`、`core/accessor/`、`core/match/`、`core/psi/`、`DocumentationBuilder` 与 `config/` 匹配、选项元数据、操纵/内联及属性评估器（`50e1c9d4be` 序列）。

### Phase 6：`ai` 模块测试数据改进与重构

- [x] 清理旧 `wilderness` 夹具及测试依赖，将 `src/test/testData/ai/stellaris_localisation/` 扩充重构为 28 条同文件 4 分组混排结构，补齐支撑定义、第三语言参考与 `HOI4_LOCALISATION` 富文本特征校验。

### Phase 7：第 1 部分收口、结构规范化与对抗式复核整改

- [x] 第 1 部分中低优先级补测（Batch 7A-1 / 7A-2）：补齐四门语言编辑器核心处理器与边缘快照、`configGroup/` 生命周期与 `delegated/`/`detached/`/`internal/`/`extended/` 解析器、`extensions/markdown/` 遗漏点与 `extensions/diagram/` 可测模型（`60a0e3446d`、`d11d1ddfe4`）。
- [x] 既有测试结构规范化（Batch 7B-1 / 7B-2）：拆分显著“一对多”测试、补齐长测试类 `// region ... // endregion` 与有效 `@see` 标注，并解耦 `CwtConfigServiceTest` 纯单元测试（`d5c65d033b` 等）。
- [x] 第 1 部分独立对抗式复核整改与补落实：加固图片服务失败不误删旧目标的原子落位、`TigerLintResult.fromPath` 路径归一化、SSE `retry:` 非法值保留与 `MatrixFailureCollector` 逃逸异常保留；新增 `AiHttpTransportEdgeTest` 超时回归、`inject/` 全链路与 `fix/*` 装配覆盖并清理 `src/test/unused` 失效源集（`668679c8df`、`359fa74a24` 等）。

### Phase 8：第 2、第 3 部分只读调研、主要问题治理与规范全仓统一

- [x] 完成 `lang` 第 2 部分（656 生产 / 90 测试类 / 692 `@Test`）与第 3 部分（406 生产 / 48 测试类 / 541 `@Test`）只读覆盖度调研并更新 `reports.md`（`e796197ec6`）。
- [x] 第 2 部分主要问题集中修复与规范治理：修复 `ParadoxLocalisationCodeInsightContextFactory`、`ReplaceScriptedVariableReferenceWithResolvedValueIntention`、`SpecialPathServiceImpl.resolveSteamPathFromRegistry`、`ParadoxLocalisationArgumentManager` 与 `ParadoxMarkerManager` 等缺陷，完成 `tools/` 离线断言与门控隔离、6 个“一对多”拆分及 14 个长类 `// region`（`36300934bf`、`a1eb660e09`）。
- [x] 第 3 部分主要问题集中修复与前置治理：修复 `ParadoxLanguageInjectionService` 两处文本切片缺陷与 `ParadoxExpressionMatchService` 守卫键名拼写，新增 `ParadoxLanguageInjectionServiceTest`；重构 `ParadoxGameManagerTest`（修 `branchPath.isRegularFile()`）、`ParadoxAnalysisServiceTest` 与 `ParadoxPsiServiceTest` / `ParadoxScriptedVariableSearchTest` / `ParadoxSelectDsl*Test`，静默冗余控制台输出并补齐清理与 `// region`（`606b9b1b31` 等）。
- [x] 全仓矩阵测试规范统一与 `*PrintTest` 拆分：废除 `@RunWith(Parameterized::class)` 双轨制，全仓统一迁至 `MatrixFailureCollector`（移除全部 15 处 `Parameterized` 用法），恢复原有意注释并将诊断打印独立拆为 4 个 `*PrintTest`（`05cedaedfa` 序列）。

### Phase 9：第 2 部分高性价比及较明确补测

- [x] Batch 2A（`lang` 根级与编辑器/高亮/折叠/`codeInsight` 基础）：补齐根级 VFS/类型重载、`vfs/`、`editor/`、`highlighting/`、`folding/` 与 `codeInsight/{color,highlighting,parameterInfo,type,template}/` 共 27 个测试类（100 `@Test`）与 4 个中性 `.test.cwt`（`6352af6a6f`、`938edcd22e`、`c57ae42ad9`、`1ebd1c9372`）。
- [x] Batch 2B-1（`inspections/script`、`overrides/`、`suppress/` 与核心 `fixes/`）：补齐 `inspections/script/` 7 个子包、`OverrideForFileInspection`、3 项 `InspectionSuppressor` 与核心 `fixes/`/`fixes/error/` 共 49 个测试类（156 `@Test`），顺带修复内联脚本递归/冲突检测、间接递归判别与 CSV 抑制等 6 处问题（`23e5777ff8`、`f91a9d0935`、`010e77e66f`、`bcdc56be6b`）。
- [x] Batch 2B-2（`inspections/{localisation,csv}`、`fixes/navigation/` 与 `codeInsight/{documentation,generation,markers,hints}`）：新增 33 个测试类（112 `@Test`）并扩展 13 个声明式提示测试至 47 用例，顺带修复 `UnmatchedFileInspection` 基类、CWT 选项标志分派与 `FromLocale` 去引号等 4 处缺陷（`b9417bc2b8`、`96f0266eb3`、`b9bccb5959`、`02651580c4`）。
- [x] Batch 2C-1（`manipulation/`、`refactoring/`、`actions/` 与 `intentions/`）：新增 34 个测试类（112 `@Test` + `ParadoxCsvElementFactoryTest` 1 回归），顺带修复 5 个 `*InlineProcessor.findUsages` 提前中止搜索、`ParadoxPsiService` 锚点下钻、`canConvertToSafeForm` 遮蔽、`IntroduceLocalScriptedVariableHandler` 丢失 `@` 与 `ParadoxCsvElementFactory.createSeparator` 5 处缺陷（`4724eae96c`、`9f9907da55`、`b0458d4c19`、`97e118b25d`）。
- [x] Batch 2C-2（`findUsages/`、`usages/`、`navigation/`、`codeInsight/navigation/`、`hierarchy/`、`presentation/`、`roots/`、`listeners/`、`editor/` 与 `util/` 余项）：新增 51 个测试类（124 `@Test`）及中性夹具 `features/navigation_usages/`，顺带修复 `ParadoxCalleeHierarchyTreeStructure` 与 `CwtConfigSymbolChooseByNameContributor` 2 处缺陷，第 2 部分补测至此阶段性收口（`e8e69806d5`、`112237d5c7`、`581b4b61ae`、`63ffaf1a67`）。

### Phase 10：第 2 部分对抗式复核整改与阶段性预发布验证

- [x] 第 2 部分独立对抗式复核整改（DeepSeek）：修复 `ParadoxScriptedEffectInlineActionHandler` / `ParadoxScriptedTriggerInlineActionHandler` 间接递归漏检，新增 `CwtConfigContext.hasInlineScriptRecursion()` / `hasInlineScriptConflict()` 显式封装及回归测试，并完成远端探测/localEnv 门控、设置恢复、条件断言、多光标与一对多拆分、`// region`、`*PrintTest` 纯打印收敛及文档日期同步（`54362b1e8f`、`c65b85b4cc`、`97a783e6d3`）。
- [x] 阶段性推送与 `v3.1.1-dev` 预发布更新：定位并修复 CI 暴露的 `Issue459Test` 类加载器顺序隔离（`39b648e5f2`）与 `ImageRenderServiceGuardsAndCoalescingTest` 取消竞态（`25ed96db00`），本地全量 `./gradlew test` 与云端 `GitHub Release`（Run `49034424480`）/ `Build`（Run `49034419080`）全绿通过并更新 `v3.1.1-dev` 预发布产物。

### Phase 11：第 3 部分选择性高性价比补测

- [x] Batch 3A（`scope/`）：新增 `ParadoxScopeServiceTest`（42 个 `@Test`）与独立中性夹具 `src/test/testData/features/scope_service/.config/core/scope_service.test.cwt`（`9c10d9476a`）；同步修复 `ParadoxScopeService` 动态作用域解析、`ParadoxDefinitionInferredScopeContextProviders` 索引项 `bind`、`ParadoxMergedIndexOptimizers` 独立 `if` 判断及 `CwtConfigVisitorManager`/属性评估器 `alias` 子名遍历缺陷（`fa209e82a6`）。
- [x] Batch 3B（`match/`）：新增 6 个匹配服务测试类（53 个 `@Test`）与 `OptimizerTest` 回归用例（+1）及独立中性夹具 `src/test/testData/features/match_service/.config/core/match_service.test.cwt`（`2a8fc5c9ce`）；同步修复 `ParadoxConfigMatchService` 子类型属性块遍历顺序与 `isAliasEntry` 前置判别，以及 `Optimizers.StringSetOptimizer` 哈希驻留覆盖大小写不敏感集合缺陷（`a5a9aaab43`）。
- [x] Batch 3C-1（`resolve/` 根包与 `resolve/util/`）：新增 28 个测试类（89 个 `@Test`）与独立中性夹具 `src/test/testData/features/resolve_service/.config/`（`ef1da1968b`）；同步修复 `ParadoxParameterSupports` 反转 `isContext` 预检守卫及 `ParadoxParameterContextService` 遍历期修改 PSI 导致破坏 `WalkingState` 的缺陷（`8cba3e6c8d`）。
- [x] Batch 3C-2（`codeInsight/completion/`）：新增 5 个补全测试类（59 个 `@Test`）覆盖四门语言与复杂表达式链式/不完整模式补全及独立中性夹具 `src/test/testData/features/completion/.config/`（`74e1e98ae4`）；同步修复 5 处 `InsertHandler`/工厂 EOF 越界、`completeOnlyScopeIsMatched` 条件反转、`ParadoxLocalisationTextIconCompletionProvider` 错转型、`ParadoxNegatedDynamicValueNode` 残尾、`ParadoxComplexExpressionCompletionManager` `not(...)` 偏移与动态前缀、`CwtModelConfigGroupPostProcessor` `variable` 登记、`ParadoxScriptStubFactory` 非文件桩访问 `psi` 及 `ParadoxParameterSupportFactory` `*/-` 父级匹配共 12 处生产问题（`06bc958259`）。
- [x] Batch 3D（`references/`）：新增 5 个引用测试类（34 个 `@Test`）覆盖四门语言 PSI 引用、复杂表达式节点引用、`CwtConfigSymbolPsiReference`、`ParadoxPathReference` 与 `canResolveFor` 及独立中性夹具 `src/test/testData/features/references/.config/`（`e0c4c40c26`）；同步修复 `ParadoxEventManipulationService` 缺省 `project` 规则查找、`CwtConfigSymbolService` 重复收集类型表达式、`ParadoxComplexExpression.resolveByConfig` 遗漏 `ScriptValueReference` 分支及本地化概念命令重命名链路 3 处缺陷（`cdfb312be8`）。

### Phase 12：人工后续修订、清理收尾与正式发版

- [x] **后续修订（`TODO [review]` 审查定案与首轮集中整改）**：依据 [report-review-items-3.1.1.md](../reports/report-review-items-3.1.1.md) 第 6 节定案，分批落地 `A1`–`A5`、`A8`、`A10`、`B1`–`B7` 与 `C1-1`–`C1-5`（含注释补强、分层收拢、钩子下沉与回归测试补充），并将全部已决源码/测试审查注释转化为多行 `NOTE 3.1.1` 备忘注释。
- [x] **后续评估项决策**：依据 [report-deferred-evaluations-3.1.1.md](../reports/report-deferred-evaluations-3.1.1.md) 第 4 节维护者定案完成全部待评估项处置分级与首轮等级 A/B/C 落地——完成核心 1a（`ParadoxParameterSupportFactory.kt` 管道符扣减引号偏移与前置插值坐标对齐）及 AI ADR #4（`JsonService.resolveFormat` 条件设置 `prettyPrintIndent`）修复与回归测试，采纳核心 1b、第 2 部分门控/UI 边界、AI ADR #2/#5/#6 及 Part 1 极小边缘全部等级 B 保持现状裁定并补充 `NOTE 3.1.1` 留痕，并将核心 1c（`ParadoxExpressionService.getExpressionOffset` 转义引号偏移映射）记为纯粹 `TODO [review]`（不绑定 `[complex-expression-refactor]`）；其余冻结板块与 `A9`（扩充 `vic3`/`hoi4` 本地化 AI 数据集）均维持延后至 `v3.1.2+` 或单独专题处理。
- [ ] **后续杂项清理与测试数据整理**：由维护者开展杂项细节清理与少数既有测试数据整理。
- [x] **`syntaxHighlighter` 清理与优化**：已另立专题落地（`A6 & A7`），新增 `TokenHighlightsBuilder` 并将四门语言 `*SyntaxHighlighter` 从 `when` 重构为 `Constants.ATTRIBUTES` 查表，移除全部 4 个 `*HighlighterColorSets.kt` 并补充 `TokenHighlightsBuilderTest` 与 4 个 `*SyntaxHighlighterTest` 冒烟测试（参见 [syntax-highlighter-optimization-v3.1.1.md](syntax-highlighter-optimization-v3.1.1.md)）。
- [ ] **版本收尾与正式发版**：统一梳理 `CHANGELOG.md` 的 BUG 修复描述并核销第 23–24 行测试条目，更新 `roadmap/v3.1.1.md` 状态，完成全量构建验证后合入 `master` 并生成 `v3.1.1` 正式版 Release。

---

## 6. 后续评估与改进

本节集中存放测试体系治理与补测过程中已发现并记录、但尚未真正处理或做出最终设计决策的事项，按模块阶段划分以供后续版本或收尾决策参考。

### 6.1 第 1 部分遗留事项

- **`ParadoxLocalisationPsiService.isLocalisationLocaleLike` 不可达分支（已于 `2026-12-17` 落地解决）**：全仓调用方（`ParadoxLocalisationLocaleCompletionProvider`、`ParadoxLocalisationNameCompletionProvider`）均传入 `parameters.position` 叶子节点，原 `nextSibling` 检查对 `PROPERTY_KEY_TOKEN` 恒为 `null`；现已替换为 `nextLeaf(true)`（跳过零长度 `PsiErrorElement` 占位节点）并补充 `WHITE_SPACE` 含 `isExactLineBreak()` 的行尾边界早退（避免跨行误检下一行），同步修正 `ParadoxLocalisationPsiServiceTest` 误判断言并补齐行首未写值正例。

### 6.2 第 2 部分遗留事项

- **本地路径与远端探测门控边界（已裁定保持现状）**：经 [report-deferred-evaluations-3.1.1.md](../reports/report-deferred-evaluations-3.1.1.md) 核验与维护者定案，`SpecialPathService*Test` 与 `SpecialUrlService*Test` 离线断言已完全剥离、`*PrintTest` 已独立拆分、环境探测受 `ChronicleAssume` 门控，且 `toleratedStatusCodes = setOf(403, 427, 429, 503)` 与模组参考注释运行合理，正式裁定保持现状；后续仅随上游站点策略按需调整容错码。
- **低投入 UI 子包、扩展点与根级 `tools/` 边界（已裁定归档边界 / 根级 `tools/` 留待专题）**：`lang/ui/`、`lang/diff/`、`lang/projectView/` 与 `ep/` 正式维持“不编写脆弱 Swing/UI 模拟测试”的低投入边界并归档确认；根级 `tools/`（`icu.windea.pls.tools`）仍维持 0 直接测试边界，留待 `v3.1.2+` 规则生成器专项重构后再补建非 UI 单测。

### 6.3 第 3 部分遗留事项与待收束板块

1. **已发现实现边界定案（`2026-12-17`）**
   - **`ParadoxParameterSupportFactory.kt` 管道符偏移比较与前置插值坐标对齐（已落地修复，核心 1a）**：在 `getContextReferenceInfoForScriptValueReference` 的 `From.InContextReference` 分支扣减 `ParadoxExpressionService.getExpressionOffset(expressionElement)`，确保光标紧邻带双引号脚本值引用首个 `|` 左侧（`"value:my_sv<caret>|..."`）时与无引号写法一致严格返回 `null`，并在越过 `|`（`pipeOffset + 1`）后才激活参数信息；同时将区间基准 `startOffset` 统一改为 `expressionElement.startOffset + offset`（消除存在前置参数插值分段时的区间错位），附多行 `NOTE 3.1.1` 注释并在 `ParadoxParameterSupportFactoryTest` 与 `ParadoxParameterInfoHandlerTest` 补齐精确边界与 `update` 回归测试。
   - **部分复杂表达式节点引用的 `isReferenceTo` 兼容性（已裁定保持现状，核心 1b）**：经核查 PSI 命名与搜索契约，保持 `ParadoxDataSourceNode.Reference`、`ParadoxScriptValueNode.Reference`、`ParadoxDatabaseObjectNode.Reference`、`ParadoxTemplateSnippetNode.Reference` 与 `ParadoxNameFormatDefinitionNode.Reference` 不覆写 `isReferenceTo` 兼容 `ParadoxScriptPropertyKey`（后者未实现 `PsiNamedElement` 或 `ParadoxDefinitionElement`，平台查找用法、重命名与调用层级均以 `ParadoxScriptProperty` / `ParadoxDefinitionElement` 为常规基准目标），并在 `ParadoxIdentifierNode.Reference` 补充 `NOTE 3.1.1` 说明契约依据；`ParadoxComplexExpressionPsiReferenceTest` 保持现行克制断言。
   - **引用片段前存在转义引号时的表达式偏移对齐（已标记延后，核心 1c）**：当引号内出现 `\"` 等转义引号时，`QuotePattern.Base.unquote` 删除内部反斜杠会使 `element.value` 缩短，导致 `ParadoxExpressionService.getExpressionOffset` 标量 `Int` 与全仓约 55 处调用点向左错位，且涉及 `getExpressionText` 原始切片与 `handleElementRename` 二次转义边界。因常规带引号表达式同样受其影响而非仅限复杂表达式，维护者定案在 `ParadoxExpressionService.getExpressionOffset` 处补充纯粹的多行 `// TODO [review]` 注释（不绑定 `[complex-expression-refactor]` 标签），具体归属专题与双向映射原语改造留待后续版本确定后整体推进。
2. **第 3 部分待后续版本收束的板块**
   - **`index/` 与 `search/` 后续收束**：待后续版本（如 `v3.1.2` 合并索引性能优化阶段）明确既有夹具的主题收束方案后，再补齐 `ParadoxMergedIndexTest`、`ParadoxConstrainedIndexTest`、`ChronicleIndexService` 测试，以及 6 个缺失 `*SearchTest`、`implementations/`、`usages/` 和 `search/scope/`。
   - **`chronicle/` 与关联特征套件**：`chronicle/` 及与之形成选择性镜像的 `inlayHints/`、`evaluators/`、`renderers/` 留待后续版本在明确测试数据规划后再统筹完善。
   - **第 3 部分其余未纳入边缘模块**：`analysis/` 核心入口补测、`data/`（`ParadoxScriptDataResolver` / `Extensions` / `ParadoxDefinitionDataService`）、`type/`（`ParadoxTypeService` / `CwtTypeService`）、`injection/` 多层嵌套与转义多 shred 边缘、`overrides/`（`DUPL` / 跨根校验与 `ParadoxOverrideComparator`）以及 `psi/`（`ParadoxPsiService` 内联/引入单测、`ParadoxPsiFileService`、`ParadoxPsiTreeChangePreprocessor`）留待后续按优先级补齐。

---

## 7. 其他后续事项与收尾安排

### 7.1 后续修订（生产代码人工审查与探讨）

测试代码在本阶段可仅作抽查或暂且搁置，但各阶段伴随测试暴露并修复的生产代码改动需要由维护者开展人工审查与必要的探讨（不一定必须再次修改，重点在于核对设计意图、防御边界与性能影响）；其中 `2026-12-17` 已依据 [report-review-items-3.1.1.md](../reports/report-review-items-3.1.1.md) 第 6 节定案完成首轮审查项集中落地（恢复 `CwtConfigSymbolService.collectInfosFromSubtypeExpressions`、修复 `ParadoxLocalisationPsiService.isLocalisationLocaleLike`、移除 `ParadoxConfigMatchService` 冗余 `definition` 参数、迁移测试并移除 `MarkdownInlineCodeManager`、将 `.part` 临时文件与原子落位统一上收到 `ImageService`、下沉 `CwtConfigContextProvider.onConfigsRecursion` 钩子、补充 `SseParser` 规范与取舍说明、移除 `LocalisationAiMatrixTest.runValidDatasetTest` 默认 `dataset` 并确立在线分层抽样边界、以及确认 `B1`–`B7` 与 `C1-3`/`C1-4` 现行实现并补齐 `ParadoxParameterSupportFactoryTest` 裸字符串回归用例；`A6 & A7`、`A9` 与 `C2` 维持原 `TODO [review]` 注释另行推进），并随后依据 [report-deferred-evaluations-3.1.1.md](../reports/report-deferred-evaluations-3.1.1.md) 第 4 节定案完成第二轮待评估项收尾落地（修复 `ParadoxParameterSupportFactory` 脚本值管道符引号偏移与前置插值坐标、修复 `JsonService.resolveFormat` 非美化缩进异常、在 `ParadoxIdentifierNode.Reference` KDoc 留痕定义引用契约、并在 `ParadoxExpressionService.getExpressionOffset` 补充不绑定专题标签的 `TODO [review]` 注释）。

- **第 3 部分生产修复提交（刚合入且尚未经过独立复核，优先集中过目）**：
  - `fa209e82a6`：`ParadoxScopeService`、`ParadoxDefinitionInferredScopeContextProviders`、`ParadoxMergedIndexOptimizers`、`CwtConfigVisitorManager`、`CwtExpandableConfigAttributesEvaluator` 与 `CwtDeclarationConfigAttributesEvaluator`。
  - `a5a9aaab43`：`ParadoxConfigMatchService` 与 `Optimizers.StringSetOptimizer`。
  - `8cba3e6c8d`：`ParadoxParameterSupports` 与 `ParadoxParameterContextService`。
  - `06bc958259`：`AddCharInsertHandler`、`AddParenthesesInsertHandler`、`CwtConfigGroupPostProcessors.Model`、`CwtCompletionFactory`、`ParadoxClauseTemplateCompletionManager`、`ParadoxCompletionFactory`、`ParadoxComplexExpressionCompletionManager`、`ParadoxExpressionCompletionManager`、`ParadoxLocalisationTextIconCompletionProvider`、`ParadoxScriptStubFactory`、`ParadoxNegatedDynamicValueNode` 与 `ParadoxParameterSupportFactory`。
  - `cdfb312be8`：`ParadoxEventManipulationService`、`CwtConfigSymbolService`、`ParadoxComplexExpression`、`ParadoxLocalisationConceptPsiReference`、`ParadoxLocalisationPsiImplUtil` 与 `ParadoxLocalisationElementFactory`。
- **第 2 部分生产修复提交（虽已有部分经 DeepSeek 对抗式复核，仍可随同复盘）**：
  - `36300934bf`、`606b9b1b31`、`23e5777ff8`、`b9417bc2b8`、`4724eae96c`、`e8e69806d5`、`54362b1e8f`（涵盖 `ParadoxLocalisationCodeInsightContextFactory`、`ParadoxLanguageInjectionService`、`CwtConfigContext` 内联脚本状态与检查、5 个 `*InlineProcessor`、`ParadoxPsiService`、`ParadoxCalleeHierarchyTreeStructure` 与 `CwtConfigSymbolChooseByNameContributor` 等）。
- **第 1 部分生产修复提交（已推送并经 CI 验证，按需回看）**：
  - `6e73550641`、`a338306232`、`8c051fdccf`、`1d266164ed`、`b6b4afa112`、`455abc0027`、`668679c8df`、`359fa74a24`。

### 7.2 后续清理、测试数据整理与性能优化

- **杂项后续清理**：由维护者在人工审查期间一并处理零散的代码细节、注释与局部结构微调。
- **少数测试数据整理**：由维护者手工梳理与清理少数既有冗余或非核心测试数据文件。
- **`syntaxHighlighter` 清理与优化（已于 `2026-12-17` 落地）**：已通过专题改造完成（参见 [syntax-highlighter-optimization-v3.1.1.md](syntax-highlighter-optimization-v3.1.1.md)），新增 `TokenHighlightsBuilder` 并将四门语言 `*SyntaxHighlighter` 统一重构为静态 `Constants.ATTRIBUTES` `.optimized()` 查表，移除全部 4 个 `*HighlighterColorSets.kt` 并补充单测与冒烟测试。

### 7.3 版本收尾与发版检查

- **清理 `CHANGELOG.md`**：考虑到本版本积累了大量伴随修复的 BUG 条目，留待正式收尾前统一精简归并双语条目，并核对勾选第 23–24 行的测试数据与测试用例完成状态。
- **更新 `roadmap/v3.1.1.md` 与正式发版**：确认上述收尾项全部落地、运行全量检查与构建验证通过后，合入 `master` 并创建 `v3.1.1` 正式版 Release。

---

## 8. 修订记录

- `2026-12-12`：创建本 ADR；汇总第 1 部分全部 6 组只读测试覆盖度调研基线，确立 `testing.md` 与 `AGENTS.md` 四项规范校准、“一对多”理性例外与矩阵测试分层策略、以及 `misc/` 与 `unused/` 归档至 `archive/unused-tests` 的清理方案，并排出 Phase 0–7 梯度执行清单。
- `2026-12-12`：完成 `archive/unused-tests`（`3f63023735`）归档与远端推送，并在 `dev/3.1.1-dev` 清理 `src/test/unused/` 与 `src/test/kotlin/icu/windea/pls/misc/`，Phase 0 全部完成。
- `2026-12-12`：完成 Phase 1 拼写错误修正（`a338306232`）与 Phase 2 错位问题治理（`e1ee23bfde`、`56550c14cf`、`bd0c5c053c`、`a952619b67`），额外核查并统一了 `ChronicleIcons` 前导 `/` 路径、`ChronicleDataPathService` KDoc 路径笔误、9 处 `@TestDataPath` 写法、`AiProviderRequestsAndModelsTest` 区域错位及 6 份覆盖度报告中其余具名测试类的 `@see` 标注，定向测试均验证通过。
- `2026-12-12`：完成 Phase 3 严重缺陷修复（`8c051fdccf`、`1d266164ed`、`b6b4afa112`、`455abc0027`）与 Phase 4 测试隐患消除及矩阵失败收集器落地（`0421b09550`、`9c4625cdcc`），额外核查并修复了 6 份覆盖度报告指出的 `ParadoxScriptLexerFactory.registerLiteralLexer`、`CwtLinkConfig.doResolve`、`CwtOptionMetadataService`（`inherit`）、`CwtDataTypeSets.Expandable`、`CwtRowConfigAttributesEvaluator` 与 `ImageRenderService.renderImage` 同目标路径并发写缺陷，补充并验证对应定向回归测试、临时目录清理、`ChronicleDataPathServiceImpl` 构造解耦及 `MatrixFailureCollector` 在 `LocalisationAiOfflineMatrixTest` 与 `ImageFormatConversionTest` 的试点接入。
- `2026-12-12`：完成 Phase 5 高性价比离线补测的五个批次——Batch 5A `model/`（`a89df92bf6`）、Batch 5B `base/`（`ca44a0703e`）、Batch 5C `ai/` 离线核心（`362b1b1cca`）、Batch 5D `images/` 与 `integrations/`（`56703267b9`，并顺带修复 `TigerLintResult.itemGroups` 因同一文件混用不同路径分隔符而被拆分为多个条目的缺陷），以及 Batch 5E `core/` 与 `config/`（`50e1c9d4be` 序列），定向 `core.*` / `config.*` 测试全绿。
- `2026-12-12`：完成 Phase 6 `ai` 模块测试数据改进与重构——删除旧 `wilderness` 夹具、重构 `stellaris_localisation/` 同文件 4 分组混排结构与第三语言参考文件，并同步 `HOI4_LOCALISATION` 富文本特征描述，全量离线 `icu.windea.pls.ai.*` 测试验证全绿。
- `2026-12-12`：完成第 1 部分中低优先级补测与既有测试结构规范化——Batch 7A-1（`60a0e3446d`）、Batch 7A-2（`d11d1ddfe4`）、Batch 7B-1（`d5c65d033b`）与 Batch 7B-2，补齐编辑器基础、`configGroup/`、`extensions/` 补测与拆测/`// region`/`@see` 规范并解耦 `CwtConfigServiceTest` 纯单测，第 1 部分主要模块回归全量通过。
- `2026-12-12`：完成第 1 部分独立对抗式复核后的整改及剩余无歧义项（`668679c8df`、`359fa74a24`）——加固图片服务原子落位防误删旧目标、`TigerLintResult.fromPath` 路径归一化、SSE `retry:` 非法值保留、`MatrixFailureCollector` 逃逸异常保留，新增 `AiHttpTransportEdgeTest` 真实读超时回归与 `inject/`/`fix/*` 全链路校验，并清理 `build.gradle.kts` 失效源集与折叠开关泄漏。
- `2026-12-13`：完成第 2、第 3 部分只读覆盖度调研（`e796197ec6`）、第 2/3 部分主要问题集中修复与前置治理（`36300934bf`、`606b9b1b31` 等）、以及全仓测试矩阵统一迁移至 `MatrixFailureCollector` 与 4 个 `*PrintTest` 独立拆分（`05cedaedfa` 序列）。
- `2026-12-13`：完成第 2 部分全部补测与收口——Batch 2A（27 类 / 100 `@Test`）、Batch 2B-1（49 类 / 156 `@Test`，顺带修复 6 处缺陷）、Batch 2B-2（33 类 / 112 `@Test`，扩展 13 个声明式提示测试至 47 用例，顺带修复 4 处缺陷）、Batch 2C-1（34 类 / 113 新增 `@Test`，顺带修复 5 处缺陷）、Batch 2C-2（51 类 / 124 `@Test`，顺带修复 2 处缺陷）以及 DeepSeek 对抗式复核整改（`54362b1e8f`、`c65b85b4cc`、`97a783e6d3`）与 `v3.1.1-dev` 预发布验证（同步修复 `Issue459Test` 类加载器隔离 `39b648e5f2` 与 `ImageRenderServiceGuardsAndCoalescingTest` 取消竞态 `25ed96db00`）。
- `2026-12-13`：完成第 3 部分选定 5 个板块的补测与顺带修复（`fa209e82a6..26d163942b`）——Batch 3A `scope/`（1 类 / 42 `@Test`，修动态/推断作用域与别名属性评估）、Batch 3B `match/`（6 类 / 53 `@Test` + `OptimizerTest` +1，修子类型属性顺序与 `StringSetOptimizer`）、Batch 3C `resolve/` 根包与 `resolve/util/`（28 类 / 89 `@Test`，修 `ParadoxParameterSupports` 与 `ParadoxParameterContextService`）及 `codeInsight/completion/`（5 类 / 59 `@Test`，修 12 处补全/存根/参数问题）、Batch 3D `references/`（5 类 / 34 `@Test`，修事件规则分组、CWT 符号去重、`ScriptValueReference` 分派与概念命令重命名链路 3 处缺陷），合计新增 45 个测试类（278 个新增 `@Test`）与 5 组独立中性规则夹具。
- `2026-12-13`：按阶段性盘点与收尾交接需要全面重整本 ADR——补齐第 1–4 节关于第 2、第 3 部分基线与选定推进范围的更新，将原冗长的第 5 节 Phase 7 按阶段拆分扩展为 Phase 7–12，把“后续评估与改进”升格为独立第 6 节并按第 1–3 部分划分小节，单列第 7 节汇总“后续修订”（含全部生产代码修复提交清单）、“后续清理与 `syntaxHighlighter` 优化”及“版本收尾”，并核正第 3 部分 `features/scope_service/` 夹具路径与 `45` 类 / `278` 个新增用例统计。
- `2026-12-17`：依据 [report-review-items-3.1.1.md](../reports/report-review-items-3.1.1.md) 第 6 节维护者定案完成 `TODO [review]` 审查项集中落地，更新第 6.1 节 `isLocalisationLocaleLike` 解决结论、Phase 12 与第 7.1 节定案摘要——实施 `A1`–`A5`、`A8`、`A10`、`C1-1`、`C1-2` 与 `C1-5`，确认保留 `B1`–`B7` 与 `C1-3`/`C1-4` 现行实现并补齐回归断言，将已决审查注释转化为多行 `NOTE 3.1.1` 备忘注释，同时明确 `A6 & A7`、`A9` 与 `C2` 暂缓或留待后续专题迭代推进。
- `2026-12-17`：依据 [report-deferred-evaluations-3.1.1.md](../reports/report-deferred-evaluations-3.1.1.md) 第 4 节维护者定案完成全部待评估项处置与等级 A/B/C 首轮落地，更新第 6.2、6.3 节、Phase 12 与第 7.1 节——落地核心 1a（`ParadoxParameterSupportFactory.kt` 管道符引号偏移与前置插值基准偏移修复及边界/处理器回归测试）与 AI ADR #4（`JsonService.resolveFormat` `prettyPrintIndent` 条件守卫及非美化往返测试），在 `ParadoxIdentifierNode.Reference` 补充核心 1b 平台契约 `NOTE 3.1.1` 并归档确认第 2 部分门控/UI/`ep/` 等等级 B 边界，并在 `ParadoxExpressionService.getExpressionOffset` 补充不绑定专题标签的多行 `TODO [review]` 注释标记核心 1c 留待后续版本推进。
- `2026-12-17`：完成 `syntaxHighlighter` 查表化清理与优化专题（`A6 & A7`），更新状态行、Phase 12 与第 7.2 节——新增 `TokenHighlightsBuilder` 及 `TokenHighlightsBuilderTest`，将四门语言 `*SyntaxHighlighter` 改为 `Constants.ATTRIBUTES` 查表并附单行 `NOTE 3.1.1`，删除 4 个 `*HighlighterColorSets.kt` 并补充 4 个 `*SyntaxHighlighterTest` 冒烟测试（详见 [syntax-highlighter-optimization-v3.1.1.md](syntax-highlighter-optimization-v3.1.1.md)）。
