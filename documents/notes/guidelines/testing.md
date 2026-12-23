<!-- TODO [review] 3.1.2 避免记录历史性更改，以及过度的实现细节。 -->
# 测试指南

> 本文档拆自 [开发规范](../guidelines.md)，作为平台测试、集成测试与单元测试的现行活规范。
> 
> 关于微基准测试的规范，参见 [benchmarking.md](benchmarking.md)。
> 
> 注意：AI 代理在执行 Gradle 任务时，应在命令中额外附加 `--no-daemon --console=plain`，并设置一个合理的超时。正文中不再赘述。

## 概述

### 原则

- **单元测试**：适用于组件、工具类、扩展方法等纯逻辑测试。通常不依赖 IntelliJ Platform API 或其他外部集成。
- **集成测试**：适用于 PSI、索引、查询器、语义匹配、语义解析、外部集成等的测试。通常依赖 IntelliJ Platform API 或外部环境。
- 专门针对 IntelliJ Platform API 的集成测试，也被称为**平台测试**。
- 如无特殊要求，统一使用 Kotlin 编写单元测试和集成测试（技术栈：JUnit4 + IntelliJ Platform Test Framework）。

### 约定

- **测试粒度原则**：测试方法（`@Test`）与测试点应遵循**一对一**或**多对一**原则，避免将多个互不相关的独立测试点塞入同一个方法（例如通过多段 `run { ... }` 堆叠）。以下少数情况允许作为理性例外：同一输入上的对称可逆原语往返校验，以及采用参数化或聚合断言的受控矩阵测试。
- **目标类标注（`@see`）**：仅当测试类对应明确的单一或少数几个具名类、接口或对象时，才应在测试类 KDoc 中以 `@see <TestTarget>` 标出。面向 Kotlin 顶层扩展函数文件（例如 `...ExtensionsTest`）或跨多文件整合的基础测试套件不强制要求 `@see`，且不应在 KDoc 中写 `@see SomeExtensions.kt`（避免触发未解析符号检查警告），可在 KDoc 正文用文字说明目标文件或包名。
- 用例较多或可按模块切分时，使用 `// region ... // endregion` 注释分组。
- 在必要时补充简短的行内注释，说明测试边界、细节或预期结果。
- 预期通过的测试优先使用默认/警告级别日志（`--warn`）运行，仅在失败排查时切换更详细的日志级别。

### 矩阵测试约定

面对“多配置/多协议/多游戏类型 × 多测试数据”的组合矩阵与参数化遍历测试，无论纯单元测试还是依赖 `BasePlatformTestCase` 的平台集成测试，全仓统一采用**延迟统一报错（失败收集器）**模式（不使用 JUnit4 `@RunWith(Parameterized::class)`）：

- 使用 `icu.windea.pls.test` 下的 `MatrixFailureCollector`（`collectMatrixFailures`）包裹矩阵遍历，通过 `runCase(caseName) { ... }` 为每个参数组合或 `ParadoxGameType` 赋予清晰的 `caseName` 标识，并在失败信息中附带关键上下文（如 `gameType.id`、URL、HTTP 状态码或输入标签），在整轮结束后聚合抛出，避免首个维度失败后屏蔽其余维度的反馈。
- 对于纯单元测试（无 `BasePlatformTestCase` 夹具），不再需要仅为配合 `Parameterized` 而引入 `@RunWith(Enclosed::class)`，仅在确实需要区分无夹具单测与 `BasePlatformTestCase` 平台测试、或纯逻辑离线组与门控环境组时保留 `Enclosed`。
- 在遍历本地游戏目录等受限环境循环中，前置整体门控（如 `ChronicleAssume.includeLocalEnv()`、`ChronicleAssume.includeRemote()`）应当置于 `collectMatrixFailures` 外层；单款未安装或不适用的游戏应直接跳过并累计有效检查数，避免在 `runCase` 内直接抛出 `AssumptionViolatedException` 中断后续游戏，仅当没有任何特定游戏可用时在循环外统一提示或跳过。
- `MatrixFailureCollector` 等通用辅助工具统一置于 `icu.windea.pls.test` 下（无需加 `Chronicle` 前缀，也无需混入 `ChronicleTestScope`）。

### 相关命令

- 全量测试：`./gradlew test`（耗时数十分钟，不推荐日常迭代使用）
- 针对特定测试类：`./gradlew test --tests "fully.qualified.TestClass"n`
- 针对特定关键词：`./gradlew test --tests "*SomeKeyword*"`

## 平台测试

平台测试用于验证语法、语义、语言构造、语言功能等依赖 IntelliJ Platform API 的各方面行为。

- 测试类通常直接继承自 `BasePlatformTestCase`，并在确实需要时按需混入 `ChronicleTestScope` 接口（`class XxxTest : BasePlatformTestCase(), ChronicleTestScope`）。仅少数特定测试族使用更窄的抽象基类（如 `ParadoxComplexExpressionTest`）或继承自 `UsefulTestCase` 的其他子类。
- 纯语法、词法或基础编辑器行为的 CWT 语言测试（输入扩展名本身即为 `.cwt`，且无需注入根/文件信息或初始化规则分组时），通常不需要混入 `ChronicleTestScope`。
- 简单场景优先使用 `myFixture.configureByText(fileName, text)`，更为清晰直观。
- 复杂场景或多文件场景使用 `myFixture.configureByFile(filePath)` 或 `myFixture.copyFileToProject(...)`。

## 测试数据约定

- 集成测试 / 平台测试的测试数据统一位于 `src/test/testData/` 目录下。
- 根据期望的文件类型，测试数据文件分别使用 `.cwt`、`.txt`、`.yml`、`.csv` 扩展名（如 `test_entries.txt`），命名推荐 `snake_case`。
- 为明确标识测试数据文件，可在文件名中包含 `.test`（如 `example.test.txt`）。
- 为显式指定游戏类型，可在文件名中包含 `.{gameTypeId}`（如 `example.stellaris.txt`）。
- 对于脚本文件、本地化文件和 CSV 文件，需在 `doSetUp()` 中调用 `markIntegrationTest()`，以允许从文件名推断文件类型和游戏类型。
- 部分功能测试会在测试数据目录下提供测试专用的 `.config/` 目录（如 `features/index/.config`、`features/inspections/.config`）。**规则文件必须放在 `.config/` 的特定子目录中**（如 `core/`、`stellaris/`），不得直接放在 `.config/` 根目录下。

## 测试作用域

### 概述

对于平台测试，`icu.windea.pls.test.ChronicleTestScope` 中提供了一组实用的作用域方法。其中一部分相对通用的方法用于处理 PSI 和 VFS 等，另一部分领域特定的方法则用于注入上下文信息、处理规则数据等。

插件通过在运行时重载游戏类型以识别特定的游戏/模组文件，许多语义和语言功能也依赖于游戏/模组上下文以及规则数据。因此，进行相关的平台测试时，往往需要按需混入 `ChronicleTestScope`，以使其具备确定性。特别的，纯 CWT 语法测试，或是无上下文依赖于规则数据依赖的纯工具单元测试，通常无需混入。

### 关键作用域方法说明

- `findElementAtCaret()` / `findReferenceAtCaret()`：`CodeInsightTestFixture` 扩展方法，用于基于光标位置的元素与引用查询。
- `addAdditionalAllowedRoots(...)`：将额外的文件系统根目录加入 VFS 访问白名单（例如 `ParadoxModImporterTest` 访问本地游戏目录）。
- `markIntegrationTest()` / `clearIntegrationTest()`：启用或关闭仅用于集成测试的推断行为并清空注入状态。
- `markRootDirectory(relPath)`：注入游戏或模组的根目录（路径相对于 `src/test/testData`）。实际用于测试的文件不必真正物理位于该目录下。
- `markConfigDirectory(relPath)`：注入规则目录（路径相对于 `src/test/testData`）。规则文件应置于其中的 `core/` 或 `{gameTypeId}/` 子目录中，参见 `ParadoxGameType`。
- `createRootInfo(gameType, gameVersion = null)`：构建注入的根信息，可指定游戏版本以测试版本门控逻辑。
- `markFileInfo(gameType or rootInfo, path, entry = "", group = null)`：为**后续**配置（如 `myFixture.configureByFile`）的测试数据文件注入文件元信息。传入路径相对于入口目录（而非 `game/` 前缀，参见 `ParadoxGameTypeMetadata`）。
- `VirtualFile.injectFileInfo(gameType or rootInfo, path, entry = "", group = null)`：直接为**已存在**的 `VirtualFile` 注入文件元信息。
- `initConfigGroups(project, ...gameTypes)`：为指定的一组游戏类型初始化规则分组。使用注入的和内置的规则文件。通用的内置规则分组（`core`）总是会被初始化。
- `initInjectedConfigGroups(project, ...gameTypes)`：为指定的一组游戏类型初始化规则分组。仅使用注入的规则文件。通用的内置规则分组（`core`）总是会被初始化。

### 实践要点与排错检查

- 需要在 `doSetUp()` 中按需调用 `markRootDirectory()`、`markConfigDirectory()` 和 `initConfigGroups()`，并在测试方法中按需注入文件信息。
- **二进制夹具注入规范（IDEA 263+）**：从 `263` 基线起，通过 `copyFileToProject(...)` 复制的二进制测试夹具（如 `.dds` 图标文件）在复制过程中不再受待决的 `markFileInfo` 生效；必须改为在返回的 `VirtualFile` 上**直接链式调用 `.injectFileInfo(...)`**（参见 `Issue385Test`）。
- 注入的文件路径与实际测试文件路径无需对齐，也可直接使用 `myFixture.configureByText(fileName, text)`。
- 如果规则驱动测试意外失败，优先排查是否漏掉了 `markRootDirectory(...)`（部分缓存以根目录为键）、规则文件未放入子目录，或对应的规则分组未初始化。

### 参见

- `icu.windea.pls.test.ChronicleTestScope`
- `icu.windea.pls.test.chronicle.ChronicleHelloWorldTest`

## 测试 DSL

### 概述

对于单元测试和平台测试，`icu.windea.pls.test.dsl` 中提供了一些实用的 DSL，以及对应的作用域方法。

### `ExpectDsl`

说明：
- 可以在 `expectScope { ... }` 中，以扩展函数的格式进行断言。
- 这些方法直接返回其接收者，并在必要时适用 kotlin Contract 以及更改返回类型。
- 断言消息 `message` 通常作为最后一个可选的参数。

状态：
- 目前不强制要求使用。

示例：
- `expectScope { result.expectNotNull().someMethodForNonNullType() }`
- `expectScope { result.expectIs<SomeType>().someMethodForThisType() }`

### `HighlightingDsl`

说明：
- 可以在 `highlightingScope { ... }` 中，通过字符串插值构建代码高亮检查文本。
- 这种方式相比直接使用原始文本或原始文件，并在其中维护原始 XML 标记，更加可读和可维护。
- 另外也提供了 `myFixture.configureByText(fileName) { ... }` 和 `myFixture.createFile(fileName) { ... }`。

状态：
- 目前应偏好使用。

示例：
- `myFixture.configureByText("test.txt") { "${error(message)}key${errorEnd} = value" }`

### 参见

- `icu.windea.pls.test.dsl` 中的 `ExpectDsl.kt`
- `icu.windea.pls.test.dsl` 中的 `HighlightingDsl.kt`
- `icu.windea.pls.test.chronicle.ChronicleHelloWorldDslTest`

## 专项测试族

### 解析测试（`ParsingTestCase`）

用于验证各自定义语言的词法分析与语法分析是否正确。

- 测试数据输入文件为 `<caseName>.test.<ext>`，期望的 PSI 树快照文件为 `<caseName>.<ext>`（无 `.test.` 段）。
- 示例：`icu.windea.pls.script.ParadoxScriptParsingTest`

### 高亮测试

用于验证注解器（Annotators）与代码检查（Inspections）的结果高亮。

- 简单场景优先使用 `myFixture.configureByText(fileName) { ... }` 配合 `HighlightingDsl` 与 `myFixture.checkHighlighting(...)`。
- 复杂场景可在测试数据文件中显式标记高亮预期（如 `<warning descr="...">target</warning>`）。
- 示例：`icu.windea.pls.script.codeInsight.ParadoxScriptSyntaxAnnotatorTest`
- 示例：`icu.windea.pls.lang.inspections.script.common.IncorrectSyntaxInspectionTest`

### 回归测试

专门针对具体缺陷、边缘行为或 GitHub Issue 编写，以防止未来回归。

- 测试类位于 `icu.windea.pls.test.issues` 包下（如 `Issue430Test`、`Issue451Test`）。
- 测试数据位于 `src/test/testData/issues/<number>/`（并非强制一一对应，视用例形态而定）。
- 原则上，带有 `regression` 等回归性质标记的 GitHub Issue 均应补充回归测试并沉淀对应案卷。
<!-- TODO [review] 3.1.2 作为次要的清理任务，历史已有回归测试需要批量回改 -->
- **回归测试类的 KDoc 规范**（全中文编写，与 `features.XxxTest` 如 `SnippetMatchTest` 对齐；历史已有回归测试暂不批量回改）：
  - 首句：`<link> 的回归测试。`（例如 `[#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430) 的回归测试。`）。
  - 正文：问题概述、原因分析与解决方案（段落或列表，按需标出关键代码位置）。
  - 末尾：关键代码位置的 `@see <fullQualifiedName>` 引用。
- **测试数据目录 `README.md` 规范**（参考 `src/test/testData/issues/430/README.md`）：
  - 仅包含指向问题的链接文本与对应回归测试类的 `fullQualifiedName` 行内代码引用。

### 快照测试

`icu.windea.pls.test.chronicle` 包下托管了一组基于自包含展示树 `src/test/testData/chronicle/`（不依赖真实本地游戏目录）的快照测试：

- `ChronicleSnapshotTest`：抽象基类，提供基于 `chronicle/` 的路径计算。
- `ChronicleInspectionBasedSnapshotTest`：在 `chronicle/` 全部文件上运行插件注册的所有 `LocalInspectionTool`，断言无非预期警告或错误。
- `ChronicleAnnotatedSnapshotTest`：使用 `ParadoxScriptTextAnnotatedRenderer` / `ParadoxCsvTextAnnotatedRenderer` 渲染文件，并与 `chronicle/.annotated/**/*.annotated.*` 对拍。

### 诊断打印测试（`*PrintTest`）

部分面向本地路径探测、远端 URL 状态拨测、游戏元数据或可执行文件解析的诊断输出，旨在供维护者人工检视全量条目状态，与常规离线/门控断言测试存在定位差异：

- 专用于格式化打印本地路径、远端 URL 可达性状态或已安装游戏元数据诊断信息的测试，应独立拆分为以 `*PrintTest` 命名的测试类（例如 `SpecialPathServicePrintTest`、`SpecialUrlServicePrintTest`、`ParadoxAnalysisServicePrintTest`、`ParadoxGameManagerPrintTest`）。
- 常规 `*Test` 类专注于确定性断言，不混杂大段诊断 `println` 输出，并在断言失败消息中附带 `gameType.id`、目标路径、URL 或 HTTP 状态码等详细上下文（配合 `collectMatrixFailures`）。
- `*PrintTest` 同样遵循常规测试类的 `@see` 标注、`// region ... // endregion` 分组与 `ChronicleAssume` 门控约定（本地路径/元数据探测受 `ChronicleAssume.includeLocalEnv()` 门控，远端 HTTP 探测受 `ChronicleAssume.includeRemote()` 门控）。

### 受限测试（`ChronicleAssume`）

部分依赖 AI、网络、本地游戏环境或外部工具的测试默认处于跳过状态，通过 `icu.windea.pls.test.ChronicleAssume`（内部调用 `org.junit.Assume.assumeTrue(...)`，未启用时报告为 *skipped* 而非 *failed*）与 `icu.windea.pls.ChronicleCapabilities.Test` 读取的系统属性控制：

| `ChronicleAssume` 方法     | 系统属性                                  | 默认值  | 类别                                                                                          |
|:---------------------------|:------------------------------------------|:--------|:----------------------------------------------------------------------------------------------|
| `includeRemote()`          | `chronicle.test.include.remote`           | `true`  | 需要访问远程网络的测试（如 `SpecialUrlServiceTest`、`SpecialUrlServicePrintTest`）            |
| `includeLocalEnv()`        | `chronicle.test.include.local.env`        | `true`  | 依赖真实本地游戏/模组目录的测试（如 `ParadoxModImporterTest`、`SpecialPathServicePrintTest`） |
| `includeExternalTools()`   | `chronicle.test.include.external.tools`   | `true`  | 外部工具测试（需要下载可执行文件）                                                            |
| `includeAi()`              | `chronicle.test.include.ai`               | `false` | 依赖 AI 服务的测试                                                                            |
| `includeConfigGenerator()` | `chronicle.test.include.config.generator` | `false` | 规则生成器测试（依赖本地游戏目录）                                                            |

备注：
- 传入 `-Dchronicle.test.include.all=true` 可无条件启用以上全部受限测试。
- CI 测试中会额外指定 `chronicle.test.include.local.env=false`。

示例：`./gradlew test -Dchronicle.test.include.local.env=true`