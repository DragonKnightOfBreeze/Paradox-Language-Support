# 测试覆盖度调研报告（`core` / `base` / `model` / 根级 `Chronicle*`）

> - 版本：v3.1.1
> - 日期：2026-12-12
> - 状态：调研快照
> - 范围：
>   - 生产代码：`src/main/kotlin/icu/windea/pls/Chronicle*.kt`、`core/`、`base/`、`model/`（不含 `ep/` 与构建期源码生成目录）
>   - 测试代码：`ChronicleIconsTest.kt`、`core/`、`base/`、`misc/`（辅助核查），以及跨包测试中的间接调用与覆盖
> - 基线对照：与 [`report-test-coverage-core-v3.0.1.md`](report-test-coverage-core-v3.0.1.md) 开展 `core/` 增量核对，并参照 [`report-test-coverage-inject-v3.1.1.md`](report-test-coverage-inject-v3.1.1.md) 体例执行测试结构规范审计

---

## 1. 总体统计与测试形态分布

### 1.1 目标模块规模与覆盖总览

本次调研共盘点 **357** 个生产源文件与 **118** 个主范围测试源文件（含 **113** 个测试类与 **5** 个测试辅助/数据文件），累计包含 **1,141** 个启用中的 `@Test` 方法（不含 `StdlibExtensionsTest` 中 1 处已注释的 `escapeBlank_test`）；另单独核查 `src/test/kotlin/icu/windea/pls/misc/` 下的 **6** 个探索性测试文件。

| 模块 / 包 | 生产文件数 | 测试文件数 | 实际测试类 | 测试辅助文件 | `@Test` 数量 | 直接/跨包覆盖情况 | 典型测试形态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 根包 `Chronicle*.kt` | 5 | 1 | 1 | 0 | 2 | `ChronicleFacade` / `ChronicleBundle` 跨包高频复用；`ChronicleIcons` 有专项映射校验但缺失选择器单测；`ChronicleCapabilities` 仅被基准测试间接读取；`ChronicleDocBundle` 0 覆盖 | 平台集成 + 纯单测 |
| `core/` | 208 | 114 | 109 | 5 | 1,129 | 根扩展（13/13）与纯逻辑核心组件（`collections` / `coroutines` / `data` / `match` / `math` / `optimizer` / `sequences` / `text` / `util`）测试密集；`annotations`（5）、`codeInsight`（13）、`diff`（1）、`fixes`（4）、`intentions`（2）、`navigation`（1）、`select`（2）、`util/system`（1）无专属单测（其中 `DocumentationBuilder`、`core/select` 在跨包测试中高频间接覆盖） | 纯 Kotlin 单测为主，含少量平台集成与外部环境测试 |
| `base/` | 38 | 3 | 3 | 0 | 10 | 仅 `base/io/`（3 个服务接口/实现）拥有专项测试；`analysis/`、`annotations/`、`data/`、`help/`、`listeners/`、`notification/`、`ChronicleModificationTrackers` 无专属测试；`settings/` 仅在跨包测试中被实例化读写状态 | 纯单测 / 平台集成 / 外部 Git 工具 |
| `model/` | 106 | 0 | 0 | 0 | 0 | 专属单测为 0；部分核心逻辑（`ParadoxMemberPath`、`ParadoxPath.resolve`、`ParadoxFileGroup.resolvePossible`）在 `lang/` 测试中被间接断言；仍存在较多含解析/匹配/转换逻辑的类型未有专属单测；其余 85 个纯数据/纯枚举/常量/薄访问器文件无需单独测试 | 逻辑类型推荐纯单测 / 轻量 PSI 集成；数据载体无需单测 |
| **主范围合计** | **357** | **118** | **113** | **5** | **1,141** | `core/` 已实现主体纯逻辑覆盖；`base/` 与 `model/` 的纯逻辑校验入口存在高性价比补测空间 | — |
| `misc/`（核查） | — | 6 | 6 | 0 | — | `ByteBuddyTest1/2`、`ColorConversionTest`、`FastTypeCheckTest`、`LambdaTest`、`SortedSetTest` 均为技术验证或语法实验测试，无一测试 `core` / `base` / `model` / `Chronicle*` | 实验/临时测试（可按需清理或迁入专题包） |

### 1.2 测试形态分布（按既有 113 个测试类统计）

1. **纯 Kotlin / JVM 单元测试（99 个无平台、无外部环境依赖的独立测试类）**：占既有测试类总数的 **87.6%**，不依赖 IntelliJ 平台夹具或仅构造轻量 `UserDataHolderBase` / `ProcessingContext` / 内存流对象即可运行，集中于 `core/` 根扩展（除 `ExecutionExtensionsTest`）、`collections`、`coroutines`、`data`、`match`、`math`、`op`、`optimizer`、`sequences`、`text`、`ui` 与 `util`（除 `net/DownloadServiceTest` 外多数子包）。
2. **IntelliJ 平台集成测试（10 个 `BasePlatformTestCase` 测试类，其中 9 个确需平台环境）**：继承 `BasePlatformTestCase`（部分混入 `ChronicleTestScope`），包括 `ChronicleIconsTest`、`EditorServiceTest`、`InspectionServiceTest`、`SuppressionServiceTest`、`PsiServiceTest`、`VirtualFileBomServiceTest`、`VirtualFileServiceTest`、`ProcessExecutorTest`（使用 `ProgressManager`）、`ChronicleGitServiceTest`（混用外部 Git），以及 1 个误继承 `BasePlatformTestCase` 的 `ChronicleSqliteServiceTest`。
3. **外部工具 / 本地网络 / 平台条件受限测试（6 个测试类，与前两类存在交叉）**：包含 5 个基于 `Assume.assumeTrue` 按操作系统或外部命令/代理条件动态跳过的测试（`ExecutionExtensionsTest`、`CommandLineExecutorTest`、`ProcessExecutorTest.execute_git_smokeTest`、`ChronicleGitServiceTest`、`DownloadServiceTest`），以及使用真实本地 `~/.windea/chronicle` 目录的 `ChronicleDataPathServiceTest`。
4. **无需单测的载体 / 高 UI 胶水 / 薄平台包装器**：主要包括 `core/annotations/` 注解声明、`core/ui/` 与 `core/options/OptionsService` 的 Swing/UI DSL 绑定与设置窗口跳转、`core/codeInsight/*Context` 上下文接口、`base/settings/*Configurable` 与 `*Dialogs`、`base/notification/`、以及 `model/` 中 85 个纯数据类、纯枚举、常量定义与薄键访问器文件。

### 1.3 `misc/` 测试包核查结论

| 测试文件 | 实际验证对象 | 与目标模块关系 | 建议处置 |
| --- | --- | --- | --- |
| `misc/ByteBuddyTest1.kt` | ByteBuddy ASM 字节码注入原型（含 `@Ignore`） | 无关 | 保留作原型参考或归档清理，不计入生产覆盖。 |
| `misc/ByteBuddyTest2.kt` | ByteBuddy 方法拦截实验（含 `@Ignore`） | 无关 | 同上。 |
| `misc/ColorConversionTest.kt` | `com.intellij.ui.ColorUtil` HSB/RGB 转换实验 | 无关 | 若仅作备忘可清理，实际配色逻辑已由 `ColorPatternTest` 覆盖。 |
| `misc/FastTypeCheckTest.kt` | Kotlin `contract` / `reified` 性能或语法验证（`testUseContractsFunction` 含 `@Ignore`） | 无关 | 建议清理或迁出默认回归集。 |
| `misc/LambdaTest.kt` | JVM Lambda 生成类名格式实验 | 无关 | 建议清理。 |
| `misc/SortedSetTest.kt` | JDK `TreeSet` / 比较器行为验证 | 无关 | 建议清理。 |

---

## 2. `core/` 增量复核（`v3.0.1` -> `v3.1.1`）

对照 [`report-test-coverage-core-v3.0.1.md`](report-test-coverage-core-v3.0.1.md)，`core/` 包的体量与测试基础设施在 `v3.0.1` 至 `v3.1.1` 之间发生了显著演进：生产文件由 **105** 个（20 个子包 + 14 个根扩展）增长至 **208** 个（25 个子包 + 13 个根扩展）；测试文件由 **42** 个跃升至 **114** 个（109 个测试类 + 5 个辅助文件，1,129 个 `@Test`）；测试类整体覆盖率由约 40%（按文件数口径）提升至超过 73%（按可测非胶水文件口径已超过 85%）。

### 2.1 `v3.0.1` 缺口的补测完成情况

1. **高优先级文本层全面补齐**：`core/text/` 从 `v3.0.1` 的 **0%** 扩展并补齐至 12 生产 / 8 测试类（133 个 `@Test`），覆盖 `ColorPattern`（Hex/Rgb/Hsv/Hsv360）、`EscapePattern`（Default/HtmlLineBreak）、`HtmlBuilder`、`QuotePattern`、`TextPattern`、`TextPatternBasedProvider`、`TextPatternBasedBuilder` 与 `TextService`。
2. **`core/util/` 拆分重构并完成高强度补测**：`v3.0.1` 中零测试的 10 个核心工具类（`Processors` / `ProcessorFactory`、`CallbackLock`、`OnceMarker` / `ToggleMarker`、`LazyValue`、`ReversibleValue`、`SoftValue`、`MergedModificationTracker`、`Keys` / `KeyAccessors`、`RecursionService` / `RecursionGuard` 等）均已补齐；其中 `util/recursion/` 通过根级 `RecursionExtensionsTest` 完整覆盖（并在测试类头部注释说明设计原因）。
3. **缓存、流与序列化基础设施补齐**：`util/cache/` 从 `v3.0.1` 的 0 测试新增 `CachesTest`（11 `@Test`，覆盖 `CacheBuilder`、`CancellableCache`、`TrackingCache`、`NestedCache` 及其 Loading 变体）；`util/stream/` 新增 `PushStreamTest`（72 `@Test`）与 `BiPushStreamTest`（71 `@Test`）；`data/` 补齐了 `JsonServiceTest` 中的 JSON5、BOM 跳过、流读写与 `JsonObject` 深合并扩展，以及 `HtmlServiceTest` / `MarkdownServiceTest`。
4. **集合、序列与数学层缺口关闭**：`collections/` 补齐了 `v3.0.1` 遗漏的 `CollectionFastExtensionsTest`（87 `@Test`）与 `CollectionFastBuildersTest`（15 `@Test`）及 `CollectionFastExtraExtensionsTest`（9 `@Test`）；`sequences/` 补齐了 `WalkingSequenceTest`（7 `@Test`）；`math/` 补齐了 `MathExpressionTest`、`MathOperatorTest`、`MathResultTest`、`MathTokenTest` 四个模型与渲染单元测试。
5. **平台服务层破冰**：`editor/EditorServiceTest`、`inspections/InspectionServiceTest`、`inspections/SuppressionServiceTest`、`psi/PsiServiceTest`、`vfs/VirtualFileBomServiceTest`、`vfs/VirtualFileServiceTest` 与 `execution/ProcessExecutorTest` 均从无到有建立。
6. **根扩展缺口大幅收敛**：`v3.0.1` 未覆盖的 `AccessorExtensions`、`AddonExtensions`、`ConcurrentExtensions`、`ExecutionExtensions`、`OptimizerExtensions`、`RecursionExtensions` 与 `StdlibFastExtraExtensions` 均已有独立测试类；`ReflectionExtensionsTest` 补充了负向与泛型检查；`StdlibExtensionsTest` 补充至 46 个 `@Test`。

### 2.2 `v3.0.1` -> `v3.1.1` 新增与结构调整清单

| 变更类别 | `v3.0.1` 状态 | `v3.1.1` 状态 | 变化说明 |
| --- | --- | --- | --- |
| 根扩展重构与迁移 | 14 个根扩展文件（含 `MatchExtensions.kt`、`IndexExtensions.kt`） | 13 个根扩展文件；新增 `TextExtensions.kt`、`StdlibFastExtraExtensions.kt` | `MatchExtensions.kt` 的职责整体并入 `core/match/MatchService.kt`；`IndexExtensions.kt` 的紧凑数据 IO 方法重构为 `core/util/io/DataIoExtensions.kt` 并已补测 `DataIoExtensionsTest`。 |
| `core/util/` 子包细分 | 单一扁平包（20 文件） | 拆分为根包 + 10 个子包（`cache/`、`io/`、`markers/`、`metadata/`、`net/`、`properties/`、`recursion/`、`stream/`、`system/`、`values/`，共 64 文件） | 新增 `util/io/`（`ArchiveService`、`IoService`、`ImageIoService`、`PathService`、`SkipInputStream`、`ImageInputStreamAdapter` 等，测试 9/17）、`util/metadata/`（`MetadataMap*`，40 `@Test`）、`util/net/`（`DownloadService`、`ProxyService`）、`util/properties/`、`util/stream/`、`util/system/WindowsRegistryService`。 |
| `core/match/` 扩展 | 7 文件 / 5 测试 | 18 文件 / 15 测试 | 新增 `match/date/`（`DateMatcher`、`DateMatchers`、`DateMatchService`）与 `match/similarity/`（6 生产文件 + 4 测试类含缓存淘汰基准测试），`MatchService` 新增正则/多模式入口；`RegexMatcherTest` 独立成类。 |
| 新增低层 IDE/PSI 子包 | 尚无独立划分 | 新增 `fixes/`（4）、`intentions/`（2）、`select/`（2）、`diff/`（1）、`navigation/`（1）与扩展后的 `codeInsight/`（13） | 这些新增子包目前无独立单元测试，仅 `DocumentationBuilder`（`core/codeInsight/documentation`）与 `core/select` 在跨包集成测试中被间接使用。 |

### 2.3 `v3.0.1` 遗留至今仍未关闭的缺口

1. **根扩展遗留缺口**：`PlatformExtensions.kt` 仍仅覆盖 `mergeValue`、`cancellable`、`runCatchingCancellable`、`Segment.contains`、`findKeywordsWithTextRanges` 与 `mergeTextRanges` 6 个纯函数；`checkCancellation(InvocationTargetException/cause)`、`Query.process`/`processAsync`、`ASTNode` / `LighterASTNode` 遍历、`PsiElement.isSamePosition` / `createPointer` / `resolveFirst` / `collectReferences` / `isIncomplete`、`runSmartReadAction` 等仍在 `core/` 无单测。
2. **`core/accessor/` 未完成收口**：`AccessorTest` 依然仅覆盖正常读写调用与 `staticFunction("doInitialize")` 1 个异常；`v3.0.1` 指出的 `Accessors` 属性委托运算符（`getValue`/`setValue`）与 `execute` / `executeOnly` 容错吞错机制、`AccessorProviderImpl` 类型不匹配（`ClassCastException`）、回退到 Java 字段/getter/setter 的路径、以及 `targetClassName = null` 运行时推断仍未覆盖；此外 `AccessorDelegateBuilder` 与 `AccessorDelegates` 仍无单独断言。
3. **`core/math/` 遗留 `evaluateOrNull` 与评估异常路径**：`v3.0.1` 明确指出的 `TokenBasedMathExpressionEvaluator.evaluateOrNull` 与 `TextBasedMathExpressionEvaluator.evaluateOrNull` 至今零调用测试；`TokenBasedMathExpressionEvaluatorTest` 仍缺少除以零（`ArithmeticException`）、`NaN` 操作数、括号不匹配、缺失操作数等失败路径测试。
4. **`core/codeInsight/editorActions/ContainerBasedMover.kt`、`core/psi/PsiFileService.kt`、`core/psi/FilteredRequestResultProcessor.kt`**：自 `v3.0.1` 指出至今，三者仍无 `core/` 直接单测或针对基类边界的专项测试。
5. **`core/util/values/LazyValueTest` 的 `LazyValue.from` 等与 `CachedValues.kt`**：`CachedValues.kt`（特别是 `getCachedValueOnDemand` 在 `onDemand = false` 退化分支）在 `src/test/` 下依然没有测试命中记录。

---

## 3. 逐模块与逐子包覆盖度分析

### 3.1 根级 `Chronicle*.kt` 文件（5 生产 / 1 测试类）

| 文件 | 核心职责 | 已覆盖行为 | 主要缺口 | 可测试性与推荐形态 |
| --- | --- | --- | --- | --- |
| `ChronicleIcons.kt` | 插件图标资源路径常量与按定义类型/枚举/动态值/路径加载的 5 个 `@JvmStatic` 动态图标选择器 | `ChronicleIconsTest` 校验了 `ExtendedComplexEnumValue` 可加载，以及 `ChronicleIconMappings.json` 中映射的所有图标资源存在（2 `@Test`） | 未全面遍历所有硬编码图标字段的可加载性（例如 `DefinitionGroup` 缺少前导 `/` 的路径一致性风险），也未测试 `General.RootDirectory`、`Nodes.Definition`、`Nodes.ComplexEnumValue`、`Nodes.DynamicValue`、`Nodes.PathReference` 在无自定义图标/存在自定义图标时的动态选择与回退逻辑 | 中高；平台轻量测试（需图标资源与 `ChronicleIconMappings.json` 类加载） |
| `ChronicleFacade.kt` | 应用/项目级 `CoroutineScope`、`ConfigGroup` 查询、初始化检查与测试/内部/开发版模式判断 | `getConfigGroup(project, gameType)` 在跨包测试中被高频使用（160 余处直接或间接调用）；`isUnitTestMode()` 在生命周期监听器中生效 | `getCoroutineScope`、`getConfigGroup(AnActionEvent)`、`getConfigGroups`、`checkConfigGroupInitialized`、`isInternal()` 与 `isDevVersion()` 均无直接单元测试 | 中；平台集成测试（薄平台门面，补核心分支即可，不建议过度包装） |
| `ChronicleBundle.kt` | 插件文案 bundle 与语法错误/检查描述/表达式类型提示文本解析 | `message(...)` 在跨包测试中高频使用（100 余处） | `lazyMessage`、`errorDescription`（2 个重载）、`inspectionDescription` 以及 `expressionType`（3 个重载：`ParadoxExpressionElement`、`ParadoxExpression`、`CwtDataExpression`）无专项单测 | 中高；平台轻量测试（`expressionType` 含明确格式拼接分支，值得补测） |
| `ChronicleDocBundle.kt` | 快速文档文案与游戏本地化文本/科技层级/领域/分类等查询回退逻辑 | 0 直接及跨包测试引用 | `message`、`locale`、`eventType`、`eventAttribute`、`technologyTier`、`technologyArea`、`technologyCategory`、`technologyAttribute` 全部未测 | 中；平台集成测试（涉及定义与本地化索引查找+字符串回退，建议补基础回退用例） |
| `ChronicleCapabilities.kt` | 通过 JVM 系统属性控制通用、缓存、测试与基准开关的配置中心 | `General.recordCacheStats` 在 `SimilarityMatchServiceBenchmarkTest` 被读写，`Test.*` 在 `ChronicleAssume` 与少量问题测试中被读取 | 整数范围越界钳位（`getIntProperty(..., range)`）、布尔默认值回退（`getBooleanProperty`）、空白字符串裁切与 `orNull`（`getStringProperty`）无专项测试 | 高；纯 Kotlin 单测 |

### 3.2 `core/` 根扩展与 25 个子包

#### A. 根级扩展文件（13 生产 / 15 测试类）

| 生产文件 | 测试文件（`@Test` 数） | 已覆盖行为 | 主要缺口 | 推荐形态 |
| --- | --- | --- | --- | --- |
| `AccessorExtensions.kt` | `AccessorExtensionsTest.kt` (6) | 全部 12 个顶层/接收者内联门面的双重载（`KClass` 与 `targetClassName`）烟雾调用 | 异常传参与委托绑定场景交由 `AccessorTest` | 已充足，纯单测 |
| `AddonExtensions.kt` | `AddonExtensionsTest.kt` (9) | `orAnonymous`、`orUnknown`、`orUnresolved`、`indexOfLineEnd`、`runOnce`、`withErrorRef`、`hasState`/`withState` | `loadText(path, locationClass)` 读取 classpath 资源并统一换行的行为未测试 | 高（`loadText`），纯单测 |
| `ComparisonExtensions.kt` | `ComparisonExtensionsTest.kt` (3) | `thenPossible`、`complexCompareBy`、`complexCompareByDescending` 的空值与置顶规则 | `pinPredicate` 多项命中与 `comparableSelector` 返回 `null` 时的相对稳定性边界较薄 | 纯单测 |
| `ConcurrentExtensions.kt` | `ConcurrentExtensionsTest.kt` (4) | `Any.withDoubleLock` 与 `Mutex.withDoubleLock` 的仅执行一次、异常记录不重抛、`PCE`/`CE` 取消重抛 | 多线程/多协程高并发竞态下的严格双检验证 | 纯单测 |
| `ExecutionExtensions.kt` | `ExecutionExtensionsTest.kt` (4) | `executeCommandLine` 已弃用重载在 Windows 下的基础命令执行 | `commandType`、`environment`、`workDirectory`、`timeout` 透传分支及非 Windows 下全部跳过；源 API 已标记 `@Deprecated`（推荐 `ProcessExecutor`） | 不建议继续投入 |
| `OptimizerExtensions.kt` | `OptimizerExtensionsTest.kt` (4) | 字符串/列表/集/映射优化、通用与字节优化器、空集合短路 `optimizedIfEmpty` | 无实质缺口 | 已充足，纯单测 |
| `PlatformExtensions.kt` | `PlatformExtensionsTest.kt` (6) | 通用 `Ref.mergeValue`、`checkCancellation` 基础路径、`cancellable`、`runCatchingCancellable`、`Segment.contains`、`findKeywordsWithTextRanges`、`mergeTextRanges` | `checkCancellation(InvocationTargetException / cause)` 嵌套展开、`ASTNode` / `LighterASTNode`、`PsiElement` 指针/位置/引用展开、`PsiBuilder.lookup`、`runSmartReadAction`、`executeWriteCommand`、`addExtensionPointListener` | 纯单测 + 轻量 `BasePlatformTestCase` 分包测试（建议拆出 IDE PSI/AST 相关用例） |
| `RecursionExtensions.kt` | `RecursionExtensionsTest.kt` (8) | `withRecursionGuard`、`runWithRecursionGuard`、`withContextRecursionGuard`、`runWithContextRecursionGuard` 含重入拦截、`key == null` 与 `StackOverflowError` / `StackOverflowPreventedException` 兜底 | 跨线程隔离性与多层嵌套不同 `name` 的并发清理验证较简 | 已充足，纯单测 |
| `ReflectionExtensions.kt` | `ReflectionExtensionsTest.kt` (7) | `isClassPresent`、`toClass`、`toKClass`、`isGetter`、`isSetter`（含指定属性名与参数数量负向用例） | `Type.genericType(index)` 与 `toClass()` / `toKClass()` 异常类路径测试缺失 | 高（补 `genericType`），纯单测 |
| `StdlibExtensions.kt` | `StdlibExtensionsTest.kt` (46) | 字符串裁切/包围/分割/空白与换行检查/字面量转义/大小写单词转换/字节布尔与 UUID/路径规范化与转换/强转等绝大多数函数 | `EMPTY_OBJECT`、`pass()`、未使用的字符索引查找 `indexOf`/`lastIndexOf` 与 `indicesOf(char/text, startIndex, ignoreCase, limit)` 批量匹配、`isIdentifier`/`isIdentifierChar`、`isEscapedCharAt` 奇数/偶数反斜线、`toClasspathUrl` 及 `substringIn` 逆序下标等未完全覆盖 | 纯单测（补 `indicesOf`、`isIdentifier`、`isEscapedCharAt`） |
| `StdlibFastExtensions.kt` | `StdlibFastExtensionsTest.kt` (21) | 已弃用 `equalsFast`/`equalsAnyFast` 与 `trimFast`、`splitFast`、`joinToStringFast` 一致性测试 | 已全面覆盖 | 已充足，纯单测 |
| `StdlibFastExtraExtensions.kt` | `StdlibFastExtraExtensionsTest.kt` (21) | `matchesPath`（含 `acceptSelf` / `strict` / `trim`）、`toDelimited*` 全系列与 `toDelimitedString` | 已全面覆盖 | 已充足，纯单测 |
| `TextExtensions.kt` | `TextExtensionsTest.kt` (4) | `QuotePattern` / `EscapePattern` 委托、`transformAndKeepQuotes`、`TextRange.unquote` | `transformAndKeepQuotes` 与 `TextRange.unquote` 的单侧引号/空串边界用例可更细化 | 纯单测 |

注：测试根目录下的 `DelegatedIconTest.kt` (1) 与 `UiExtensionsTest.kt` (2) 实测对象属于 `core/ui/`，存在测试包归属错位。

#### B. `core/` 子包（按功能域汇总）

| 子包 | 生产 / 测试类（辅助）/ `@Test` | 已覆盖行为 | 主要缺口与不建议投入项识别 | 推荐形态 |
| --- | --- | --- | --- | --- |
| `accessor/` | 10 / 1 (+1) / 9 | Kotlin 成员/静态属性与函数访问及 1 项非法静态访问异常 | **缺口**：`execute` / `executeOnly` 异常吞错与日志去重、`AccessorDelegate`（`getValue`/`setValue`、`Empty*` 异常、`JavaField*` / `JavaMethod*` / `KotlinGetter*` / `KotlinSetter*`）、`AccessorProviderImpl` 类型不匹配（`ClassCastException`）、`targetClassName = null` 运行时推断 | 纯 Kotlin 单测（补充 `AccessorTest`） |
| `annotations/` | 5 / 0 / 0 | 仅编译期注解声明（`@CaseInsensitive`、`@Fast`、`@Inferred`、`@Optimized`、`@RecursionSensitive`） | **无需单测**：纯标记型注解载体，无运行时逻辑 | 无需单测 |
| `codeInsight/` | 13 / 0 / 0 | `DocumentationBuilder` 仅在跨包测试中通过 `buildDocumentation` / `applyImageScaling` / `applyFailurePolicy` 间接验证图片标记处理 | **值得补测**：`DocumentationBuilder`（`section` / `getSections` / `buildSections` / `removeImage` / `replaceImage` / `resizeImage` / `clearTextIconMarkers`）、`ContainerBasedMover` 抽象核心移动逻辑、`LimitedCompletionProcessor` 截断计数、`AddCharInsertHandler` / `AddParenthesesInsertHandler`；**不建议投入**：`CompletionContext`、`GlobalCompletionContext`、`GlobalBasedCompletionContext`、`DocumentationContext`、`HintsContext`、`TemplateBuilderExtensions`、`TemplateEditingFinishedListener` 等纯上下文/薄包装 | 纯单测（`DocumentationBuilder`、`LimitedCompletionProcessor`）+ 平台集成（`ContainerBasedMover` 具象桩测试） |
| `collections/` | 7 / 7 / 154 | 覆盖 `ArrayExtensions`、`CollectionBuilders`、`CollectionExtensions`、`CollectionExtraExtensions`、`CollectionFastBuilders`、`CollectionFastExtensions`、`CollectionFastExtraExtensions` | `CollectionFastExtensions` 中 `filterIsInstanceFast` / `findIsInstanceFast` 等细节充分；`CollectionExtraExtensions.getOne` 多项取值仅覆盖 1 个；整体已属高覆盖标杆 | 纯单测 |
| `coroutines/` | 1 / 1 / 11 | `Flow.chunked`（分块/尾块/异常 size）与 `Flow.toLineFlow`（拼接/多行/无换行结尾/空块） | 无明显缺口（仅 `FlowExtensionsTest` 末两个测试方法输入完全重复，见第 4 节审计） | 纯单测 |
| `data/` | 6 / 3 / 21 | `HtmlService.areEquivalent` 烟雾、`JsonService` + `JsonOptions` + `JsonExtensions`（字符串/流/BOM/JSON5/对象解析与深合并）、`MarkdownService` + `MarkdownOptions`（GFM/CommonMark/BOM） | `HtmlService` 等价判定（不同 class 顺序、属性缺失、大小写标签、`<pre>` 保留空白、混合类型节点）仅 1 个烟雾测试；`JsonOptions.format`（自定义 `Json` 实例注入）及 `JsonService` 错误 JSON 输入直调路径可补 | 纯 Kotlin 单测 |
| `diff/` | 1 / 0 / 0 | `DiffWindowWrapper`（基于内部反射调用 `DiffWindow.show` 与前置窗口） | **不建议投入**：重度耦合 Swing 窗口弹出与内部私有成员反射的 UI 包装器 | 暂不建议投入 |
| `editor/` | 1 / 1 / 3 | `EditorService.selectElement` 与 `selectElements`（单选/多光标） | 空列表传参、跨文档异常边界可按需补充 | 平台集成（已具备） |
| `execution/` | 7 / 2 / 10 | `CommandLineExecutor`（Windows 中文编码）、`ProcessExecutor`（echo/无指示器/UTF-8/git/stderr/超时/外部取消与当前线程指示器取消） | `ExecutionTimeouts` 常量、未测 `CommandLineService`（如打开终端/命令拼装）及 `ShowDiffWindowHyperlinkInfo`（UI 超链接弹窗胶水）；后者属高 UI 胶水，不建议单测 | `ProcessExecutor` 已充分；UI filter 不建议投入 |
| `fixes/` | 4 / 0 / 0 | `DeleteStringByElementTypeFix`、`InsertMissingTokenFix`、`InsertStringFix`、`ReplaceStringFix` 均 0 直接或间接测试引用 | 4 个通用 QuickFix 的写操作、越界/空串早退及 `moveCaretToOffset` 逻辑较简洁，适合轻量集成验证（特别是 `DeleteStringByElementTypeFix` 的子节点范围删除分支） | 平台集成测试（轻量文本夹具） |
| `inspections/` | 2 / 2 / 15 | `InspectionService`（高亮降级与工具状态查询）、`SuppressionService`（文件级/属性级 `# noinspection` 注释识别） | `InspectionService` 与 `SuppressionService` 核心逻辑均已覆盖（`SuppressionService` 继承树向父节点递归检查尚可补深层嵌套测试） | 平台集成（已具备） |
| `intentions/` | 2 / 0 / 0 | `CopyToClipboardIntention`、`OpenUrlIntention`（抽象基类） | 逻辑极薄（1 个分支 + `ModCommand.copyToClipboard`/`openUrl`），**不建议单独为抽象基类建测**，随具体语言 Intention 集成测试验证即可 | 不建议单独投入 |
| `match/` | 18 / 15 / 99 | `AntMatcher`、`GlobMatcher`、`KeywordMatcher`、`PathMatcher`、`RegexBasedAntMatcher`、`RegexBasedGlobMatcher`、`RegexMatcher`、`TextMatcher`、`date/`（3 文件全测）、`similarity/`（6 文件与淘汰基准全测） | **缺口**：`MatchService` 仅测试 `matchesPatterns` 与 `matchesAntPatterns`，未直接测 `matchesPattern`、`matchesAntPattern`、`matchesRegex` 及 `input == null` 分支；`SimilarityMatchResult.render()`（格式化百分比输出）未测 | 纯 Kotlin 单测 |
| `math/` | 9 / 8 / 41 | 词元/表达式/操作符/结果模型、`NumberExtensions`（四舍五入与边界截断）、`TextMathExpressionScanner`、`TextBasedMathExpressionEvaluator` 与 `TokenBasedMathExpressionEvaluator` | **缺口**：`TokenBasedMathExpressionEvaluator.evaluateOrNull` 与 `TextBasedMathExpressionEvaluator.evaluateOrNull` 均 0 覆盖；`TokenBasedMathExpressionEvaluator` 的除零、`NaN`、括号不匹配、缺失操作数等异常用例缺失；`TextBasedMathExpressionEvaluator` 空表达式/空白表达式失败路径未测 | 纯 Kotlin 单测 |
| `navigation/` | 1 / 0 / 0 | `NavigationElement`（`FakePsiElement` 委托包装） | **不建议投入**：纯属性透传包装，且依赖具体语言 PSI presentation，随导航集成测试覆盖更合适 | 不建议单独投入 |
| `optimizer/` | 4 / 2 / 22 | `ByteOptimizer` 往返转换；`Optimizer` 与 `OptimizerFactory`（String/List/Set/Map/StringList/StringSet/小集合阈值/Hash 策略跳过/`create`/`get`/`getTyped`） | `StringListOptimizer`/`StringSetOptimizer` 的 `ImmutableList`/`ImmutableSet` 重入分支与 `ObjectListOptimizer` 的 fastutil `ObjectImmutableList` 跳过分支可补 | 纯 Kotlin 单测（已很充分） |
| `options/` | 2 / 1 / 7 | `OptionProvider`（含环境变量回退优先级与重载，测试放在 `core/op/`） | **缺口**：测试包名 `core.op` 与生产包名 `core.options` 不一致；`OptionsService` 为纯 IDE 设置对话框跳转与内部反射调用（`PluginManagerConfigurable.openMarketplaceTab`），**不建议投入单测** | `OptionProvider` 已充分；`OptionsService` 不建议投入 |
| `psi/` | 11 / 1 / 7 | `PsiService` 注释附着链条、兄弟注释分组及文本/Markdown 注释渲染 | **重大缺口**：`PsiService` 的前半部分方法（`getDefaultPresentableText`、`toDefaultPresentableString`、`collectBetween`、`collectBetweenBounds`、`collectBetweenLenientBounds`、`isBeforeLeftBound*`、`containsLineBreak`、`containsBlankLine`、`findAcceptableElementInStructureView`、`findTextStartOffsetInView`、`getReferenceElement`、`getSpaceExtendedTextRange`）全部未测；`PsiFileService`（3 个偏移与区间查询函数）、`FilteredRequestResultProcessor`、`PsiCompositeReference` 与 `LightElementBase` 均 0 测试 | 平台集成 + 纯/Mock PSI 单测 |
| `select/` | 2 / 0 / 0 | `SelectExtensions` 在 `config/`、`lang/` 测试中被广泛间接调用（`one`、`list`、`oneBy`、`listBy`） | `PsiSelectExtensions`（按 `IElementType?` / `TokenSet?` 过滤序列）与 `SelectExtensions` 的空边界未有独立测试 | 纯单测 + 轻量 PSI 单测 |
| `sequences/` | 3 / 3 / 17 | `SequenceBuilders`（BFS/DFS/空种子）、`SequenceExtensions`（过滤与短路处理）、`WalkingSequence` & `WalkingContext` | 无明显缺口 | 纯 Kotlin 单测 |
| `text/` | 12 / 8 / 133 | `ColorPattern*`、`EscapePattern*`、`HtmlBuilder`、`QuotePattern*`、`TextPattern*`、`TextService` | `QuotePatterns.CommandLine`（单引号模式）与自定义 `lenient = false` 形态未测；`QuotePatternTest` 未测试保留引号边界以外的异常输入 | 纯 Kotlin 单测（已很充分） |
| `ui/` | 8 / 5* / 12 | `DelegatedIcon`（根目录）、`UiExtensions`（`Color.component1..4` 根目录）、`EntryListTableModel`、`ObservablePropertyExtensions`、`UiDslExtensions.toMutableProperty` | `threeStateCheckBox.kt` 中的 `MutableMap<*, Boolean>.toThreeStateProperty()` 可作纯逻辑补测；其余 Swing/UI DSL 扩展（`smaller`、`smallerFont`、`textFieldWithHistoryWithBrowseButton`、组件绘图 `toImage`/`toLabel` 等）与 `UiService.getHandCursor()` **属于高 UI 胶水/薄封装，不建议投入测试** | 仅建议补 `toThreeStateProperty` 纯单测及修正 2 个根测试位置 |
| `util/` 根包 | 15 / 12 (11类+1辅助) / 110 | `CallbackLock`、`Entries`、`KeyAccessors`、`Keys`、`ModificationTrackers`、`ProcessorFactory`、`ProcessorScope`、`RangeInfos`、`ReadWriteAccess`、`TemplateInfos`、`Tuples` | **缺口**：`CachedValues.kt`（`createCachedValue`、`getCachedValue`、`getCachedValueOnDemand`）0 覆盖；`ImageFrameInfo` 仅在 `ImageIoServiceTest` 间接覆盖 `of`，未测 `canApply()` 与 `merge(info1, info2)`；`Processors.kt` 中带 `predicate` / 独立开闭类用法完全由 `ProcessorFactory` 覆盖，已满足；`TestUserData.kt` 为空转辅助类 | 纯单测 + 轻量 PSI 缓存测试（`CachedValues`） |
| `util/cache/` | 7 / 1 / 11 | `CacheBuilder`、`CancellableCache`、`CancellableLoadingCache`、`TrackingCache`、`TrackingLoadingCache`、`NestedCache`、`NestedLoadingCache` | 整体覆盖完整；可补充 `TrackingCache.invalidateAll` / `NEVER_CHANGED` 与多线程穿透一致性细节 | 纯 Kotlin 单测 |
| `util/io/` | 17 / 9 / 65 | `ArchiveService`、`DataIoExtensions`、`FileExtensions`、`ImageInputStreamAdapter`、`ImageIoService`、`IoService` / 流包装、`PathExtensions`、`PathService`、`SkipInputStream` | **缺口**：`ArchiveService.extract` 的异常压缩包、路径穿越（Zip Slip）防御或外部 7z 回退分支、未知/无扩展名自动探测分支；`PathService.makeExecutable`（Posix 非 Windows）；`IoOptions` 自定义非法边界（`bufferSize <= 0` 已 coerceAtLeast(1) 未验证）；`toFileOrNull` 非法字符返回 `null` 未测 | 纯 Kotlin 单测 |
| `util/markers/` | 3 / 2 / 2 | `OnceMarker`、`ToggleMarker` | 并发线程安全与默认接口行为较简单，已充足 | 纯 Kotlin 单测 |
| `util/metadata/` | 5 / 3 (1类+2辅助) / 40 | `MetadataMapBase` / `MetadataMapOnKeyFMap`（空判断、`KeyNormal`/`KeyWithDefault`/`KeyWithProducer`、set/clear/copy/merge） | `MetadataMapAndUserDataHolderBase` 同时作为 `UserDataHolder` + `MetadataMapOnKeyFMap` 的双通道隔离尚未直接验证 | 纯 Kotlin 单测 |
| `util/net/` | 4 / 2 / 9 | `DownloadService`（正常下载/SHA256 校验与不匹配清理/5xx 重试/404 不重试）、`ProxyService`（解析/描述/排除/环境变量） | `DownloadService` 断流/限速检查（`minSpeedBytesPerSecond`）、最大时长超时（`maxDuration`）、408/429 可重试 4xx、进度汇报 `RawProgressReporter` 与协程取消清理；`ProxyService.resolve` 的 JVM 系统属性回退分支 | 纯 Kotlin 单测（本地 `HttpServer` Mock） |
| `util/properties/` | 3 / 1 / 1 | `ObservableProperty`（`observe` 与 `fromDelimitedString`） | 仅 1 个 `@Test`，未覆盖多个衍生属性连锁监听、`null` 值或重复赋值不触发回调行为 | 纯 Kotlin 单测 |
| `util/recursion/` | 3 / 0 / 0 | 通过根级 `RecursionExtensionsTest` 覆盖（8 `@Test`） | 仅缺多线程并发场景下各线程 `ThreadLocal<MutableMap<String, RecursionGuard>>` 独立清理与内存防泄漏断言 | 纯 Kotlin 单测 |
| `util/stream/` | 2 / 3 (2类+1辅助) / 143 | `PushStream` 与 `BiPushStream` 全部源构建、转换、过滤、截断、终止算子及树遍历辅助（`descendants` / `edges` / `nodeDepths`） | 极充分，几无逻辑缺口 | 纯 Kotlin 单测 |
| `util/system/` | 1 / 0 / 0 | `WindowsRegistryService.getStringValue` | 强依赖 Windows JNA 与 `reg query` 命令行，仅非 Windows 早退可纯测；Windows 下属受限外部环境测试 | 外部环境受限测试（仅补非 Windows 防御或受限环境烟雾） |
| `util/values/` | 4 / 5 / 39 | `ConvertibleValue`、`LazyValue` & `LazyValue.Builder`（含 32 线程并发压测）、`ReversibleValue`、`SoftValue` | `SoftValue` 未测工厂返回 `null` 或 GC 释放后重建场景（非必需）；整体极充分 | 纯 Kotlin 单测 |
| `vfs/` | 2 / 2 / 5 | `VirtualFileBomService`（检查/添加/移除 UTF-8 BOM）、`VirtualFileService`（`isLightFile`/负向类型判断/`findDirectory`） | `VirtualFileService.findFiles(AnActionEvent, deep)` 未测、`isInArchiveFile` 正向用例（如 Jar/Zip 内虚拟文件）缺失 | 平台集成测试 |

\*注：`ui/` 包内 3 个测试类位于 `core/ui/`，另有 2 个错位置于 `core/` 根目录。

### 3.3 `base/` 模块（38 生产 / 3 测试类）

| 子包 | 生产文件 | 测试情况 | 已覆盖行为与主要缺口 | 可测试性与投入建议 |
| --- | --- | --- | --- | --- |
| 根包 | `ChronicleBaseBundle.kt`、`ChronicleModificationTrackers.kt` | 0 测试 | `ChronicleBaseBundle` 为标准资源包薄包装（无需专测）。`ChronicleModificationTrackers` 包含基于通配模式/定义类型/规则路径动态创建 `ScriptFileMap` 追踪器及 `expression(ParadoxExpressionElement)` 提取逻辑，完全未测 | 中；`ChronicleModificationTrackers` 可配合轻量平台测试验证追踪器触发 |
| `base/analysis/` | `ChronicleAnalysisManager.kt` | 0 测试 | `isExcludedRootFilePath`、基于名称/根路径的文件过滤与刷新触发逻辑；其中 `isExcludedRootFilePath` 等纯路径过滤判断与索引刷新边界未测 | 中；纯函数可单测，刷新/重解析属平台副作用调度 |
| `base/annotations/` | `ChronicleAnnotationService.kt` + 4 个注解 | 0 测试 | 4 个注解无需测试；`ChronicleAnnotationService.check` 结合 `ParadoxDefinitionTypeExpression` 解析注解限定条件（文件含 TODO 标记待重构移除），可暂观察 | 低（待重构移除组件不建议重投入） |
| `base/data/` | `ChronicleJsonModels.kt`、`ChronicleJsonService.kt` | 0 直接测试 | `ChronicleJsonModels` 为纯 `@Serializable` 数据模型（无需专测）；`ChronicleJsonService` 懒加载 `/data/game_type_metadata_list.json5` 与 `/data/config_group_data_list.json5` 内置资源反序列化未见直接加载断言（仅资源完整性受 JSON5 解析校验影响） | 高；建议补 1 个纯单测校验内置 JSON5 数据文件可正确反序列化为非空元数据列表 |
| `base/help/` | `ChronicleHelpProvider.kt`、`ChronicleHelpTopics.kt` | 0 测试 | `ChronicleHelpProvider.getHelpPageUrl(helpTopicId)` 对 7 个帮助主题 ID 与未知主题返回 `null` 的纯映射逻辑未测 | 高；极轻量纯 Kotlin 单测 |
| `base/io/` | 6 文件（3 接口 + 3 实现） | **3 测试类（10 `@Test`）** | `ChronicleDataPathServiceTest`（2）：覆盖 6 个目录与 `texconvExePath`；缺 `ensureTexconvExePath`、`imagesToolCachePath`、以及 `lintResultsPath`（实现为 `lint-results`，与 KDoc `lintResults` 存在轻微命名差异），且直接写用户主目录。`ChronicleGitServiceTest`（6）：覆盖远程校验/克隆/拉取/同步；缺命令行异常/超时/取消、分支参数边界。`ChronicleSqliteServiceTest`（2）：覆盖按 `Path` 和 `Database` 执行 SQL；缺事务/批量/错误 SQL 异常处理。 | 中高；`ChronicleSqliteServiceTest` 应移除 `BasePlatformTestCase` 改为纯单测；`ChronicleDataPathService` 应隔离路径测试避免污染用户主目录 |
| `base/listeners/` | `ChronicleLifecycleListener.kt`、`ChronicleSettingsMigrationListener.kt` | 0 测试 | `ChronicleLifecycleListener` 明确带有 `ApplicationManager.getApplication().isUnitTestMode` 早退保护，属平台启动编排；`ChronicleSettingsMigrationListener` 包含 XML 字符串迁移逻辑（含 v1 -> v2 标签结构替换），可提取纯函数测试 | `LifecycleListener` 无需专测；`SettingsMigrationListener` 迁移转换逻辑具备可测性 |
| `base/notification/` | `ChronicleNotificationGroups.kt` | 0 测试 | **不建议投入**：纯 IntelliJ `NotificationGroupManager` 薄取值包装器 | 无需单测 |
| `base/settings/` | 17 文件（8 `*Settings.kt`、6 `*Configurable.kt`、3 `*Dialogs.kt`） | 0 专属测试（跨包仅读取状态字段） | 6 个 `*Configurable` 与 3 个 `*Dialogs` 为 Swing UI 布局与设置面板绑定（不建议单测）。但多个 `*Settings.kt` 内含可观的业务状态逻辑：**`ChronicleSettings`**（`HierarchyState.showDefinitionsInCallHierarchyByBindings`、`State.ignoredFileNameSet` 解析计算）、**`ChronicleProfilesSettings`**（`fromRootInfo`、`finalGameType`、`finalGameDirectory`、`qualifiedName`、`copyModDependencies` 等）、**`ChronicleIntegrationSettings`**（`TigerHighlightState` 状态映射），当前均无直接单元测试 | 高（状态类纯计算/推导方法）+ 不建议投入（`*Configurable` / `*Dialogs`） |

### 3.4 `model/` 模块（106 生产 / 0 专属测试）

鉴于 `model/` 包含大量数据模型、常量与枚举，必须严格区分 **A. 含实质逻辑（解析、构造、匹配、转换、校验）的类型** 与 **B. 纯数据载体 / 纯枚举 / 常量容器（无需单独测试）**。

#### A. 包含解析 / 构造 / 匹配 / 转换 / 校验逻辑的类型（共 21 个文件，推荐针对性补测）

| 子包 | 文件 | 逻辑性质 | 当前覆盖情况 | 推荐测试形态与优先重点 |
| --- | --- | --- | --- | --- |
| 根包 | `ParadoxGameType.kt` | 游戏 ID 映射（`get` / `getSpecific` / `getAll` / `getAllSpecific`）与字节优化 `optimized`/`deoptimized` | 跨包被大量间接调用，但 `Core` 与 `Specific` 筛选、未知 ID 返回 `null` 无直接单测 | 纯 Kotlin 单测 |
| 根包 | `ParadoxFileGroup.kt` | 基于 `ParadoxPath` 与文件名后缀分组（`resolve`、`resolvePossible`，含 `descriptor.mod` 文件名敏感判定） | `resolvePossible` 在 `ChronicleSnapshotTest` 与 `MarkdownExtensionManagerTest` 间接用到；`resolve(ParadoxPath)` 含多约束分支无专测 | 纯 Kotlin 单测 |
| 根包 | `ParadoxLocalisationType.kt`、`ParadoxScriptedVariableType.kt` | 基于路径约束与 PSI/VFS 文件类型解析本地化分类及全局变量分类（`resolve` 多重载 + 字节优化） | 无直接单测 | 纯 Kotlin 单测（`ParadoxPath` 重载）+ 轻量 PSI |
| 根包 | `ParadoxFileInfo.kt`、`ParadoxRootInfo.kt`、`ParadoxDefinitionInfo.kt`、`ParadoxInlineMathArgument.kt` | `isPossible`/`isTopFromRoot`/`inMainEntry`/`inExtraEntry`/`isValid`/`invalidate`；`RelatedImageInfo.isPrimaryKey`/`RelatedLocalisationInfo.isPrimaryKey` 启发式主图标/主名称键识别；内联数学指针绑定 | `ParadoxFileInfo` / `ParadoxRootInfo` 在 `ParadoxAnalysisServiceTest` 间接创建；`isPrimaryKey()` 等无专测 | 纯单测 + 轻量 `Mock` / `LightVirtualFile` |
| 根包 | `ReferenceLinkType.kt` | 多协议引用链接生成器（`cwt:`、`pdx.sv:`、`pdx.d:`、`pdx.l:`、`pdx.p:`、`pdx.m:` 等 `createLink` 格式化） | 无任何测试引用（0 覆盖） | 纯 Kotlin 单测（极易测试、收益高） |
| 根包 | `_extensions.kt` | `ParadoxGameType?.orSpecific()` / `orDefault()` 与 `ModifierInfo`/`ParameterInfo` <-> LightElement 互转扩展 | `orSpecific` 跨包隐含使用；互转辅助无专测 | 纯单测（`orSpecific`） |
| `analysis/` | `ParadoxRootMetadataImpls.Game.kt`、`ParadoxRootMetadataImpls.Mod.kt` | 游戏/模组元数据推导（`gameId` 识别、`version` 从分支文件末段提取、`Steam` 来源判定、`picture` 路径前缀补全） | 在 `ParadoxRootMetadataUtilTest` 间接构造验证（需结合真实测试夹具） | 平台/夹具单测 |
| `constraints/` | `ParadoxPathConstraint.kt`、`ParadoxGameTypeConstraint.kt`、`ParadoxSyntaxConstraint.kt`、`ParadoxReferenceConstraint.kt` | 路径、游戏版本、语法兼容性（`sinceGameVersion`）、PSI 引用约束策略矩阵 | 仅通过语言集成测试间接触发；`ParadoxPathConstraint` / `ParadoxGameTypeConstraint` 与 `ParadoxSyntaxConstraint.getTestResult` 无系统性单测 | 纯单测（Path/GameType/Syntax）+ 平台集成（Reference） |
| `data/annotated/` | `ParadoxAnnotatedDataPresets.kt` | 各预设注解数据 `render()` 与 `toComment()` 引号拼接与默认占位符 `?` 格式化 | 在 `ParadoxScriptTextAnnotatedRenderer` 快照测试中端到端验证 | 快照集成覆盖，独立单测非急需 |
| `expressions/` | `ParadoxDefinitionTypeExpression.kt`、`ParadoxDefinitionSubtypeExpression.kt`、`ParadoxConditionalBlockExpression.kt` | 点分定义类型/子类型拆解、子类型 `&`/`!` 布尔匹配、条件化块 `!PARAM` 匹配 | 0 专属单元测试（均仅在 `lang/`/`config/` 解析时隐含运行） | **高优先纯 Kotlin 单测**（无任何平台依赖，业务极核心） |
| `paths/` | `CwtConfigPath.kt`、`ParadoxMemberPath.kt`、`ParadoxPath.kt` | 路径解析/反引号 `/` 转义还原、相对路径 `resolve`/`relativize`（含通配符）、`normalize` 驻留、`matchesParent`/`matchesExtension` | 仅 `ParadoxMemberServiceTest`（L766-800 区域）有 `ParadoxMemberPath` 操作验证，`ParadoxAnalysisServiceTest` 仅调用 `ParadoxPath.resolve`；`CwtConfigPath` 反引号转义逻辑与 `ParadoxPath.relativize`/`matchesParent`/`matchesExtensions` 均缺专测 | **高优先纯 Kotlin 单测** |
| `scope/` | `ParadoxScopeResolver.kt`（含 `ParadoxScope`、`ParadoxScopeContext` 静态入口与栈切换逻辑） | 作用域 ID 规范化（`any`/`all` 等价处理）、`resolveScope` 索引分配、`resolveScopeContext(map)`、`resolveNextScopeContext` 作用域栈/from/prev 压栈传递、`toScopeMap`/`toPresentableString` | 0 专属单元测试（仅通过跨包高层作用域推理测试间接使用） | **高优先纯 Kotlin 单测** |
| `type/` | `CwtTypeResolver.kt`、`ParadoxTypeResolver.kt` | 文本到 `ParadoxType`/`ParadoxExpressionType` 推断（引号/yes-no/int/float/string）、`?= / ? =` 安全赋值分隔符与 PSI 元素角色解析 | 仅跨包快照测试间接使用，无 `Resolver` 文本推断边界单测 | 纯 Kotlin 单测（文本/分隔符重载） |
| `tools/` | `ParadoxModInfo.kt`、`ParadoxModSetInfo.kt` | `toModInfo` / `toModSetInfo` / `toModDependency` / `toModDependencies` 模组配置集合模型转换与过滤 | 无直接单测 | 纯单测 + 夹具（`toModDependency` 调用 `ParadoxMetadataUtil`） |

#### B. 纯数据类 / 纯枚举 / 常量载体 / 薄键访问器（共 85 个文件，无需单独单元测试）

1. **常量与正则/字符串载体（7 个）**：`constants/` 下 `ChronicleConstants.kt`、`ChronicleStrings.kt`、`ChronicleUrls.kt`、`CwtConfigTextPatterns.kt`、`CwtConfigTextPatternSets.kt`、`ParadoxDefinitionTypes.kt`、`ParadoxDefinitionTypeSets.kt`（以及 `scope/ParadoxScopeConstants.kt`、`constraints/_extensions.kt`）。
2. **索引与注入纯数据 DTO（18 个）**：`index/` 全包 15 个文件（`CwtConfigIndexInfo.kt`、`CwtConfigSymbolIndexInfo.kt`、`IndexInfo.kt`、`ParadoxIndexInfo.kt` 及各具体索引 DTO）、`injection/` 全包 3 个文件（`ParadoxLocalisationTextInjectionInfo.kt`、`ParadoxParameterValueInjectionInfo.kt`、`ParadoxPathInjectionInfo.kt`）。
3. **纯数据 info / 上下文接口 / 枚举与策略标记（60 个）**：包括根包其余纯模型与接口（`CwtConfigSymbolInfo.kt`、`ParadoxComplexEnumValueInfo.kt`、`ParadoxDefineInfo.kt`、`ParadoxDefineNamespaceInfo.kt`、`ParadoxDefineVariableInfo.kt`、`ParadoxDefineVariableKey.kt`、`ParadoxDefinitionCandidateInfo.kt`、`ParadoxDefinitionSource.kt`、`ParadoxEconomicCategoryInfo.kt`、`ParadoxEconomicCategoryModifierInfo.kt`、`ParadoxGameTypeInfo.kt`、`ParadoxModifierInfo.kt`、`ParadoxParameterContextInfo.kt`、`ParadoxParameterContextReferenceInfo.kt`、`ParadoxParameterInfo.kt`、`ParadoxTargetInfo.kt`、`ParadoxTextColorInfo.kt`）、`analysis/` 中的抽象接口与 `@Serializable` 数据结构体（`ParadoxGameTypeMetadata.kt`、`ParadoxRootMetadata.kt`、`ParadoxRootMetadataInfo.kt`、`ParadoxRootMetadataInfoImpls.Game.kt`、`ParadoxRootMetadataInfoImpls.Mod.kt`）、`policies/` 全包 5 个纯枚举（`ImageCacheCleanupPolicy.kt`、`ImageRenderFailurePolicy.kt`、`ParadoxDiffGroupingPolicy.kt`、`ParadoxHierarchyGroupingPolicy.kt`、`ParadoxLocalisationGenerationStrategy.kt`）、`overrides/` 2 文件（`ParadoxOverrideResult.kt`、`ParadoxOverrideStrategy.kt`）、`type/` 下 10 个纯枚举（`CwtExpressionRole.kt`、`CwtExpressionType.kt`、`CwtMemberRole.kt`、`CwtSeparatorType.kt`、`CwtType.kt`、`ParadoxExpressionRole.kt`、`ParadoxExpressionType.kt`、`ParadoxMemberRole.kt`、`ParadoxSeparatorType.kt`、`ParadoxType.kt`）、`data/annotated/`（`ParadoxAnnotatedData.kt`、`ParadoxAnnotatedLevel.kt`）、`expressions/ParadoxExpression.kt`、`scope/ParadoxScopeContextInferenceInfo.kt`、`scope/_accessors.kt` 及根包 `_accessors.kt`。

---

## 4. 既有测试结构规范审计（重点）

依据 [`guidelines/testing.md`](../guidelines/testing.md) 对既有的 **113** 个测试类（`core/` 109 + `base/` 3 + `ChronicleIconsTest` 1）执行全面规范审计，统计维度包括：`@Test` 粒度（一对一 / 多对一 vs 一对多）、`@see` 目标类标注、`// region ... // endregion` 逻辑分组、`BasePlatformTestCase` 使用必要性、条件跳过与环境副作用。

### 4.1 规范维度量化统计

| 规范维度 | 达标数量 / 情况 | 缺失或异常情况 | 总体评价 |
| --- | --- | --- | --- |
| `@see` 目标注解标注 | 80 个测试类完整标注了 `@see`（`core/` 76 个 + `base/` 3 个 + `ChronicleIconsTest` 1 个），占比 **70.8%** | 33 个 `core/` 测试类完全缺失 `@see`（集中于根级 15 个测试类、`collections/` 全部 7 个类、`coroutines/FlowExtensionsTest`、`sequences/SequenceBuildersTest`、`SequenceExtensionsTest`、`text/TextServiceTest`、`ui/ObservablePropertyExtensionsTest`、`UiDslExtensionsTest`、`util/KeyAccessorsTest`、`KeysTest`、`util/io/DataIoExtensionsTest`、`PathExtensionsTest`、`core/UiExtensionsTest`、`DelegatedIconTest`、`match/similarity/SimilarityMatchServiceBenchmarkTest`）；另外 `base/io/ChronicleDataPathServiceTest` 仅写 `@see ChronicleDataPathService` 而缺少实现类 `@see ChronicleDataPathServiceImpl` | 中等；新迁移测试普遍有 `@see`，早期根包与集合包历史测试缺口集中。 |
| `// region ... // endregion` 分组 | 38 个较复杂的 `core/` 测试类使用了 `// region` 分组（共 230 处） | 部分多职责测试类未使用 `// region`，或存在半覆盖遗漏（如 `StdlibExtensionsTest` 中 `L117-220` 与 `PlatformExtensionsTest` 前 2 个测试方法、`ReflectionExtensionsTest` 前 3 个测试方法游离于 `// region` 之外）；`core/collections/CollectionExtensionsTest`（30 `@Test`）与 `core/util/KeysTest`（12 `@Test`） / `KeyAccessorsTest`（17 `@Test`） / `util/io/IoServiceTest`（12 `@Test`）篇幅较长却全无 `// region` 分组 | 良好；单测体量越大时收益越明显，上述 4 个长类建议补全。 |
| `BasePlatformTestCase` 继承 | 9 个测试类（含 `ChronicleIconsTest`、`EditorServiceTest`、`InspectionServiceTest`、`SuppressionServiceTest`、`PsiServiceTest`、`VirtualFileBomServiceTest`、`VirtualFileServiceTest`、`ProcessExecutorTest`、`ChronicleGitServiceTest`）确有平台夹具 / 应用环境需求 | **`base/io/ChronicleSqliteServiceTest` 存在不必要继承**：测试全篇仅读写临时目录中的 SQLite `.db` 文件，未使用 `myFixture` 或 `project`，完全可退化为纯 JUnit4 单元测试 | 极少误用，仅 1 处应重构降级。 |
| 包路径与命名规范 | 110 / 113 个测试类的包路径与生产包完全一致 | **3 处包归属错位**：`DelegatedIconTest`（实测 `core.ui.DelegatedIcon`）与 `UiExtensionsTest`（实测 `core.ui.UiExtensions`）留在 `core` 根目录；`OptionProviderTest` 置于 `core.op`（生产包为 `core.options`） | 建议迁移对齐。 |
| 静默跳过与测试隔离 | 0 处 `@Ignore`（`misc/` 实验类除外） | 5 个测试类使用了 `Assume.assumeTrue`（`ExecutionExtensionsTest`、`CommandLineExecutorTest`、`ProcessExecutorTest`、`DownloadServiceTest`、`ChronicleGitServiceTest`）；`ChronicleDataPathServiceTest` 直接使用真实 `~/.windea/chronicle` 目录；`SimilarityMatchServiceBenchmarkTest` 运行时动态翻转全局 `ChronicleCapabilities.General.recordCacheStats` | 整体无静默吞错问题，仅本地目录与全局状态开关需注意并行隔离。 |

### 4.2 单个 `@Test` 覆盖多个独立测试点（一对多）详细清单与拆法建议

审计发现 **20** 个测试类中存在明显“单个 `@Test` 方法内捆绑多个相互独立 API 或独立测试场景”的案例（尤以 `PsiServiceTest` 全部 7 个方法嵌套 `run { ... }` 子块、`StdlibExtensionsTest` 多合一方法和 `ChronicleGitServiceTest` 最为突出）：

| 所在测试类 | 一对多 `@Test` 方法名 | 实际捆绑的独立测试点 | 拆法建议（对齐一对一 / 多对一原则） |
| --- | --- | --- | --- |
| `core/psi/PsiServiceTest` | `getAttachedComments_basic`（嵌套 6 个 `run` 块） | 无注释、单行附着、多行附着顺序、空行隔断、多组只取最后一组、块内附着 | 拆为 `getAttachedComments_none`、`getAttachedComments_singleLine`、`getAttachedComments_multiLineReversedOrder`、`getAttachedComments_blankLineDetached`、`getAttachedComments_onlyLastGroup`、`getAttachedComments_insideBlock`。 |
| `core/psi/PsiServiceTest` | `getAttachingElement_basic`（嵌套 5 个 `run` 块） | 紧随属性、末尾无附着、空行隔断无附着、块内属性、连续注释仅最后条附着 | 按 5 个独立行为分别拆为 `getAttachingElement_*` 用例方法，移除 `run { ... }` 包装。 |
| `core/psi/PsiServiceTest` | `findSiblingComments_basic`（嵌套 8 个 `run` 块） | 单条、三连、空行分隔、文档注释过滤、首条光标、末条光标、混合默认过滤、自身不匹配过滤 | 按上述 8 个独立路径拆成 8 个独立 `@Test`。 |
| `core/psi/PsiServiceTest` | `findAllSiblingCommentsIn_basic`（嵌套 5 个 `run` 块） | 无注释、单组、属性分隔多组、空行分隔多组、带 `CwtDocComment` 过滤 | 拆为 `findAllSiblingCommentsIn_empty`、`singleGroup`、`splitByProperty`、`splitByBlankLine`、`withPredicate`。 |
| `core/psi/PsiServiceTest` | `getOwnedComments_basic`（嵌套 5 个 `run` 块） | 全匹配、前导截断、无注释、无匹配、仅最后连续匹配段 | 拆为 5 个独立 `@Test` 用例。 |
| `core/psi/PsiServiceTest` | `getLineCommentText_basic`（嵌套 5 个 `run` 块） | 空列表、单条、多条换行、斜杠续行、逗号续行 | 拆为 `getLineCommentText_empty`、`single`、`multiLine`、`trailingSlashContinuation`、`trailingCommaContinuation`。 |
| `core/psi/PsiServiceTest` | `getDocCommentText_basic`（嵌套 4 个 `run` 块） | 空列表、普通注释退化、Markdown 渲染、单条非 Markdown | 拆为 4 个独立 `@Test` 用例。 |
| `core/StdlibExtensionsTest` | `substringIn_variants_test` / `substringIn_missingDelimiter_test` | 同时测试 `substringIn` 与 `substringInLast`（含 char 与 String 重载及缺省值） | 按目标函数拆分为 `substringIn_*` 与 `substringInLast_*` 两类测试组。 |
| `core/StdlibExtensionsTest` | `split_and_contains_blank_lines_test` | 混合测试 `splitByBlank`、`containsBlank`、`containsLineBreak`、`containsBlankLine` 四个函数 | 拆为 4 个按目标扩展命名的独立测试（与文件后部 `containsBlankLine_edges_test` 对齐）。 |
| `core/StdlibExtensionsTest` | `capitalization_and_words_test` | 混合测试 `capitalized`、`decapitalized`、`toCapitalizedWords` | 拆为 `capitalized_test`、`decapitalized_test`、`toCapitalizedWords_test`。 |
| `core/StdlibExtensionsTest` | `exactCharChecks_test` | 混合测试 `isExactLineBreak`、`isExactLetter`、`isExactDigit`、`isExactWord` | 拆为 4 个独立测试函数。 |
| `core/StdlibExtensionsTest` | `boolean_byte_conversions_test` / `toBooleanYesNo_test` | 前者混测 `Boolean.toByte` 与 `Byte.toBoolean`；后者混测 `toBooleanYesNo` 与 `toBooleanYesNoOrNull` | 分别拆开为两两独立方法。 |
| `core/StdlibExtensionsTest` | `add_prefix_suffix_surrounding_test` / `toUUID_test` | 分别混测 `addPrefix`/`addSuffix`/`addSurrounding` 与 `toUUID`/`toUuidString` | 拆为独立方法或按各函数独立验证。 |
| `core/StdlibExtensionsTest` | `indexOf_predicate_test` | 混测 `indexOf(startIndex, predicate)` 与 `lastIndexOf(startIndex, predicate)` | 拆为 `indexOf_predicate_test` 与 `lastIndexOf_predicate_test`。 |
| `core/TextExtensionsTest` | `quotePattern_delegation_smokeTest` / `escapePattern_delegation_smokeTest` | 单个方法一次性断言 8 个引号委托函数；另一个混测 `escape` 与 `unescape` 及两类模式 | 按具体扩展拆开或至少按正向/负向/转换职责拆为多个小方法。 |
| `core/AccessorExtensionsTest` | `property_extensions_test` 等 6 个方法 | 每个方法同时构造带 `KClass` 和带 `targetClassName` 的两种调用重载并读写测试 | 可维持或分别拆为 `*_reified_test` 与 `*_className_test`。 |
| `core/OptimizerExtensionsTest` | `optimized_collections_smokeTest` / `optimizedIfEmpty_smokeTest` | 单个方法混测 `List`/`Set`/`Map` 三种容器 | 按 `List` / `Set` / `Map` 拆为各自独立测试。 |
| `core/ComparisonExtensionsTest` | `thenPossible_basic_test` | 混测单空/全空与双非空比较器链 | 拆分为 `thenPossible_nullHandling_test` 与 `thenPossible_chaining_test`。 |
| `core/ReflectionExtensionsTest` | `isGetter_isSetter_*`（3 个测试） | 每个测试均同时测试 `isGetter` 与 `isSetter` | 按 `isGetter` 和 `isSetter` 拆成各自的正向/负向测试。 |
| `core/collections/CollectionExtensionsTest` | `toListOrThis_and_toSetOrThis_*`、`filterIsInstance_and_findIsInstance_test`、`pinned_and_pinnedLast_test`、`synced_list_set_test` | 单个方法混测多组对称扩展 | 各自拆开为单一职责测试（与该文件后半部分其余方法风格一致）。 |
| `core/collections/CollectionExtraExtensionsTest` | `getOne_getAll_test` | 混测 `Map.getOne` 与 `Map.getAll` | 拆为 `getOne_test` 与 `getAll_test`。 |
| `core/sequences/SequenceExtensionsTest` | `process_test` | 同时测试完整迭代与短路终止 | 拆为 `process_all_test` 与 `process_shortCircuit_test`。 |
| `core/data/JsonServiceTest` | `readObjectOrNullAndExtensionsTest` | 一个 35 行测试内同时断言 `readObjectOrNull`、`getStringOrNull`、`getIntOrNull`、`getBooleanOrNull`、`getArrayOrNull`、`getStringListOrNull`、`getObjectOrNull` 与 `deepMerge` | 建议拆分为 `readObjectOrNull_test`、`jsonObjectAccessors_test` 与 `deepMerge_test`。 |
| `core/math/NumberExtensionsTest` | `convertToInt_test`、`convertToLong_test`、`convertToFloat_test`、`convertToDouble_test` | 每个方法同时验证 null 默认值、闭区间截断、小数截断及 `transform` 映射 | 按需拆为默认/区间限制/变换三条线。 |
| `core/match/similarity/SimilarityMatchServiceExtraTest` | `TriggeredPlanetModifier.test_1` / `test_2` | 两测试使用完全相同的输入与候选集，仅断言首项与完整排序列表的区别 | 建议整合或明确语义命名（替代 `test_1`/`test_2`）。 |
| `core/util/ProcessorScopeTest` | `repeatedCalls_areIndependent_test` | 混测 `findFrom` 与 `collectFrom` 多次调用隔离性 | 拆为 `findFrom_repeatedCalls_test` 与 `collectFrom_repeatedCalls_test`。 |
| `core/util/io/DataIoExtensionsTest` | `writeIndexedStringList_readIndexedStringList_test` 等 | 读写往返与多类独立边界同写在一个方法里 | 基础往返可维持成对验证；`writeOrReadFrom` 的 3 种模式建议拆为 3 个方法。 |
| `base/io/ChronicleGitServiceTest` | `lsRemoteAndClone_test` 与 `syncFromRemote_test` | 前者单方法连测 `lsRemote` + `checkRemote` + `clone` 三套操作；后者单方法连测首次克隆与后续拉取两套流程 | 强烈建议拆为 `lsRemote_test`、`checkRemote_test`、`clone_test`、`syncFromRemote_initialClone_test`、`syncFromRemote_pullUpdate_test`。 |
| `base/io/ChronicleDataPathServiceTest` | `checkDirectories` 与 `checkFiles` | 分别一次断言 7 个路径属性（如 `checkDirectories` 一次校验全部 6 个缓存/数据目录及名称） | 可拆分为独立验证方法，或保持目录族验证但切换至独立隔离根路径。 |

### 4.3 `@see` 缺失、`// region` 漏用与其它规范问题明细

1. **缺失 `@see` 的 33 个 `core/` 测试类**：
   - `core/` 根级全部 15 个测试类（`AccessorExtensionsTest`、`AddonExtensionsTest`、`ComparisonExtensionsTest`、`ConcurrentExtensionsTest`、`DelegatedIconTest`、`ExecutionExtensionsTest`、`OptimizerExtensionsTest`、`PlatformExtensionsTest`、`RecursionExtensionsTest`、`ReflectionExtensionsTest`、`StdlibExtensionsTest`、`StdlibFastExtensionsTest`、`StdlibFastExtraExtensionsTest`、`TextExtensionsTest`、`UiExtensionsTest`）。
   - `core/collections/` 全部 7 个测试类（`ArrayExtensionsTest`、`CollectionBuildersTest`、`CollectionExtensionsTest`、`CollectionExtraExtensionsTest`、`CollectionFastBuildersTest`、`CollectionFastExtensionsTest`、`CollectionFastExtraExtensionsTest`）。
   - 其余 11 个类：`coroutines/FlowExtensionsTest`、`match/similarity/SimilarityMatchServiceBenchmarkTest`、`sequences/SequenceBuildersTest`、`sequences/SequenceExtensionsTest`、`text/TextServiceTest`、`ui/ObservablePropertyExtensionsTest`、`ui/UiDslExtensionsTest`、`util/KeyAccessorsTest`、`util/KeysTest`、`util/io/DataIoExtensionsTest`、`util/io/PathExtensionsTest`。
2. **`// region` 缺失与遗漏典型**：
   - 局部漏包：`PlatformExtensionsTest`（前 2 个测试不在 `// region` 内）、`ReflectionExtensionsTest`（前 3 个测试不在 `// region` 内）、`StdlibExtensionsTest`（L117-220 的 `split_and_contains_blank_lines_test`、`isEscapedCharAt` 等游离于 `// region` 外）、`QuotePatternTest`（首个 `defaultPatternMetadata` 在 `// region` 外）。
   - 长测试类缺分组：`CollectionExtensionsTest`（30 个方法）、`KeyAccessorsTest`（17 个方法）、`KeysTest`（12 个方法）、`IoServiceTest`（12 个方法）建议补齐 `// region ... // endregion`。
3. **跨平台稳定性、环境耦合与代码整洁度问题**：
   - `base/io/ChronicleSqliteServiceTest` 不必要继承 `BasePlatformTestCase`，完全不涉及平台服务或 `myFixture`，可降级为纯 JUnit4 单测以减少平台启动开销。
   - `base/io/ChronicleDataPathServiceTest` 直接触发用户真实家目录（`~/.windea/chronicle`）并断言目录存在，可能在并行 CI 或污染宿主机状态时带来干扰。
   - `core/match/similarity/SimilarityMatchServiceBenchmarkTest` 直接修改全局静态属性 `ChronicleCapabilities.General.recordCacheStats` 且仅依赖 `@Before`/`@After` 恢复系统属性，同 JVM 并行执行测试时存在竞态风险；且该类中 `warmAndHit` 等 5 个测试混合在单一大型 `SimilarityMatchService` 全局缓存中运行。
   - `core/coroutines/FlowExtensionsTest` 末两个测试方法 `toLineFlow_multipleLinesInOneChunk_withStartLineBreak_test` 与 `toLineFlow_multipleLinesInOneChunk_withEndLineBreak_test` 输入数据均为 `"a\nb\nc\n"`，存在重复用例（首个方法名字意在测开头换行如 `"\na\nb\nc"` 却误填末尾换行）。
   - `core/StdlibExtensionsTest` 含一段注释掉的 `escapeBlank_test`（L125-132）与注释掉的断言行（L165）；对应 `StdlibExtensions.kt` 中也有已注释掉的 `escapeBlank` / `truncateAndKeepQuotes`，建议在清理生产废弃注释后同步移除死测试代码。
   - `ChronicleIcons.kt` 中 `Nodes.DefinitionGroup`（L61）与其他图标路径风格不同（缺少前导 `/`），而 `ChronicleIconsTest` 未遍历验证所有字段图标资源，仅覆盖了 1 个图标字段与 `ChronicleIconMappings.json`。

---

## 5. 补测与重构行动清单

### 5.1 高优先级（纯逻辑高收益、零/低平台成本）

1. **补齐 `model/` 核心纯逻辑包单元测试**（新设独立包测试，预计纯单测即可全覆盖）：
   - `model/expressions/`：`ParadoxDefinitionTypeExpressionTest`、`ParadoxDefinitionSubtypeExpressionTest`、`ParadoxConditionalExpressionTest`（点分割、取反 `!`、交集 `&`、`null` 参数集匹配）。
   - `model/paths/`：`CwtConfigPathTest`（补 `/` 反引号转义编码与还原、`relativize` 通配与懒路径）、`ParadoxPathTest`（补 `relativize`、`matchesParent`、`matchesExtensions`）与独立化 `ParadoxMemberPathTest`。
   - `model/scope/`：`ParadoxScopeResolverTest`（`getScopeId` 中 `all`/`any` 规范化、索引与字符串解析、`resolveNextScopeContext` 多层 `prevStack` 与 `from` 重置、`toScopeMap`/`toPresentableString`）。
   - 根模型与映射：`ReferenceLinkTypeTest`（6 类链接前缀格式拼接）、`ParadoxGameTypeTest`（ID 查表与 `optimized`/`deoptimized` 往返）、`ParadoxFileGroupTest`（`resolve` 与 `resolvePossible`）。
2. **补齐 `core/math/` 既有遗漏的 `evaluateOrNull` 与评估异常边界**：
   - 在 `TokenBasedMathExpressionEvaluatorTest` 与 `TextBasedMathExpressionEvaluatorTest` 中补充 `evaluateOrNull` 成功/失败用例、除零（`ArithmeticException`）、`NaN` 操作数、括号不匹配、一元/二元算子缺操作数及空表达式错误测试。
3. **补齐 `core/psi/PsiService` 缺失的前半部分 API 与 `PsiFileService`**：
   - 为 `PsiService` 补齐 `collectBetweenBounds`、`collectBetweenLenientBounds`、`isBeforeLeftBound*`、`findAcceptableElementInStructureView`、`findTextStartOffsetInView`、`getReferenceElement`、`getSpaceExtendedTextRange` 的集成测试，以及 `PsiFileServiceTest`（`findElementAt` 正反向查找、`findElementsBetween`、`findReferenceAt` 谓词查找）。
4. **补齐 `base/settings/` 状态逻辑与 `base/help/`、`base/data/`**：
   - 新增 `ChronicleHelpProviderTest`（映射全表与未知 ID 返回 `null`）、`ChronicleJsonServiceTest`（验证打包 JSON5 资源成功加载且格式合法）。
   - 为 `ChronicleSettings`（`ignoredFileNameSet`、`showDefinitionsInCallHierarchyByBindings`）、`ChronicleProfilesSettings`（状态推导属性）补充纯 Kotlin 状态单元测试。
5. **收口 `core/accessor/` 未测边界与 `core/match/MatchService`**：
   - 为 `AccessorTest` 补充 `execute` / `executeOnly` 异常吞错与日志去重、`AccessorProviderImpl` 类型不匹配抛 `ClassCastException`、`targetClassName = null` 运行时推断与 Java 字段读写回退路径。
   - 为 `MatchServiceTest` 补充 `matchesPattern`、`matchesAntPattern`、`matchesRegex` 及 `input == null` 短路分支；补充 `SimilarityMatchResult.render()` 单测。

### 5.2 中优先级（测试规范重构、稳定化与中层集成）

1. **拆分 `core/` 与 `base/` 一对多测试方法**：优先重构 `core/psi/PsiServiceTest`（将 7 个包含 4-8 个 `run { ... }` 子块的测试拆分还原为单点 `@Test`）、`core/StdlibExtensionsTest`（拆解多函数合测方法并修复清理注释掉的 `escapeBlank_test`）及 `base/io/ChronicleGitServiceTest`（拆分 `lsRemoteAndClone_test` 与 `syncFromRemote_test`）。
2. **修复测试类继承、包落位与潜在重复问题**：
   - 将 `base/io/ChronicleSqliteServiceTest` 移除 `BasePlatformTestCase` 继承改为纯 JUnit4 测试。
   - 将 `core/DelegatedIconTest` 与 `core/UiExtensionsTest` 移至 `core/ui/`；将 `core/op/OptionProviderTest` 对齐至 `core/options/`。
   - 修复 `core/coroutines/FlowExtensionsTest` 末两个方法重复输入问题（`toLineFlow_multipleLinesInOneChunk_withStartLineBreak_test` 改为测开头换行符 `"\na\nb\nc"`）。
   - 为 `ChronicleCapabilities`、`ChronicleBundle`（特别是 `expressionType` 三重载）与 `ChronicleDocBundle` 补充纯单测或轻量平台测试。
3. **补充 `core/codeInsight/documentation/DocumentationBuilder` 与 `core/fixes/`、`core/util/` 关键边缘**：
   - 新增 `DocumentationBuilderTest` 直接验证 `definition` / `content` / `grayed` / `section` / `getSections` / `buildSections` / `resizeImage` / `clearTextIconMarkers` / `removeImage` / `replaceImage`（不必仅依赖 `ImageRenderServiceTest` 间接回归）。
   - 为 `core/fixes/`（重点 `DeleteStringByElementTypeFix` 的起止元素类型删域分支）与 `core/util/CachedValues.kt`（`getCachedValueOnDemand` 的 `onDemand = false` 退化分支）、`util/properties/ObservableTest`、`util/net/DownloadServiceTest`（断流、限速与 408/429 重试）补充专项测试。
4. **统一补齐测试元信息与分组**：为根包 15 类、`collections/` 7 类等缺失 `@see` 的 33 个类补齐 `@see` 目标类标注；为 `CollectionExtensionsTest`、`KeyAccessorsTest`、`KeysTest`、`IoServiceTest` 补齐 `// region ... // endregion`，并收纳 `PlatformExtensionsTest`/`ReflectionExtensionsTest`/`StdlibExtensionsTest` 游离于 `region` 外的用例。

### 5.3 低优先级（高集成成本或低收益胶水，暂缓或按需推进）

1. **高平台耦合但可轻量验证项**：`core/codeInsight/editorActions/ContainerBasedMover` 可借用具体语言 Mover 或测试桩覆盖跳过空行与注释附着边界；`core/psi/FilteredRequestResultProcessor`、`base/ChronicleModificationTrackers` 可按后续对应功能回归需求逐步补测。
2. **明确不建议投入独立单测的高 UI 胶水 / 薄封装**：`core/options/OptionsService`、`core/diff/DiffWindowWrapper`、`core/execution/filters/ShowDiffWindowHyperlinkInfo`、`core/navigation/NavigationElement`、`core/intentions/*` 抽象基类、`core/ui/*` 纯 Swing/UI DSL 扩展（`UiService`、`smaller` 等）、`core/annotations/*`、`base/notification/*`、`base/settings/*Configurable` 与 `*Dialogs`、`base/annotations/ChronicleAnnotationService`（已有 TODO 待重构）、`base/listeners/ChronicleLifecycleListener` 及 `model/` 中 85 个纯数据类/枚举/常量文件。
3. **清理 `misc/` 临时探索测试**：经评审确认无继续保留必要的 `LambdaTest`、`SortedSetTest`、`ColorConversionTest`、`FastTypeCheckTest`、`ByteBuddyTest1/2` 建议移出常规测试源集或归档。

---

## 6. 数据来源与方法说明

1. **代码清点范围**：基于当前工作区全部目标目录树清点——`src/main/kotlin/icu/windea/pls/` 根级 `Chronicle*.kt`（5 文件）、`core/`（208 文件，25 子包 + 13 根扩展）、`base/`（38 文件）、`model/`（106 文件），与对应 `src/test/kotlin/icu/windea/pls/`（`ChronicleIconsTest.kt` 1 文件、`core/` 114 文件、`base/` 3 文件、`misc/` 6 文件）；`ep/` 明确排除。
2. **语义检索与统计手段**：全程采用只读分析，不修改任何源码、测试或夹具文件，未运行 Gradle 测试或提交命令。通过 IDE 语义索引检索（`ide_search_text` / `ide_file_structure` / `ide_find_file`）结合逐文件代码审阅，核实 `src/test/**` 对目标包的直接与跨包间接引用，以及 1,141 个 `@Test` 方法、`@see` 标注（101 处/76 个 `core` 类 + 5 处/3 个 `base` 类 + 1 处根类）、`// region` 分组（230 处/38 个 `core` 类）、`BasePlatformTestCase` 与 `Assume` 用法分布。
3. **增量对比基准**：以 [`report-test-coverage-core-v3.0.1.md`](report-test-coverage-core-v3.0.1.md) 记录的 `v3.0.1` 快照（105 个生产文件、42 个测试文件）为对照组逐项复核新增、重构、已闭环与未闭环缺口。
