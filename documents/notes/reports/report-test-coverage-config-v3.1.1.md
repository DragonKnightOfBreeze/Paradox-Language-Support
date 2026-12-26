# 报告：测试覆盖度 - `icu.windea.pls.config`

> - 版本：`v3.1.1`
> - 日期：`2026-12-12`
> - 状态：`调研快照`
> - 调研范围：`src/main/kotlin/icu/windea/pls/config/` 全量生产代码（144 个 `.kt` 文件）、`src/test/kotlin/icu/windea/pls/config/` 全量测试（24 个 `.kt` 文件，300 个 `@Test` 方法）及跨包相关测试

---

## 一、报告概述

### 1.1 报告目的

本报告对 `icu.windea.pls.config` 模块开展只读测试覆盖度与测试结构规范审计。报告旨在：

- 完整盘点 `icu.windea.pls.config` 下全部 144 个生产文件，明确区分纯规则 DTO/接口/注解/模型载体与含复杂解析、匹配、上下文构建、操作或缓存逻辑的核心组件。
- 盘点 `src/test/kotlin/icu/windea/pls/config/` 下全部 24 个专项测试文件与跨包相关测试，严格区分“专门验证规则模型/表达式/解析/匹配边界”与“通过业务功能测试间接经过”两类覆盖，评估各自可测试性与投入产出比（ROI）。
- 逐类审计既有 24 个测试类的结构规范，重点识别“单个 `@Test` 方法覆盖多个独立测试点（一对多）”的具体方法并给出拆分建议，核查 `@see` 目标标注、`// region ... // endregion` 分组、静默跳过风险与基类继承合理性。
- 给出高、中、低优先级的补测与测试重构行动清单，为后续增量补测提供直接依据。

### 1.2 总体统计

| 指标 | 数值 | 说明 |
|---|---|---|
| 生产代码文件总数 | 144 | 根包 11、`annotations/` 3、`attributes/` 11、`config/` 根包 20、`config/delegated/` 28、`config/detached/` 4、`config/extended/` 8、`config/internal/` 3、`configExpression/` 12、`configGroup/` 9、`manipulation/` 5、`match/` 5、`model/` 8、`option/` 3、`scopes/` 4、`select/` 4、`util/` 6 |
| 纯规则 DTO/接口/注解/常量/模型载体文件 | 51（~35.4%） | 无独立可测业务逻辑（含 7 个根包常量/注册表、3 个注解、7 个属性 DTO/接口、14 个规则接口/展开 DTO、3 个表达式接口、2 个分组载体/监听接口、1 个内联模式枚举、2 个匹配结果 DTO、8 个分组数据模型、1 个选项接口、1 个薄日志胶水接口、2 个选择 DSL 标记/接口） |
| 含可测逻辑或解析器的生产文件 | 93（~64.6%） | 含服务、管理器、表达式解析器、属性评估器、访问器、选项处理器、分组加载/监听器、`delegated/`/`extended/`/`internal/` 解析器及辅助扩展 |
| 已有专用测试文件总数（目标包内） | 24 | 根包 1、`attributes/` 1、`config/` 5、`configExpression/` 9、`configGroup/` 1、`manipulation/` 2、`match/` 1、`select/` 1、`util/` 3 |
| 已有 `@Test` 方法总数（目标包内） | 300 | 根包 3、`attributes/` 14、`config/` 78、`configExpression/` 116、`configGroup/` 1、`manipulation/` 21、`match/` 28、`select/` 16、`util/` 23 |
| 有直接专项测试覆盖的含逻辑生产文件 | 18/93（~19.4%） | 占全量生产文件 18/144（~12.5%），聚焦表达式解析、基础树节点解析、路径/类型服务、模板匹配、展开/深拷贝、声明属性评估与选择 DSL |
| 无专用测试文件的子包 | 4/12 | `annotations/`（3 个载体无需测试）、`model/`（8 个模型容器无需测试）、`option/`（3 文件含核心选项逻辑）、`scopes/`（4 文件含纯逻辑解析助手） |

### 1.3 测试形态分布与覆盖分层界定

| 测试形态 | 现有文件数 | `@Test` 数 | 代表文件 | 特征与局限 |
|---|---|---|---|---|
| 纯单元测试（JUnit4，无平台依赖） | 7 | 65 | `CwtTemplateMatchServiceTest`、`CwtCardinalityExpressionTest`、`CwtCardinalityExpressionEdgeCasesTest`、`CwtImageLocationExpressionTest`、`CwtLocalisationLocationExpressionTest`、`CwtSchemaExpressionTest`、`CwtSchemaExpressionEdgeCasesTest` | 直接运行在 JVM 上，毫秒级执行；`CwtTemplateMatchServiceTest` 通过轻量测试替身绕过平台 EP 依赖。 |
| 平台集成测试（继承 `BasePlatformTestCase`） | 16 | 234 | `CwtDataExpressionTest`、`CwtConfigServiceTest`、`CwtPropertyConfigTest`、`CwtValueConfigTest`、`CwtFileConfigTest`、`CwtConfigResolverServiceTest`、`CwtConfigExpansionServiceTest`、`CwtConfigManipulationServiceTest`、`CwtDeclarationConfigAttributesEvaluatorTest`、`CwtConfigSelectDslTest`、`CwtMemberConfigExpandedRecursiveVisitorTest` 等 | 依赖 IntelliJ PSI、`CwtDataExpressionSupport` 等 EP 或 `ChronicleTestScope.initConfigGroups(...)`；其中 `CwtTemplateExpressionTest` 存在 `if (!hasEp()) return` 静默跳过隐患。 |
| 受限/本地仓库依赖测试（`Assume` 门控） | 1 | 1 | `CwtConfigFileServiceTest` | 继承 `BasePlatformTestCase` 并混入 `ChronicleTestScope`，对本地 `cwt/cwtools-*-config` 目录使用 `Assume.assumeTrue(...)` 条件跳过。 |
| 跨包专项/回归验证测试（目标包外） | 0（目标包外统计 12+ 类） | — | `ParadoxConfigExpansionServiceTest`、`ParadoxTemplateMatchServiceTest`、`ParadoxScriptExpressionMatcherMockConfigTest`、`CwtConfigSearchTest`、`CwtConfigSymbolIndexTest`、`CwtConfigSymbolSearchTest`、`Issue324Test`、`Issue374Test`、`Issue430Test`、`Issue458Test`、`Issue468Test`、`ParadoxTemplateExpressionTest` | 专门或回归性验证了 `CwtConfigInlineService.inlineAlias`、`CwtConfigManager.selectSinglePrioritizedConfig`、`CwtConfigExpressionManager.extract`、`CwtValueConfig.mock`、`CwtTypeLocalisationConfig.getLocationConfigs`、`CwtTemplateExpression.resolveFromConfig` 等关键契约，但分布于 `lang/`、`ep/`、`test/issues/` 中。 |

> **关键覆盖分层界定**：大量下游业务测试（如 `features/index`、`features/resolve`、`features/renderers`、`features/snippet`、`test/features/PresentableItemsTest`、`RelatedItemsTest`、`SnippetMatchTest` 以及 `CwtConfigGeneratorTest` 系列受 `ChronicleAssume` 控制的生成器测试）会在初始化阶段通过 `ChronicleTestManager.initConfigGroups(...)` 间接经过 `CwtConfigGroup`、`CwtConfigGroupService` 与各类 `delegated/` 解析器。然而，业务测试仅使用合规的 CWT 测试夹具走通正常加载路径，**既不会覆盖畸形规则的日志警告与降级回退分支，也未覆盖 VFS/PSI 文件监听刷新、缓存失效、选项合并冲突、模板非标识符拆分等边界逻辑**，不能替代模块级专项测试。同时，遵循 `documents/notes/guidelines.md` 的架构边界：语义级的规则上下文（`ParadoxConfigContext`）与脚本表达式匹配位于 `icu.windea.pls.lang`，`icu.windea.pls.config` 内的“规则上下文”主要体现为规则分组初始化模型、`CwtConfigSchemaManager.getContextConfigs` 以及 `CwtExtendedParameterConfig`/`CwtExtendedInlineScriptConfig`/`CwtConfigInlineService.inlineForContextConfig` 中的上下文规则构造。

---

## 二、逐文件与逐子包覆盖度分析

### 2.1 根包 `icu.windea.pls.config`（11 个生产文件，1 个测试文件）

| 生产文件 | 类别与逻辑复杂度 | 覆盖状态 | 已有/间接覆盖情况 | 主要缺口与可测试性评估 |
|---|---|---|---|---|
| `CwtConfigConstants.kt` | 纯常量载体 | **不适用** | 声明 `pathPrefixes`（含 `game/`、`game/in_game/` 等 EU5 兼容前缀），被 `CwtFilePathResolutionScope` 使用。 | 无需单独测试；前缀语义应在 `CwtFilePathResolutionScope` 与 `CwtDataExpressionTest` 中覆盖。 |
| `CwtConfigThreadContext.kt` | `ThreadLocal` 状态载体 | **不适用** | 仅声明 `skipProcessingOptionMetadata`。 | 无独立逻辑；应通过 `CwtOptionMetadataServiceTest` 覆盖线程上下文开关效果。 |
| `CwtConfigTypeCategories.kt` | 纯字符串常量表 | **不适用** | 17 个分类名常量，用于 `CwtConfigTypes` 与 `CwtConfigService.getConfigByLinkPath`。 | 无需单独测试。 |
| `CwtDataTypePriorities.kt` | 纯数值常量表 | **不适用** | 17 个优先级常量，用于 `CwtDataTypes` 与 `CwtConfigExpressionManager.getPriority`。 | 无需单独测试；相对大小顺序契约适合在 `CwtConfigExpressionManager` 或回归测试中按需断言。 |
| `CwtDataTypeSets.kt` | 纯数组分组载体 | **不适用** | 被 `SnippetMatchTest`、`CwtConfigExpressionMatchService`、`CwtConfigManipulationService` 等引用（注：`Expandable` 数组中第 139-140 行重复列出了两次 `CwtDataTypes.AliasKeysField`）。 | 无需单独测试。 |
| `CwtConfigTypes.kt` | 规则类型注册表 | **不适用** | 预定义规则类型常量，在 `CwtConfigServiceTest`、`CwtConfigSymbolIndexTest` 中充分使用。 | 无需单独测试（依赖 `ChronicleBundle` 与 `ChronicleIcons`）。 |
| `CwtDataTypes.kt` | 数据类型注册表（含 1 处动态优先级） | **部分（间接）** | 50+ 数据类型常量在 `CwtDataExpressionTest` 全量覆盖；但 `EnumValue` 的动态 `priorityProvider` lambda（区分 `enums`、`complexEnums` 与缺失回退）无直接单测。 | 主体为注册表载体无需单测；`EnumValue` 动态优先级建议随 `CwtConfigExpressionManager.getPriority` 一并测试。 |
| `CwtConfigApiStatus.kt` | 枚举 + 查找表（`get(id)`） | **缺失** | 无直接或间接测试。 | **纯单元测试（低成本）**：验证 `obsolete`/`removed`/`kept` 大小写不敏感查找与未知串返回 `null`。 |
| `CwtConfigType.kt` | 构建器与注册容器 | **部分（间接）** | `CwtConfigTypes` 初始化时隐式调用 `Builder` 与 `entries`。 | 轻量构建器与引用相等语义，无需高投入；可随类型相关测试顺带覆盖 `entries` 与 `toString`。 |
| `CwtDataType.kt` | 构建器与注册容器 | **部分（间接）** | `CwtDataTypes` 初始化时隐式调用 `Builder` 与 `entries`。 | 同上，优先级低。 |
| `_extensions.kt` | 内联扩展属性与函数 | **缺失（仅转发）** | `documentation`、`filePathPatterns`、`filePathPatternsForOverride`、`sortedByPriority`、`filterProperties`、`filterValues` 仅在底层服务或业务链路中间接经过。 | `sortedByPriority`、`filterProperties`、`filterValues` 适合在 `CwtConfigManager` / `CwtConfigResolverService` 单元测试中补充验证。 |
| 注：根包测试 `CwtConfigInjectionTest.kt` | 跨模块注入机制测试 | **专项存在** | 实际测试 `CwtConfigPostProcessor`、`CwtInjectConfigPostProcessor`、`CwtInjectedConfigProvider`、`CwtConfigService.injectConfigs` 及 `CwtConfigManipulationService.deepCopyConfigs` 的重入守卫与循环 `## inject` 忽略。 | 该测试类验证的是规则后处理与注入链路，建议保持平台测试形态并拆细用例（见第三节）。 |

### 2.2 `annotations/`（3 个生产文件，0 个测试文件）

| 生产文件 | 覆盖状态 | 说明 |
|---|---|---|
| `FromMember.kt` | **不适用** | `@Target(AnnotationTarget.PROPERTY)` 文档与元信息标记注解（默认 `BINARY` 保留期），无运行行为。 |
| `FromName.kt` | **不适用** | 同上，用于声明属性来自规则键/名模式。 |
| `FromOptionMember.kt` | **不适用** | 同上，用于声明属性来自选项注解成员。 |

### 2.3 `attributes/`（11 个生产文件，1 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有/间接测试情况 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| 7 个 DTO/接口文件（`CwtConfigAttributes.kt`、`CwtConfigGroupAttributes.kt`、`CwtDeclarationConfigAttributes.kt`、`CwtDeclarationLikeConfigAttributes.kt`、`CwtExpandableConfigAttributes.kt`、`CwtRowConfigAttributes.kt`、`CwtTypeConfigAttributes.kt`） | 纯载体 — **不适用** | 在对应评估器与索引流程中构造和读取。 | 无独立逻辑（`CwtConfigGroupAttributesBase.trim()` 为 FastUtil 容器压缩）。 | 无需单独测试。 |
| `CwtDeclarationConfigAttributesEvaluator.kt` | 核心评估器 — **部分** | `CwtDeclarationConfigAttributesEvaluatorTest`（14 个用例）充分覆盖了简单声明、直接/过滤 `subtype[...]`、`involveDynamicValue`、`involveParameter`、`involveLocalisationParameter`、展开 `union`/`alias`/`single_alias`、多层嵌套与 `EMPTY` 单例返回。 | 1. **`involveScopeInferrableDefinitionReference` 完全未测**（`configGroup.typeModel.supportScopeInference` 命中与否）。<br>2. **`involveExternalReference` 完全未测**（`$shader_effect`、`$mesh_locator`）。<br>3. `visitAliasGroup`/`visitUnion`/`visitSingleAlias` 从已缓存属性汇聚结果的分支细节。 | **高价值平台集成测试**：在 `CwtDeclarationConfigAttributesEvaluatorTest` 中补充对应夹具声明与断言。 |
| `CwtExpandableConfigAttributesEvaluator.kt` | 核心评估器 — **缺失** | 无专用测试（仅在 `CwtConfigGroup` 后处理阶段被隐式调用）。 | 3 个入口重载 `evaluate(name, unionConfig, ...)`, `evaluate(name, aliasConfigGroup, ...)`, `evaluate(name, singleAliasConfig, ...)` 及 5 个布尔标志（含 `involveInferredScopeContextAwareDefinitionReference` 与 `involveExternalReference`）与 `EMPTY` 单例均未单独验证。 | **高价值平台集成测试**：复用或扩展 `features/config/attributes/` 夹具，分别对 `union`、`alias`、`single_alias` 编写单元测试。 |
| `CwtTypeConfigAttributesEvaluator.kt` | 核心评估器 — **缺失** | 无专用测试。 | `computeMaxRootKeyDepth`（`typePerFile = true` 归零、`skipRootKey` 空集与多级嵌套深度）、`involvedTypeKeys` 与 `possibleTypeKeys`（正向 `type_key_filter = {...}` vs 反向 `type_key_filter != {...}`、以及 `subtypes` 汇总、大小写不敏感与 `EMPTY` 返回）均未测。 | **高价值纯单测 / 轻量平台测试**：只需构造 `CwtTypeConfig` 与 `CwtSubtypeConfig` 即可全分支验证。 |
| `CwtRowConfigAttributesEvaluator.kt` | 核心评估器 — **缺失** | 无专用测试。 | `declareComplexEnum`（`## declare_complex_enum` 非空/空串）与 `involveDynamicValue` 检测未测；且代码中存在 `result == CwtTypeConfigAttributes.EMPTY` 跨类型比较缺陷，导致空行规则属性无法返回 `CwtRowConfigAttributes.EMPTY` 单例。 | **高价值轻量测试**：可迅速捕获空属性单例比较问题及 `declareComplexEnum` / `involveDynamicValue` 判定。 |

### 2.4 `config/` 根包（20 个生产文件，5 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有/间接测试情况 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| 10 个纯接口/标记文件（`CwtConfig.kt`、`CwtMemberContainerConfig.kt`、`CwtMemberConfig.kt`、`CwtOptionMemberConfig.kt`、`CwtDelegatedConfig.kt`、`CwtDetachedConfig.kt`、`CwtExpandableConfig.kt`、`CwtExpandedConfig.kt`、`CwtFilePathMatchableConfig.kt`、`CwtIdMatchableConfig.kt`） | 纯抽象接口 — **不适用** | 在全模块所有规则实现及测试中作为统一抽象使用。 | `CwtDetachedConfig` 的 `UnsupportedOperationException` 契约与 `CwtMemberConfig.acceptChildren`（已在 `CwtMemberConfigVisitorTest` 覆盖）外，其余无独立实现逻辑。 | 无需单独测试（`CwtDetachedConfig` 契约可在极低成本下附带校验）。 |
| `_models.kt` | 枚举 + 轻量解析 — **缺失** | 枚举值在解析中广泛使用。 | `CwtRowType.resolve`、`CwtLinkType.resolve`/`forScope`/`forValue`、`CwtLinkArgumentSeparator.resolve`/`usePipe`、`CwtContextConfigsType.resolve` 大小写与默认值回退无直接单测。 | **纯单元测试（低成本，中低优先级）**：可与枚举/访问器测试合并覆盖。 |
| `_accessors.kt` | 类型取值与键委托 — **缺失** | `booleanValue`/`intValue`/`floatValue`/`stringValue`、`aliasConfig`/`singleAliasConfig`/`inlineConfig`、`isStatic`/`prefixFromArgument` 仅在各处间接使用。 | 1. `intValue`/`floatValue` 当格式非法时回退 `0` / `0f`（而非 `null`）的边界未测。<br>2. `containingDirectConfig` 对值规则归属属性与独立值的分流未测。<br>3. `CwtLinkConfig.isStatic`、`prefixFromArgument` 未测。 | **轻量单测 / 平台测试**：与 `CwtMemberConfig` 测试整合验证。 |
| `CwtConfigExtensions.kt` | 规则扩展函数 — **部分** | `expandBySubtypeExpression()` 与 `expandConfigExpression()` 由 `CwtConfigExpansionServiceTest` 覆盖。 | `resolveElementWithConfig()`、`resolved()`/`resolvedOrNull()`（内联/别名解包优先级）、`isSamePointer()`（同指针与 `emptyPointer` 永不相等）、`members()`/`properties()`/`values()`/`parents(withSelf)`（在 `CwtConfigSelectDslTest` 间接经过部分）。 | **平台集成测试（中高价值）**：补充 `resolved`/`resolvedOrNull`/`isSamePointer`/`resolveElementWithConfig` 测试。 |
| `CwtConfigService.kt` | 核心规则服务 — **部分** | `CwtConfigServiceTest`（59 个用例）非常全面地覆盖了 `resolveConfigType`（41 种情况）与 `getNameByConfigType`（17 种情况）；`CwtConfigInjectionTest` 覆盖了 `injectConfigs` 与 `postProcess` 的延迟执行路径。 | 1. `resolveConfigType` 缺失 `UnionValue`（`unions/union[*]/val`）与非 `CwtProperty`/`CwtValue` 元素、内部规则文件排除分支。<br>2. **`resolveConfigPath`（`ArrayDeque` 回溯 + 直接值 `-` 路径）无直接单测**。<br>3. **`getFilePathPatterns` 与 `getFilePathPatternsForOverride` 完全未测**（`pathStrict`、`pathFile`、`pathExtension`、`pathPatterns` 组合）。<br>4. **`getWithinBlockKeys` 与 `isWithinBlockKey` 完全未测**（含同行同名属性交集剔除、基数必需判定、内联脚本排除）。<br>5. **`getConfigByLinkPath`（17 个分类分支与深度校验）、`collectLiterals`、`filter`、`getDocumentation` 未在 `CwtConfigServiceTest` 直接测**。 | **高价值平台集成测试 + 纯逻辑分离**：`getNameByConfigType`、`getFilePathPatterns*` 可纯单测；其余 `resolveConfigPath`、`getConfigByLinkPath`、`getWithinBlockKeys` 需在 `CwtConfigServiceTest` 中补齐。 |
| `CwtConfigResolverService.kt` | 核心解析服务 — **部分** | `CwtConfigResolverServiceTest`（4 个用例，实测 12 个子场景）覆盖了 `findConfigsByPathExpression`；`CwtFileConfigTest`/`CwtPropertyConfigTest` 间接行使 `getConfigs`/`getOptionConfigs`。 | 1. **`getMembersType`、`getProperties`、`getValues` 未直接测试**（`UNSET`/`NONE`/`MIXED`/`PROPERTY`/`VALUE` 优化切换）。<br>2. **`getOptionConfigs`（连续多行 `##`、跨空白与普通 `#` 注释向上回溯中断）与 `getOptionConfigsInOption`（非 `CwtBlock` 返回 `null` vs 嵌套 `{ ... }`）未直接测试**。<br>3. **`collectFromConfigExpression` 未直接测试**（收集 `FilePath`/`Icon` 到 `filePathExpressions`、收集 `CwtPropertyConfig` 参数到 `parameterConfigs`）。 | **高价值平台集成测试**：在 `CwtConfigResolverServiceTest` 补齐选项块回溯、成员类型切换与属性收集验证。 |
| `CwtFileConfig.kt` | 文件规则实现 — **部分** | `CwtFileConfigTest`（3 个用例）覆盖了 `resolve(CwtFile, ...)` 的基本属性、数字格式、空块与顶层值。 | 1. **`resolve(VirtualFile, ...)` 重载未测**（非 CWT 文件过滤、`toPsiFile` 转换）。<br>2. **`create(...)` 工厂、`withConfigs(...)` 动态替换与 `CwtFileConfigImpl`（无子规则）vs `CwtFileConfigImplWithConfigs` 内存变体、`memberType` 懒计算**未直接测试。 | **平台集成测试**：补充 `resolve(VirtualFile)`、`withConfigs` 与空文件分支。 |
| `CwtPropertyConfig.kt` | 属性规则实现 — **部分** | `CwtPropertyConfigTest`（6 个用例）覆盖了带引号键、`=`/`!=` 分隔符、块属性与 `valueConfig` 绑定、数字格式、`create`/`copy`/`delegated`/`delegatedWith` 与 `userData` 继承/隔离。 | 1. **`==`（`DoubleEqual`）与 `<>` 等分隔符及缺失键/值/分隔符的畸形 PSI 容错返回 `null`** 未测。<br>2. **`CwtPropertyConfig.mock(configGroup, key, value)` 未测**（含 `mock.valueConfig` 联动）。<br>3. `withConfigs`、`postProcess`、`postOptimize`、`default project` 下使用 `emptyPointer()` 分支未直接测试。 | **平台集成测试**：补齐畸形属性跳过、`==` 分隔符、`mock` 与 `default project` 指针分支。 |
| `CwtValueConfig.kt` | 值规则实现 — **部分** | `CwtValueConfigTest`（6 个用例）覆盖了多种值类型、选项、`{...}` 块、`create`/`copy`/`delegated`/`delegatedWith`、`resolveFromPropertyConfig` 及 `userData` 隔离。 | 1. **`CwtValueConfig.mock` 在本包未测**（仅在 `Issue468Test` 与 `ParadoxScriptExpressionMatcherMockConfigTest` 验证）。<br>2. `CwtValueConfigImplWithConfigs` 的 `withConfigs`、`postProcess`、`postOptimize` 未直接验证。<br>3. `default project` 下 `emptyPointer()` 分支。 | **平台集成测试**：补充 `mock`、`withConfigs` 与 `postProcess` 测试。 |
| `CwtOptionConfig.kt` | 选项规则与缓存 — **部分（仅间接）** | 在 `CwtFileConfigTest`/`CwtPropertyConfigTest` 仅间接触及简单扁平选项（`## required`、`## severity = info`）。 | 1. **基于 `CacheBuilder` 的强缓存复用（无子选项时同 `(valueType, separatorType, key, value)` 返回同一实例）**未测。<br>2. **嵌套选项块 `CwtOptionConfigImplNested`（如 `## predicate = { a = 1 b != 2 }`）与 `!=` 分隔符、`equals`/`hashCode`** 完全未测。<br>3. 缺失键/值/分隔符的畸形选项跳过分支未测。 | **高价值平台集成测试**：建议新增 `CwtOptionConfigTest`（可一并覆盖 `CwtOptionValueConfig`）。 |
| `CwtOptionValueConfig.kt` | 选项值规则与缓存 — **部分（仅间接）** | 在 `CwtFileConfigTest`/`CwtValueConfigTest` 仅间接触及 `## tag`。 | 1. **强缓存复用与嵌套选项值块 `CwtOptionValueConfigImplNested`** 未测。<br>2. `equals`/`hashCode`/`toString` 未测。 | 同上，合并到 `CwtOptionConfigTest`。 |

### 2.5 `config/delegated/`（28 个生产文件，0 个专用测试文件）

该子包仅 `CwtTypePresentationConfig.kt` 为纯密封接口，其余 **27 个文件均含 `Cwt*ConfigResolver` 解析逻辑**。当前在 `src/test/kotlin/icu/windea/pls/config/` 中**没有任何专用测试文件**，仅通过 `Issue324Test`、`Issue458Test`、`CwtConfigSearchTest`、`PresentableItemsTest`、`RelatedItemsTest` 等跨包测试对其中的少数规则进行了局部验证或业务加载时顺带经过：

1. **含复杂解析、校验或派生计算的委托规则（14 个，中/高测试价值）**：
   - **`CwtTypeConfig.kt`**：解析 `path`/`path_file`/`path_extension`/`path_strict`/`path_pattern`、`base_type == name` 自引用警告清空、`skip_root_key` 单值与列表变体、`subtypes`/`localisation`/`images` 嵌套组装，以及 `attributes` 与 `typeKeyPrefixConfig`（打标 `TagType.TypeKeyPrefix`）懒加载计算。缺口：空属性跳过、`base_type == name` 纠偏、`typeKeyPrefixConfig` 标记与多 `skip_root_key` 组合。
   - **`CwtSubtypeConfig.kt`**：解析 `subtype[name]` 与 5 项选项元数据（`type_key_filter`、`type_key_regex`、`starts_with`、`only_if_not`、`group`）。缺口：空名跳过与各项选项提取。
   - **`CwtTypeLocalisationConfig.kt` & `CwtTypeImagesConfig.kt`**：调用 `expandBySubtypeExpression()` 递归打平嵌套 `subtype[...]`，对打平后为空的情况警告返回 `null`，并通过 `getLocationConfigs(subtypes)` 动态匹配子类型。`Issue324Test` 与 `Issue458Test` 专项覆盖了 `CwtTypeLocalisationConfig` 的嵌套子类型打平与匹配，但 **`CwtTypeImagesConfig` 与“打平后为空返回 `null`”边界尚无测试**。
   - **`CwtLinkConfig.kt`**：解析常规/本地化链接、`from_data`/`from_argument` 缺少 `data_source` 时警告跳过、`input_scopes`/`input_scope` 兼容合并与作用域规范化、`dataSourceIndex` 越界校验及 `delegatedWith` 代理（注：第 210 行 `doResolve(linkConfig, isLocalisationLink)` 存在 `linkConfig.apply { CwtLinkConfigImpl(...) }` 未实际返回新实例的潜在隐患，极易在调用 `resolveForLocalisation(linkConfig)` 时静默失效）。**强烈建议补充专项测试**。
   - **`CwtModifierConfig.kt`**：`resolve` 与 `resolveFromDefinitionModifier`（将 `$` 替换为 `<$typeExpression>`）、空分类跳过、`categoryConfigMap` 绑定与 `supportedScopes` 优先级切换（有绑定分类走 `ParadoxScopeManager`，否则回退 `optionMetadata.supportedScopes`）。**中高测试价值**。
   - **`CwtComplexEnumConfig.kt`**：`resolve`（缺属性/缺 `name` 跳过、`case_insensitive`/`per_definition` 选项、`enumNameConfigs` 递归收集 `enum_name`）与 `resolveFromColumnConfig`（`## declare_complex_enum` 列声明变体）。**中高测试价值**。
   - **`CwtRowConfig.kt`**：CSV 行规则解析、`CwtRowType` 分发、`skip_last_row`/`skip_last_column`/`columns` 及 `attributes` 懒加载。**中测试价值**。
   - **`CwtMacroConfig.kt`**：兼容 `macro[...]` 与旧版 `directive[...]` 前缀，针对 `inline_script`（懒计算 `contextContainerConfig`）与 `definition_injection`（`modes`/`lenient_modes`/`replace_modes`/`create_modes` 大小写不敏感提取）分派不同实现。**中高测试价值**。
   - **`CwtDeclarationConfig.kt`**：`inputName ?: config.key.takeIf { it.isIdentifier() }` 合法性筛选、`attributes` 与 `rootConfig`（调用 `CwtConfigInlineService.inlineForConfig`）懒计算。**中测试价值**。
   - **`CwtDatabaseObjectTypeConfig.kt`**：校验 `type` 与 `localisation` 不能同时缺失，并通过 `getConfigForType(isBase)` 构造 mock `CwtValueConfig`。**中测试价值**。
   - **`CwtAliasConfig.kt`**：`alias[name:subName]` 拆分、`subNameExpression` 构造及 `postProcess` 收集路径/参数信息。**中测试价值**。
   - **`CwtLocaleConfig.kt`**：`resolve`、`resolveAuto()`、`resolveAutoOs()`、`resolveFallback()`（`AutoCwtLocaleConfig`/`FallbackCwtLocaleConfig` 的 `equals`/`hashCode`/`presentableText`/`config` 抛异常契约）。**中测试价值**。
   - **`CwtScopeConfig.kt`**：`aliases` 与 `is_subscope_of` 通过 `ParadoxScope.getId` 规范化及空属性跳过。**中低测试价值**。
2. **轻量解析型委托规则（13 个，低优先级）**：
   - `CwtLocationConfig.kt`、`CwtSingleAliasConfig.kt`、`CwtEnumConfig.kt`、`CwtUnionConfig.kt`、`CwtDynamicValueTypeConfig.kt`、`CwtDefineConfig.kt`、`CwtDefineNamespaceConfig.kt`、`CwtDefineVariableConfig.kt`、`CwtLocalisationCommandConfig.kt`、`CwtLocalisationPromotionConfig.kt`、`CwtModifierCategoryConfig.kt`、`CwtScopeGroupConfig.kt`、`CwtSystemScopeConfig.kt`。
   - 这 13 个文件解析逻辑均较为直接（提取键名/子值、空值跳过或列表收集，多数无复杂分支）；可通过少量参数化测试或集成加载测试统一覆盖其“合法解析 + 缺属性/缺值返回 `null`”边界，无需为每个文件单独设立大测试类。

### 2.6 `config/detached/`（4 个生产文件，0 个测试文件）

| 生产文件 | 类别与覆盖状态 | 说明与建议 |
|---|---|---|
| `CwtExpandedAliasConfig.kt` | 纯 DTO — **不适用** | 由 `CwtConfigExpansionServiceTest` 充分覆盖其构造与字段访问。 |
| `CwtExpandedSingleAliasConfig.kt` | 纯 DTO — **不适用** | 同上。 |
| `CwtExpandedUnionConfig.kt` | 纯 DTO — **不适用** | 同上。 |
| `CwtOverrideConfig.kt` | 解析器 — **缺失** | 解析 `overrides/{path}` 下的路径规范化（`resolvePath()`）与 `ParadoxOverrideStrategy` 映射（大写匹配、非法策略返回 `null`）。**轻量可测（中低优先级）**。 |

### 2.7 `config/extended/`（8 个生产文件，0 个测试文件）

| 生产文件 | 逻辑特征与覆盖状态 | 说明与建议 |
|---|---|---|
| `CwtExtendedParameterConfig.kt` | **缺失**（含高价值逻辑） | 缺少 `## context_key` 时警告返回 `null`；根据 `contextConfigsType`（`single` vs `multiple`）与 `CwtConfigInlineService.inlineForConfig`/`inlineForContextConfig` 懒计算 `getContextContainerConfig()` 与 `getContextConfigs()`。**建议中优先级补测**。 |
| `CwtExtendedInlineScriptConfig.kt` | **缺失**（含高价值逻辑） | 同上，按 `single`/`multiple` 计算内联脚本的上下文容器与上下文规则列表（不要求 `context_key`）。**建议中优先级补测**。 |
| `CwtExtendedDefinitionConfig.kt`、`CwtExtendedOnActionConfig.kt` | **缺失** | 分别校验必需选项 `## type` 与 `## event_type` 缺失返回 `null`，以及属性/值两种形态取名与 `hint` 提取。**建议中低优先级补测**。 |
| `CwtExtendedGameRuleConfig.kt` | **缺失** | 支持属性与值两种形态，属性形态懒计算 `rootConfig`（`inlineForConfig`），值形态返回 `null`。**建议低优先级补测**。 |
| `CwtExtendedScriptedVariableConfig.kt`、`CwtExtendedComplexEnumValueConfig.kt`、`CwtExtendedDynamicValueConfig.kt` | **缺失** | 轻量解析器（提取 `name`/`type`/`hint`），可合并进行轻量参数化测试，优先级低。 |

### 2.8 `config/internal/`（3 个生产文件，0 个测试文件）

| 生产文件 | 逻辑特征与覆盖状态 | 说明与建议 |
|---|---|---|
| `CwtSchemaConfig.kt` | **缺失** | `resolveInFile` 按 `CwtSchemaExpression` 类型将文件顶级属性分类到 `enums`、`constraints` 与 `properties` 并写入 `initializer.schemas`。与 `CwtConfigSchemaManager` 协同，**建议中优先级补测**。 |
| `CwtFoldingSettingsConfig.kt` | **缺失** | `resolveInFile` 解析多层折叠配置，校验非空子属性与必需 `placeholder` 属性，缺失时打 warn 日志并跳过。**建议低优先级补测**。 |
| `CwtPostfixTemplateSettingsConfig.kt` | **缺失** | `resolveInFile` 解析后缀模板配置，校验 `key` 与 `expression` 必需性及 `variables` 映射提取。**建议低优先级补测**。 |

### 2.9 `configExpression/`（12 个生产文件，9 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `CwtConfigExpression.kt`、`CwtLocationExpression.kt`、`CwtDataExpressionMetadata.kt` | 纯接口 — **不适用** | 被各具体表达式测试充分覆盖。 | 无独立逻辑。 | 无需单独测试。 |
| `CwtDataExpressionRole.kt` | 枚举 + 辅助方法 — **部分** | 在 `CwtDataExpressionTest` 中作为参数使用。 | `toBoolean()`、`isKey()`、`isValue()`、`fromBoolean()` 与 `toString()` 无直接单测。 | 纯单测（极低成本，可并入 `CwtDataExpressionTest`）。 |
| `CwtDataExpressionMetadataBase.kt` | 元数据存储与委托 — **部分** | 通过 `CwtDataExpressionTest` 验证 `value`/`condition`/`ignoreCase`/`intRange`/`floatRange`/`snippetTemplates`。 | `suffixes` 属性、`Keys.wildcard` 与 `intRange`/`floatRange` 赋值时自动调用 `.normalize()` 的行为未独立测。 | 可在 `CwtDataExpressionTest` 补充。 |
| `CwtCardinalityExpression.kt` | 核心表达式 — **良好（85%）** | `CwtCardinalityExpressionTest`（3 用例）与 `CwtCardinalityExpressionEdgeCasesTest`（8 用例）覆盖了空串、基本区间、无限 `inf`（大小写不敏感）、宽松标记 `~`、无分隔符/非法上下限/负数钳制/多重符号/`equals`/`hashCode`。 | 1. **`min > max` 回退到空表达式（`5..2`）未测**。<br>2. **`isRequired()`（`!lenientMin && min > 0`）与解构 `component1..4()` 未测**。 | **纯单元测试**，补充成本极低。 |
| `CwtImageLocationExpression.kt` | 核心表达式 — **良好（85%）** | `CwtImageLocationExpressionTest`（6 用例）覆盖空串、普通路径、占位符 `$`、`$name`、`framePaths` 与组合参数。 | 多路径逗号分隔（`$n1,$n2`）、重复同类参数覆盖行为、解构 `component1..4()`。 | **纯单元测试**。 |
| `CwtLocalisationLocationExpression.kt` | 核心表达式 — **良好（85%）** | `CwtLocalisationLocationExpressionTest`（6 用例）覆盖空串、普通串、占位符 `$`、`$name`、`u` 强制大写与组合参数。 | 未知参数忽略行为、多路径逗号分隔、无占位符时 `|u` 的解析状态、解构 `component1..4()`。 | **纯单元测试**。 |
| `CwtSchemaExpression.kt` | 核心表达式 — **完整（95%）** | `CwtSchemaExpressionTest`（7 用例）与 `CwtSchemaExpressionEdgeCasesTest`（7 用例）全面覆盖 5 种形态、空名、转义 `\$`、奇数 `$` 回退与优先级。 | 无明显缺口。 | **纯单元测试**（现状良好）。 |
| `CwtDataExpression.kt` | 核心表达式 — **良好（80%）** | `CwtDataExpressionTest`（63 用例）逐一覆盖全部 50+ `CwtDataTypes`、`role` 缓存隔离、空串单例、`resolveBlock`、`resolveTemplate`、`create` 与 `equals`/`hashCode`。 | 1. `suffixes` 元数据（如支持后缀限定的扩展规则）未被检查。<br>2. 路径前缀兼容 EU5（`game/in_game/`、`game/main_menu/`、`game/loading_screen/`）在 `Icon`/`FilePath` 的剥离未显式测试。 | **平台集成测试（需 EP）**：在 `CwtDataExpressionTest` 中补齐。 |
| `CwtTemplateExpression.kt` | 核心表达式 — **部分（存在静默跳过风险）** | `CwtTemplateExpressionTest`（13 用例）覆盖空串、纯常量、首尾/中间/相邻动态片段、含空格回退与缓存；`CwtTemplateExpressionResolveFromConfigTest`（3 用例）覆盖 `resolveFromConfig` 的普通模板、非模板和内置修正规则模板。 | 1. **非标识符特殊字符拆分路径（`#129 #232`：`addToSnippets` 中 `!it.isIdentifierChar()` 递归拆分，如 `value[gui_element_name]:localisation` 或含 `.`/`:` 且其余部分仅常量时的回退）未测**。<br>2. **11 个方法存在 `if (!hasEp()) return` 静默跳过隐患**。 | **平台集成测试（需 EP）**：移除静默跳过并补充特殊符号拆分用例。 |
| `CwtConfigExpressionService.kt` | 表达式分派与字面量收集服务 — **部分（仅间接）** | `resolve`、`resolveTemplate`、`processTextPatterns` 由 `CwtDataExpressionTest` 与 `CwtTemplateExpressionTest` 充分间接覆盖。 | **`collectLiterals(dataExpression, configGroup, result)` 完全无专用测试**：覆盖 `Bool`（`yes`/`no`）、`Constant`、`EnumValue`（简单枚举取值）、`Expandable`（带递归守卫展开收集）四大分支。 | **高价值平台集成测试**：可新增测试或并入 `CwtConfigServiceTest`（验证 `CwtConfigManager.selectLiterals` 端到端）。 |

### 2.10 `configGroup/`（9 个生产文件，1 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有/间接测试情况 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `CwtConfigGroupRefreshStatusListener.kt`、`_models.kt` | 接口与模型载体 — **不适用** | `CwtConfigGroupFileSource` 等在 `ChronicleTestManager` 中使用。 | 无独立业务逻辑。 | 无需单独测试（`CwtConfigGroupMockConfigs` 字段可按需做存在性校验）。 |
| `_accessors.kt` | 键注册扩展 — **缺失（薄委托）** | 声明 `CwtConfigGroup.mockConfigs` 与 `modificationTrackers`。 | 首次访问懒初始化缓存稳定性。 | 低优先级；可在 `CwtConfigGroup` 测试中顺带验证。 |
| `CwtConfigGroup.kt` | 规则分组容器与初始化核心 — **部分（仅间接）** | 所有 `ChronicleTestScope.initConfigGroups` 间接触发 `create` 与 `init()` 主流程。 | 1. **`init()` 协程互斥锁（`Mutex`）重入/并发初始化、二次刷新替换 `_dataModel` 与递增 `modificationTracker`、清零 `clearUserData()`** 未直接验证。<br>2. **`clear()` 后退化为只读空模型 `Empty` 与新 `_initializer`** 未测。<br>3. `applyProcessors`/`applyPostProcessors` 异常捕获与 `CancellationException` 重抛、`equals`/`hashCode`（按 `gameType + project`）。 | **高价值平台集成测试**：可通过轻量自定义 `CwtConfigGroupProcessor`/`PostProcessor`（或 `ExtensionTestUtil.maskExtensions`）覆盖初始化状态机与 `clear()`。 |
| `CwtConfigGroupService.kt` | 规则分组生命周期服务 — **部分（仅间接）** | `ChronicleTestManager` 调用 `getConfigGroups()` 与 `processConfigGroups(..., refresh = false)`。 | 1. **`project.isDefault` 委托应用级单例缓存**与已销毁项目提前返回分支。<br>2. `getConfigGroup` 未知/缺失时兜底创建空分组、`checkConfigGroupInitialized` 对 `Core` 与特定游戏类型的双重检查。<br>3. `processConfigGroups(..., refresh = true)`、`updateRefreshStatus()` 发布 `CwtConfigGroupRefreshStatusListener.TOPIC`。<br>4. 注：`initConfigGroupsAsync`、`refreshConfigGroupsAsync`、`refreshBuiltInConfigFiles` 含较重的后台进度条与通知 UI 胶水，**不建议在普通单测中强测 UI 弹窗**。 | **平台集成测试（聚焦无 UI 核心状态方法）**：测试缓存分流、`checkConfigGroupInitialized`、`processConfigGroups`（同时初始化应用级分组）与 `updateRefreshStatus`；UI 进度条与通知动作属于低 ROI UI 胶水。 |
| `CwtConfigFileService.kt` | 规则文件路径与分组归属服务 — **部分（极低）** | `CwtConfigFileServiceTest`（1 个用例）仅测 `getGameTypeFromRepoFile`（对 `cwt/core` 与本地受 `Assume` 控制的 `cwt/cwtools-*`）。 | 1. **`getFilePath`（区分 `CwtFileType`、按 `CwtConfigGroupFileProvider` 解析相对路径）完全未测**。<br>2. **`isInternalFile`（3 个重载：含 `VirtualFileService.isLightFile`、仓库路径含 `internal` 目录、`internal/` 前缀）完全未测**。<br>3. **`isRootDirectory`、`getContainingConfigGroup`（FileProvider 优先 + 仓库回退）完全未测**。<br>4. `repoRoot2GameType` 缓存命中与 `dispose()` 清理未测。 | **高价值平台集成测试**：借助临时 VFS 文件或自定义 `CwtConfigGroupFileProvider` EP 测试全部路径判定与归属逻辑，摆脱对本地外部仓库的单一依赖。 |
| `CwtConfigFileChangeCollector.kt` | VFS 变更收集与脏标记核心 — **缺失** | 无任何测试引用。 | 1. 6 类 `VFileEvent`（Create/Delete/Copy/Move/PropertyChange(`PROP_NAME`)/ContentChange）对 `.cwt`（忽略大小写）与非 `.cwt` 文件的过滤。<br>2. `isChanged()` 判定与 `afterVfsChange()` 跳过 `CwtBuiltInConfigGroupFileProvider`、未启用 Provider、以及 **`Core` 变更扩散标记所有具体游戏分组 `changed = true`**。 | **高价值平台集成测试**：构造虚拟 `VFileEvent` 对象即可完全确定性测试事件收集与 `afterVfsChange` 扩散逻辑。 |
| `CwtConfigFileListener.kt` | `AsyncFileListener` 薄包装 — **缺失** | 无任何测试引用。 | `prepareChange` 当无有效 `.cwt` 变更时返回 `null`，有变更时返回调用 `afterVfsChange()` 的 `ChangeApplier`。 | **轻量平台测试**：与 `CwtConfigFileChangeCollector` 联动验证。 |
| `CwtConfigGroupPsiTreeChangePreprocessor.kt` | PSI 树变更预处理器 — **缺失** | 无任何测试引用。 | `canAffectPsi` 过滤、非 `CwtFile` 忽略、非内置且已启用 Provider 命中时对当前分组及（当为 `Core` 时）全量特定游戏分组置 `changed = true` 并广播刷新状态。 | **中价值平台集成测试**：在 `BasePlatformTestCase` 中编辑规则文件或直接构造 `PsiTreeChangeEventImpl` 验证标记逻辑。 |

### 2.11 `manipulation/`（5 个生产文件，2 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有/间接测试情况 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `CwtConfigInlineMode.kt` | 纯枚举 — **不适用** | 被 `CwtConfigInlineService` 使用。 | 无独立逻辑。 | 无需单独测试。 |
| `CwtConfigExpansionService.kt` | 规则展开核心服务 — **良好（75%）** | `CwtConfigExpansionServiceTest`（11 用例）覆盖 `expandBySubtypeExpression`、`expandConfigExpression`、`expandUnion`、`expandAlias`、`expandSingleAlias`、`expandExpandable`。`ParadoxConfigExpansionServiceTest` 与 `Issue324Test`/`Issue374Test` 跨包强化了下游表现。 | 1. 各方法传入 **`null` / 空集合 / 空名 / 缺失名** 时的空流快退分支。<br>2. `expandBySubtypeExpression` 递归嵌套 `subtype[...]` 合并表达式、`expandConfigExpression` 的 `AliasKeysField` 分支与 `forValue = false/true` 对 `CwtValueConfig` 区分。<br>3. **`@RecursionSensitive` 递归守卫在循环 `union`/`alias`/`single_alias` 下的防重入截断行为**未在专项测试中直接验证。<br>4. `expandExpandable` 传入 `AliasName` 类型。 | **高价值平台集成测试**：在 `CwtConfigExpansionServiceTest` 中补全上述边缘与递归守卫用例。 |
| `CwtConfigManipulationService.kt` | 规则深拷贝与合并核心服务 — **部分（仅 ~35%）** | `CwtConfigManipulationServiceTest`（10 用例）与 `CwtConfigInjectionTest` 充分覆盖了 `deepCopyConfigs` 与 `deepCopyConfigsBySubtypeExpression` 及其递归守卫、空子集/非块返回、`optionMetadata` 保留。 | 1. **`mergeConfigs` 全部路径完全未测**（单值块递归合并、单值非块合并、同键属性合并、属性 vs 值互斥返回空、多对一列表合并、按 `getDistinctKey` 求交集）。<br>2. **`mergeDataExpression` 全部类型兼容矩阵完全未测**（`Block` 互斥、常量忽略大小写归一化、`Any`/`Literal`/`Scalar`/`Int`/`Float`/`ColorField`/`IntPercentageField`/`DynamicValue`/`ScopeField`/`ValueField`/`VariableField` 以及 `Expandable` 带递归守卫展开合并）。<br>3. **`mergeValueConfig`、`mergeAndMatchValueConfigs`、`mergeOptionMetadata`、`skipMergedConfigs`、`extractSubtypeExpression`、`mergeSubtypeExpression` 无直接单测**。 | **极高价值测试空白**：合并矩阵逻辑极其复杂且影响规则上下文融合与检查精度；`extractSubtypeExpression`/`mergeSubtypeExpression`/`skipMergedConfigs` 可纯单测，其余可用轻量 `BasePlatformTestCase` 快速补全。 |
| `CwtConfigInlineService.kt` | 规则内联核心服务 — **缺失（仅 Issue430 局部覆盖）** | 仅 `Issue430Test` 验证了 `inlineAlias`（模板键保留 + `SingleAliasRight` 连锁内联）；其余无专用测试。 | 1. **`inlineAlias` 对 `==`（`DoubleEqual`）分隔符保留语义、选项元数据合并与嵌套 `SingleAliasRight` 缺失返回 `null`** 未测。<br>2. **`inlineSingleAlias`（两重载）、`inlineMacro`（内联脚本宏）、`inlineForConfig`（属性 vs 值分派）、`inlineForContextConfig` 完全无专用测试**。<br>3. **`inlineWithConfig` 全部 4 种 `CwtConfigInlineMode`（`KEY_TO_KEY`、`KEY_TO_VALUE`、`VALUE_TO_KEY`、`VALUE_TO_VALUE`）及非法配置返回 `null` 分支完全未测**。 | **高价值平台集成测试**：新增 `CwtConfigInlineServiceTest`，逐一覆盖内联模式、分隔符保留、元数据合并与父规则链重置。 |
| `CwtConfigScopeAwareManipulationService.kt` | 作用域语义判断辅助 — **缺失** | 无任何测试引用。 | `isTrigger`、`isEffect`、`isTriggerOrEffect`、`withinTriggerClause`、`withinEffectClause`、`withinTriggerOrEffectClause`（沿着 `parents(withSelf = true)` 向上回溯）均未测。 | **轻量测试（中优先级）**：构造带 `aliasConfig` 的 `CwtPropertyConfig` 树即可直接断言。 |

### 2.12 `match/`（5 个生产文件，1 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有/间接测试情况 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `CwtTemplateMatchGroup.kt`、`CwtTemplateMatchResult.kt` | 纯 DTO — **不适用** | 被 `CwtTemplateMatchServiceTest` 充分断言。 | 无独立逻辑。 | 无需单独测试。 |
| `CwtTemplateMatchService.kt` | 模板匹配引擎 — **良好（~90%）** | `CwtTemplateMatchServiceTest`（28 个纯单测）全面覆盖了完整模式、不完整模式（常量前缀、忽略尾部片段、大小写忽略、连续动态片段、空串与失败回退）。`ParadoxTemplateMatchServiceTest` 与 `Issue430Test` 做了业务协同验证。 | **`toRegex(templateExpression)` 与 `regexCache`（`\Q...\E` 转义常量、`(.*?)` 非贪婪通配与 `IGNORE_CASE`）完全未测**。 | **纯单元测试**：在 `CwtTemplateMatchServiceTest` 补充 `toRegex` 用例（含正则元字符常量转义）。 |
| `CwtConfigMatchService.kt` | 规则索引与路径匹配核心 — **缺失（仅跨包局部间接）** | `CwtConfigSearchTest` 间接经过 `processMatchedConfigsById` 的几个类型；`matchesFilePath` 在定义/复杂枚举/行规则匹配中被广泛间接使用。 | 1. **`processMatchedConfigsById` 全量 21 种 `CwtIdMatchableConfig` 分派（特别是 `CwtAliasConfig` 按 `:` 拆分且区分常量标识符忽略大小写 vs 非标识符精确匹配、`CwtExtendedComplexEnumValueConfig`/`CwtExtendedDynamicValueConfig` 按 `:` 拆分、及 `CwtLocalisationCommandConfig` 的疑难分支与 `UnsupportedOperationException`）完全无直接单测**。<br>2. **`matchesFilePath` 全部优先级与短路规则**（`pathPatterns` Ant 匹配优先、`pathFile` 与 `pathExtension` 互斥条件、`paths` + `pathStrict` 组合、`filePath == null` 放行、全空规则返回 `false`）无直接单测。<br>3. `isAliasEntry`、`isSingleAliasEntry`、`getConfigToMatchFilePath`、`processMatchedConfigsByFilePath` 无直接单测。 | **极高价值测试空白**：发现 `CwtConfigMatchService.kt` 第 123 行 `CwtLocalisationCommandConfig ->`（匹配了伴生对象而非 `CwtLocalisationCommandConfig::class.java`，会导致按 ID 匹配本地化命令时抛出 `UnsupportedOperationException`！）；**建议作为最高优先级之一编写专门的 `CwtConfigMatchServiceTest`**。 |
| `CwtConfigExpressionMatchService.kt` | 数据表达式语义分类匹配 — **缺失** | 无任何直接测试（仅被 `CwtDeclarationConfigAttributesEvaluatorTest` 间接触及前 3 个方法）。 | `matchesDynamicValue`、`matchesParameter`、`matchesLocalisationParameter`、`matchesScopeInferrableDefinitionReference`（含带点号子类型截取 `.substringBefore('.')`）、`matchesOnActionReference`、`matchesEventReference`、`matchesExternalReference`、`matchesShaderEffect`、`matchesMeshLocator` 均无直接单测。 | **高价值纯单测 / 轻量平台测试**：分支清晰，补测成本极低。 |

### 2.13 `model/`（8 个生产文件，0 个测试文件）

| 生产文件 | 覆盖状态 | 说明 |
|---|---|---|
| `CwtConfigGroupDataModel.kt`、`CwtTypeModel.kt`、`CwtScopeModel.kt`、`CwtLinkModel.kt`、`CwtUnionModel.kt`、`CwtAliasModel.kt`、`CwtSingleAliasModel.kt`、`CwtMacroModel.kt` | **不适用** | 全部为规则分组内部数据容器接口 + 基于 FastUtil 的 `*Base` 可变集合容器 + `Empty*` 只读空单例（含 `trim()` 内存修剪），无复杂业务逻辑；在所有加载与查询测试中被广泛作为数据载体使用。 |

### 2.14 `option/`（3 个生产文件，0 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有/间接测试情况 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `CwtOptionMetadata.kt` | 选项元数据接口 — **不适用** | 定义 33 个选项属性与默认 getter。 | 无独立逻辑。 | 无需单独测试。 |
| `CwtOptionMetadataBase.kt` | 元数据存储与复制合并 — **部分（仅间接）** | `CwtFileConfigTest`/`CwtPropertyConfigTest`/`CwtValueConfigTest` 与 `CwtConfigManipulationServiceTest` 间接用到读写与 `copyTo`/`mergeTo`。 | `copyTo`/`mergeTo` 在目标非 `CwtOptionMetadataBase` 时的安全返回、全量 33 个 key 读写及 `supportedScopes` 默认 `ParadoxScopeConstants.anyScopes` 语义未专项验证。 | **纯单元测试（低成本）**：不依赖平台即可测试 `Keys` 存取与 `copyTo`/`mergeTo`。 |
| `CwtOptionMetadataService.kt` | 选项解析与后处理核心 — **缺失（仅局部间接）** | 仅在 `CwtPropertyConfigTest` 等测试中附带验证了 `required`、`severity`、`tag`、`inject` 4 个字段。 | 1. **其余 20+ `processOptionConfig` 分支未测**（`api_status`、`cardinality`、`cardinality_min/max_define`、`predicate` 联动设置 `usePredicateBasedMatch = true`、`push_scope`、`replace_scope`/`replace_scopes`、`scope`/`scopes`、`type_key_filter`、`type_key_regex`、`file_extensions`、`modifier_categories` 等）。<br>2. **`processOptionValueConfig` 中 `"inherit"` 分支（第 159 行实际赋值 `optionMetadata.primary = true` 而非 `inherit`）未测**。<br>3. **`CwtConfigThreadContext.skipProcessingOptionMetadata` 跳过处理仅保留 `optionConfigs` 分支完全未测**。<br>4. **`processFinal` 自动推导默认基数（`Constant`/`EnumValue` 推断 `1..~1`）与合成初始 `scopeContext`（`replaceScopes.resolveNext(pushScope)` vs `pushScope`）完全未测**。 | **极高价值测试空白**：强烈建议新增 `CwtOptionMetadataServiceTest`，覆盖全量选项键、标志、线程跳过开关以及默认基数/作用域上下文后处理。 |

### 2.15 `scopes/`（4 个生产文件，0 个测试文件）

| 生产文件 | 类别与覆盖状态 | 说明与缺口 | 可测试性与推荐形态 |
|---|---|---|---|
| `CwtFilePathResolutionScope.kt` | 纯字符串路径解析助手 — **缺失** | `resolvePath()`（剥离 `CwtConfigConstants.pathPrefixes` 4 种前缀并 `normalizePath()` + `orNull()`）与 `resolvePathExtension()`（剥离前导 `.` 与空串处理）无直接测试。 | **高价值纯单元测试**：零平台依赖，几条断言即可覆盖 4 种游戏前缀与路径归一化边界。 |
| `CwtDataExpressionMetadataResolutionScope.kt` | 元数据解析助手 — **部分（仅间接）** | `resolveValue`、`resolveIntRange`、`resolveFloatRange`、`resolveSnippetTemplates` 通过 `CwtDataExpressionTest` 间接覆盖。 | 无明显缺口；可随纯单测顺带补齐。 |
| `CwtOptionMetadataResolutionScope.kt` | 选项值解析助手 — **缺失** | 10 个解析方法（`resolveValues`、`resolveValueOrValues`、`resolvePredicate`、`resolveReplaceScopes` 键小写与值 `ParadoxScope.getId`、`resolvePushScope`、`resolveSupportedScopes`、`resolveTypeKeyFilter` 正反操作符与忽略大小写集合、`resolveTypeKeyRegex`、`resolveFileExtensions`）均无直接测试。 | **高价值平台/轻量单元测试**：需 `CwtOptionConfig`/`CwtOptionValueConfig`（静态 `create` 工厂即可，不依赖 PSI！），极适合单测覆盖。 |
| `CwtConfigResolutionScope.kt` | 内部日志前缀格式化接口 — **不适用** | 带 `project.isDefault` 短路与 `[gameTypeId] [fileName#Lxx]` 日志前缀格式化。 | **薄日志胶水，ROI 极低，不建议单独投入单测**。 |

### 2.16 `select/`（4 个生产文件，1 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `CwtConfigSelectDsl.kt`、`CwtConfigSelectScope.kt` | DSL 标记与接口 — **不适用** | 由 `CwtConfigSelectDslTest` 充分使用。 | 无独立实现逻辑。 | 无需单独测试。 |
| `_extensions.kt` | DSL 入口函数 — **完整** | `selectConfigScope` 在 `CwtConfigSelectDslTest` 全部 16 个用例中均被调用。 | 可选：测试传入自定义 `scope` 参数（价值低）。 | 已充分覆盖。 |
| `CwtConfigSelectScopeImpl.kt` | DSL 核心实现 — **良好（~80%）** | `CwtConfigSelectDslTest`（16 用例）覆盖了 `walkUp`、`walkDown`（含 `PRE_ORDER`/`POST_ORDER`）、`members`/`properties`/`values`、`asProperty`/`asValue`/`asBlock`、`ofKey`/`ofKeys`/`ofValue`/`ofValues`、`queryBy`（单路径、通配符、多路径、`-` 段、Sequence 级联）。 | 1. **全部可空接收者重载**（`CwtMemberConfig<*>?.asProperty()`、`CwtPropertyConfig?.ofKey(...)`、`CwtMemberContainerConfig<*>?.query()`/`queryBy(...)` 传入 `null` 安全返回）。<br>2. **`vararg` 重载**（`ofKeys(vararg)`、`ofValues(vararg)`、`queryBy(vararg)`）。<br>3. `Sequence.query()` 与 `literalValue()` 对非块属性/块属性的独立断言。 | **平台集成测试**：在 `CwtConfigSelectDslTest` 中补全可空重载与 `vararg` 重载即可达到近 100% 覆盖。 |

### 2.17 `util/`（6 个生产文件，3 个测试文件）

| 生产文件 | 类别与覆盖状态 | 已有/间接测试情况 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `CwtConfigVisitors.kt` | 规则访问器体系 — **良好（~85%）** | `CwtMemberConfigVisitorTest`（3 用例）、`CwtMemberConfigRecursiveVisitorTest`（3 用例）、`CwtMemberConfigExpandedRecursiveVisitorTest`（17 用例）覆盖了分发、直接子遍历、前后序、短路返回、`single_alias`/`alias` 展开、深层递归守卫与布尔开关。 | `CwtMemberConfigExpandedRecursiveVisitor` 的 **`forUnion` 开关（`forUnion = false/true`）与 `visitUnion` 展开路径**完全未测；`depth` 与 `expanded` 只读属性未显式断言。 | **平台集成测试**：在 `CwtMemberConfigExpandedRecursiveVisitorTest` 补充 `union` 展开与 `depth`/`expanded` 断言。 |
| `CwtConfigVisitorManager.kt` | 展开访问调度核心 — **部分（仅间接）** | 通过 `CwtMemberConfigExpandedRecursiveVisitorTest` 间接经过 `SingleAliasRight` 与 `AliasKeysField` 路径。 | 1. **`UnionValue` 与 `AliasMatchLeft`（含 `keyExpression` 合法性校验，仅 `CwtPropertyConfig` 生效而 `CwtValueConfig` 忽略）完全未测**。<br>2. **非递归普通 `CwtMemberConfigVisitor` 直接调用 `visitExpanded`** 分支未测。<br>3. 缺失目标名 / `forUnion = false` / `forAlias = false` / `forSingleAlias = false` 的提前返回与循环展开递归守卫。 | **高价值平台集成测试**：建议新增 `CwtConfigVisitorManagerTest` 直接覆写各分支与 `AliasMatchLeft` 校验。 |
| `CwtConfigManager.kt` | 核心规则工具与缓存管理器 — **缺失（仅跨包零星调用）** | 仅 `selectSinglePrioritizedConfig` 在 `Issue430Test` 被调用；其余仅间接经过。 | 1. **`getConfigPath` / `getConfigType` / `getDocumentation`（非 CWT 语言返回 `null`、`CwtFile`/`CwtRootBlock` 返回空路径、`CachedValue` 缓存命中）**无专用测试。<br>2. **`getEntryName`、`getEntryConfigs`（5 类规则及 `inlineConfig`/`aliasConfig`/`singleAliasConfig` 优先级链路）完全未测**。<br>3. **`selectFirstPrioritizedConfig` vs `selectSinglePrioritizedConfig`（去重后最高优先级唯一性及平局返回 `null`）、`sortedByPriority`（含表达式为 `null` 时置顶 `Double.MAX_VALUE`）**未设边界单测。<br>4. **`getModifierCategories`、`selectLiterals`、`getWithinBlockKeys`、`getFilePathPatterns*`** 无专用测试。 | **极高价值测试空白**：核心高频管理器；`sortedByPriority`、`selectFirstPrioritizedConfig`、`selectSinglePrioritizedConfig`、`getEntryName`、`getEntryConfigs`、`getModifierCategories` 等均可构造轻量规则测试，`getConfigPath`/`getConfigType`/`getDocumentation` 可结合 CWT PSI 验证。 |
| `CwtConfigKeyManager.kt` | 规则键生成核心 — **缺失（仅跨包调用 `getIdentifierKey`）** | `ParadoxDefinition*Test` 在跨包测试中调用了 `getIdentifierKey(declaration, "\u0000", -1)`。 | 1. `getIdentifierKey` 的 **`maxDepth` 深度截断**（`maxDepth = 0`/`1`）、**排序规范化**与 **`CwtOptionMemberConfig` 重载**未测。<br>2. **`getDistinctKey`（递归内联 `single_alias`、循环 `single_alias` 守卫返回 `"..."`、分隔符统一为 `'='`、排序与 `\u0000` 拼接）完全未测**。 | **高价值平台/轻量测试**：分支集中且逻辑独立，极易补全高覆盖测试。 |
| `CwtConfigExpressionManager.kt` | 表达式计算工具 — **部分（跨包仅测 `extract`）** | `ParadoxTemplateExpressionTest` 测试了 `extract` 两个重载。 | 1. **`getPriority`（静态优先级、动态 `priorityProvider` 与默认 `DEFAULT` 回退）完全未测**。<br>2. **`resolvePlaceholder`（`isPlaceholder == false` 返回 `null`、`$` 替换、`forceUpperCase` 生效）完全未测**。<br>3. `extract` 当 `referenceExpressions.size` 不匹配抛出 `IllegalStateException` 异常分支未测。 | **极高 ROI 纯单元测试**：其中 `resolvePlaceholder`、`extract` 可纯单测，`getPriority` 可配合轻量 `CwtDataTypes` 与空 `CwtConfigGroup` 验证。 |
| `CwtConfigSchemaManager.kt` | 规则 Schema 上下文解析 — **缺失** | 无任何测试引用（仅在 CWT 代码补全业务路径间接使用）。 | 1. `getContextConfigs`（非 CWT 路径空、内部文件排除、多级 `subPaths` 过滤与末级属性键值区分 `flatten`）。<br>2. `matchesSchemaExpression`（`Constant`、`Enum`、`Template` 通配与 `Type`/`Constraint` 快速放行）。 | **高价值平台集成测试**：构造 `CwtSchemaConfig` 与 CWT 文件片段即可完整测试 Schema 上下文匹配。 |

### 2.18 不建议投入测试的区域汇总

为避免把测试维护预算消耗在低价值胶水代码上，以下部分明确**不建议单独投入单测**：

- **纯载体与标记接口（51 个文件）**：`annotations/`（3 文件）、`model/`（8 文件）、`attributes/` 7 个 DTO/接口、根包 7 个常量/注册表（除 `CwtDataTypes.EnumValue` 动态优先级外）、`config/` 10 个基础接口与 3 个 `CwtExpanded*` DTO、`CwtTypePresentationConfig`、`CwtConfigInlineMode`、`CwtTemplateMatchGroup`/`Result`、`CwtOptionMetadata`、`CwtConfigSelectDsl`/`Scope`、`configGroup/_models.kt`、`CwtConfigGroupRefreshStatusListener`、`configExpression/` 3 个接口。
- **薄日志与 UI 进度/通知胶水**：`CwtConfigResolutionScope.kt`（日志前缀格式化）、`CwtConfigGroupService.kt` 中的 `initConfigGroupsAsync` / `refreshConfigGroupsAsync` / `refreshBuiltInConfigFiles`（`withBackgroundProgress`、`withModalProgress`、通知气泡与 VFS 异步刷新 UI 胶水）。

---

## 三、既有测试结构规范审计（重点）

依据仓库测试规范（参见 [testing.md](../guidelines/testing.md)），对 `src/test/kotlin/icu/windea/pls/config/` 下全部 **24 个既有测试类（300 个 `@Test` 方法）** 逐一进行规范审计，重点核查**测试方法与测试点“一对多”问题**、**`@see` 目标标注**、**`// region ... // endregion` 分组注释**，以及**静默跳过与不必要的 `BasePlatformTestCase` 继承等稳定性隐患**。

### 3.1 逐类规范审计总表

| 测试文件 | 基类与形态 | `@Test` 数 | `@see` 标注状态 | `// region` 分组 | “一对多”方法数 | 其他主要结构/稳定性隐患 |
|---|---|---|---|---|---|---|
| `CwtConfigInjectionTest.kt` | `BasePlatformTestCase` | 3 | 不完整（缺 `CwtConfigService`、`CwtInjectedConfigProvider`） | 缺失 | **1/3**（`testInjection_appends_and_parentChain` 严重一对多） | 混用 6 个 `run { ... }` 块于单一方法内。 |
| `CwtDeclarationConfigAttributesEvaluatorTest.kt` | `BasePlatformTestCase, ChronicleTestScope` | 14 | 齐备（`@see CwtDeclarationConfigAttributesEvaluator`，可补 `CwtDeclarationConfigAttributes`） | 缺失 | 0/14 | 14 个用例按特性分类，缺少 `// region` 分组。 |
| `CwtConfigResolverServiceTest.kt` | `BasePlatformTestCase` | 4 | 齐备（`@see CwtConfigResolverService`） | 缺失 | **4/4**（全部 4 个方法均内嵌多个 `run` 块） | 仅测 `findConfigsByPathExpression`，类内 `getTestDataPath` 使用 `"/testData"`（无 `$CONTENT_ROOT`）。 |
| `CwtConfigServiceTest.kt` | `BasePlatformTestCase, ChronicleTestScope` | 59 | 齐备（`@see CwtConfigService`） | 齐备（2 个 region） | 0/59（仅尾部 3 个异常/透传方法含 2-3 个同类断言） | 其中 `getNameByConfigType` 区域的 17 个用例纯属字符串逻辑，可抽离为纯单测避免启动平台夹具。 |
| `CwtFileConfigTest.kt` | `BasePlatformTestCase` | 3 | 齐备（`@see CwtFileConfig`） | 缺失 | **3/3**（全部 3 个方法均混测多种字段与边界） | `testResolve_file_basic` 与 `testResolve_file_basic_rest` 实质是将同一文件的多项检查人为拆成两块。 |
| `CwtPropertyConfigTest.kt` | `BasePlatformTestCase` | 6 | 齐备（`@see CwtPropertyConfig`） | 不完整（仅末尾 2 个用例在 region 内） | **3/6** | `testResolver_create_copy_delegated_forProperty` 等混测多组 API 与多种格式边界。 |
| `CwtValueConfigTest.kt` | `BasePlatformTestCase` | 6 | 齐备（`@see CwtValueConfig`） | 不完整（仅末尾 3 个用例在 region 内） | **3/6** | 同上，多个 `run` 块和混合值类型塞入同一方法。 |
| `CwtCardinalityExpressionTest.kt` | 纯 JUnit4 | 3 | 齐备（`@see CwtCardinalityExpression`） | 缺失 | **2/3** | 多组 `run` 块混在同一 `@Test` 内。 |
| `CwtCardinalityExpressionEdgeCasesTest.kt` | 纯 JUnit4 | 8 | 齐备（`@see CwtCardinalityExpression`） | 缺失 | 0/8 | 粒度良好；与 `CwtCardinalityExpressionTest` 可按 region 规范整合或各自补充 region。 |
| `CwtDataExpressionTest.kt` | `BasePlatformTestCase` | 63 | 齐备（`@see CwtDataExpression`、`CwtDataExpressionMetadata`） | 齐备（9 个 region） | 1/63（轻度：`testCreate` 混测新实例、空串回退与元数据构建；其余按数据类型组织属合理“多对一/类型归组”） | 无明显结构隐患；需 EP 环境故继承 `BasePlatformTestCase` 合理。 |
| `CwtImageLocationExpressionTest.kt` | 纯 JUnit4 | 6 | 齐备（`@see CwtImageLocationExpression`） | 缺失 | 0/6 | 粒度良好，缺少 `// region`（可选）。 |
| `CwtLocalisationLocationExpressionTest.kt` | 纯 JUnit4 | 6 | 齐备（`@see CwtLocalisationLocationExpression`） | 缺失 | 0/6 | 粒度良好，缺少 `// region`（可选）。 |
| `CwtSchemaExpressionTest.kt` | 纯 JUnit4 | 7 | 齐备（`@see CwtSchemaExpression`） | 缺失 | 0/7 | 粒度良好。 |
| `CwtSchemaExpressionEdgeCasesTest.kt` | 纯 JUnit4 | 7 | 齐备（`@see CwtSchemaExpression`） | 缺失 | 0/7 | 粒度良好。 |
| `CwtTemplateExpressionTest.kt` | `BasePlatformTestCase` | 13 | 齐备（`@see CwtTemplateExpression`） | 缺失 | **1/13**（轻度：`testResolveDynamic_atStart_and_atEnd`） | **严重静默跳过风险**：11 个方法以 `if (!hasEp()) return` 开头，EP 异常时直接假绿通过；且混测起点与终点两个独立模板用例。 |
| `CwtTemplateExpressionResolveFromConfigTest.kt` | `BasePlatformTestCase, ChronicleTestScope` | 3 | 齐备（`@see CwtTemplateExpression`、`CwtValueConfig.mock`） | 缺失 | 0/3 | 结构整洁；可参考 `CwtTemplateExpressionTest` 合并或保持专注。 |
| `CwtConfigFileServiceTest.kt` | `BasePlatformTestCase, ChronicleTestScope` | 1 | 齐备（`@see CwtConfigFileService`） | 缺失 | **1/1**（轻度：单方法同时验证 `cwt/core` 与所有 `cwt/cwtools-*`） | 本地仓库缺失时使用 `Assume.assumeTrue` 跳过；覆盖面过窄，缺路径与内部文件测试；`@TestDataPath("/testData")` 不一致。 |
| `CwtConfigExpansionServiceTest.kt` | `BasePlatformTestCase, ChronicleTestScope` | 11 | 齐备（`@see CwtConfigExpansionService`） | 不完整（前 2 个方法未放入 region） | **3/11** | `testExpandConfigExpression_Basic`、`testExpandUnion_preservesDeclarationOrderAndDuplicates`、`testExpandExpandable` 混测多个独立目标。 |
| `CwtConfigManipulationServiceTest.kt` | `BasePlatformTestCase, ChronicleTestScope` | 10 | 齐备（`@see CwtConfigManipulationService`） | 缺失 | 0/10 | 粒度较好，但缺少 `// region` 对 `deepCopyConfigs` 与 `deepCopyConfigsBySubtypeExpression` 分组。 |
| `CwtTemplateMatchServiceTest.kt` | 纯 JUnit4 | 28 | 齐备（`@see CwtTemplateMatchService`、`CwtTemplateMatchResult`、`CwtTemplateMatchGroup`） | 齐备（5 个 region） | 0/28 | **模范级纯单测**：命名统一、1 对 1 粒度清晰、region 与 KDoc 完备。 |
| `CwtConfigSelectDslTest.kt` | `BasePlatformTestCase, ChronicleTestScope` | 16 | 不完整（仅 `@see CwtConfigSelectDsl`，缺 `CwtConfigSelectScope`、`CwtConfigSelectScopeImpl`、`selectConfigScope`） | 缺失 | **7/16** | 近半数方法混合多个 DSL 操作或模式，且缺少 `// region` 分组（Common / Filters / Queries）。 |
| `CwtMemberConfigVisitorTest.kt` | `BasePlatformTestCase` | 3 | 齐备（`@see CwtMemberConfigVisitor`） | 缺失 | **2/3** | `testDispatch_visitProperty_and_visitValue` 与 `testAcceptChildren_traversesDirectChildrenOnly` 混测多路径。 |
| `CwtMemberConfigRecursiveVisitorTest.kt` | `BasePlatformTestCase` | 3 | 齐备（`@see CwtMemberConfigRecursiveVisitor`） | 缺失 | 0/3 | 粒度良好，缺少 `// region`（可选）。 |
| `CwtMemberConfigExpandedRecursiveVisitorTest.kt` | `BasePlatformTestCase, ChronicleTestScope` | 17 | 齐备（`@see CwtMemberConfigExpandedRecursiveVisitor`） | 缺失 | **2/17**（轻度） | 586 行 17 个方法全无 `// region` 分组；两个 flag 切换测试各自混测 `false`/`true` 正反情形。 |

### 3.2 “一对多”测试方法明细与拆分建议

全包共计 **33 个 `@Test` 方法存在“一对多”问题**（分布于 12 个测试类中），具体明细与拆分方案如下：

1. **`CwtConfigInjectionTest`（1 个）**
   - **`testInjection_appends_and_parentChain`**：同一方法用 6 个 `run` 块混合验证普通追加、空块注入、未匹配无操作、非块跳过、允许重复键追加、顶层块值 `{}` 注入。建议拆分为 `testInjection_appendsToExistingBlock()`、`testInjection_injectsIntoEmptyBlock()`、`testInjection_unmatchedTargetIgnored()`、`testInjection_nonBlockTargetSkipped()`、`testInjection_allowsDuplicateKeys()`、`testInjection_topLevelBlockValueInjected()`。

2. **`CwtConfigResolverServiceTest`（4 个，100% 一对多）**
   - **`testFindConfigsByPathExpression_basic_properties`**：拆分为精确键匹配、通配符 `match_*` 匹配、多层路径 `container/child/grand` 匹配 3 个用例。
   - **`testFindConfigsByPathExpression_basic_values`**：拆分为顶层直接值 `-` 查询与嵌套块内直接值 `values_holder/-` 查询 2 个用例。
   - **`testFindConfigsByPathExpression_boundaries`**：拆分为键匹配忽略大小写、`-` 后接子属性路径解析、未命中返回空列表、空规则路径（`@` 结尾）返回空列表 4 个用例。
   - **`testFindConfigsByPathExpression_invalid_or_not_found`**：拆分为缺少 `@` 分隔符返回 `null`、文件未注册返回 `null`、文件路径大小写精确区分返回 `null` 3 个用例。

3. **`CwtFileConfigTest`（3 个，100% 一对多）**
   - **`testResolve_file_basic` & `testResolve_file_basic_rest` & `testResolve_file_boundaries`**：将“文件元信息与成员映射”、“各标量值类型解析（Int/Float/String/Boolean）”、“块属性及 `valueConfig`/`optionMetadata` 绑定”、“顶层直接值及选项”、“空块行为”及“数字格式边缘（`.5`/`007`/`-3`/`-0.75`）”拆分为对应的独立 `@Test` 方法。

4. **`CwtPropertyConfigTest`（3 个）**
   - **`testKeyValueTypes_and_Separators`**：拆分为带引号键解析、`!=` 两种写法分隔符解析、引号字符串去引号解析 3 个用例。
   - **`testBoundaries_numberFormats`**：拆分为 `empty_block_prop` 空块验证与各类数字字面量格式验证 2 个（或按数字格式各自独立）用例。
   - **`testResolver_create_copy_delegated_forProperty`**：拆分为 `testCreate_blockProperty_normalizesEmptyConfigsAndIsolatedUserData()`、`testCopy_overridesFieldsAndDoesNotCopyUserData()`、`testDelegated_resetsParentAndInheritsUserDataRead()`、`testDelegatedWith_recomputesKeyAndValueExpressions()` 4 个独立方法。

5. **`CwtValueConfigTest`（3 个）**
   - **`testTopLevelValues_and_Options`**：拆分为按值类型（布尔+选项、整数、浮点数、引号串、标识符）或至少“选项注入验证”与“值类型推断验证”独立拆分。
   - **`testBoundaries_values`**：拆分为“数字/空格字符串边界值解析”与“空块值 `{}` 解析” 2 个方法。
   - **`testResolver_create_copy_delegated_forValue`**：与 `CwtPropertyConfigTest` 对称，拆分为 `create`、`copy`、`delegated`、`delegatedWith` 4 个独立方法。

6. **`CwtCardinalityExpressionTest`（2 个）**
   - **`resolveBasicRanges`**：拆分为 `resolveFiniteRange()`（`0..1`）与 `resolveInfiniteMaxRange()`（`0..inf`）。
   - **`resolveLenientRanges`**：拆分为 `resolveLenientMin()`（`~1..10`）、`resolveLenientMax()`（`1..~10`）、`resolveBothLenientWithInf()`（`~1..~inf`）。

7. **`CwtDataExpressionTest`（1 个）**
   - **`testCreate`**：同时测自定义实例创建非缓存语义、空字符串回退 `resolveEmpty()`、以及 `metadataBuilder` 回调赋值。建议拆为 `testCreate_createsUncachedInstance()`、`testCreate_emptyFallsBackToResolveEmpty()`、`testCreate_appliesMetadataBuilder()`。

8. **`CwtTemplateExpressionTest`（1 个）**
   - **`testResolveDynamic_atStart_and_atEnd`**：拆分为 `testResolveDynamic_atStart()`（`value[foo]_b`）与 `testResolveDynamic_atEnd()`（`a_value[foo]`）。

9. **`CwtConfigFileServiceTest`（1 个）**
   - **`getGameTypeFromRepoFile_allRepoDirs_test`**：先无条件验证 `cwt/core` 再 `Assume` 遍历本地 `cwtools-*-config`，建议拆为 `getGameTypeFromRepoFile_coreRepo_test()`（无外部仓库前置依赖）与 `getGameTypeFromRepoFile_specificGameRepos_test()`（`Assume` 门控）。

10. **`CwtConfigExpansionServiceTest`（3 个）**
    - **`testExpandConfigExpression_Basic`**：拆分为 `testExpandConfigExpression_keys()` 与 `testExpandConfigExpression_valuesWithUnionAndAliasAndIgnored()`。
    - **`testExpandUnion_preservesDeclarationOrderAndDuplicates`**：拆分为 `testExpandUnion_preservesDeclarationOrder()` 与 `testExpandUnion_preservesDuplicates()`。
    - **`testExpandExpandable`**：按被展开类型拆分为 `testExpandExpandable_unionValue()`、`testExpandExpandable_aliasKeysField()`、`testExpandExpandable_singleAliasRight()`。

11. **`CwtConfigSelectDslTest`（7 个）**
    - **`byPath_simple`**：拆为 `queryBy_one()` 与 `queryBy_list()`。
    - **`members_properties_values_basic`**：拆为 `members_returnsAllChildren()`、`properties_returnsPropertyChildren()`、`values_returnsValueChildren()`。
    - **`asBlock_and_dashPathSegment`**：拆为 `asBlock_returnsBlockValue()` 与 `queryBy_dashSegment_matchesDirectValueBlock()`。
    - **`ofKey_ignoreCase_and_usePattern`**：拆为 `ofKey_ignoreCase()`、`ofKey_caseSensitive()`、`ofKey_usePattern()`。
    - **`queryBy_usePattern_and_emptyPath`**：拆为 `queryBy_usePattern_matchesWildcard()`、`queryBy_literalMode_doesNotMatchWildcard()`、`queryBy_emptyPath_returnsEmpty()`。
    - **`sequenceOfContainers_queryBy_and_queryBy`**：拆为 `sequenceQueryBy_singlePath()` 与 `sequenceQueryBy_multiplePaths()`。
    - **`ofValue_and_ofValues_valueNormalization`**：拆为 `literalValue_normalization()`、`ofValue_caseSensitivity()`、`ofValues_excludesBlockValues()`。

12. **`CwtMemberConfigVisitorTest` & `CwtMemberConfigExpandedRecursiveVisitorTest`（4 个）**
    - **`CwtMemberConfigVisitorTest.testDispatch_visitProperty_and_visitValue`**：拆分为 `testDispatch_visitProperty()` 与 `testDispatch_visitValue()`。
    - **`CwtMemberConfigVisitorTest.testAcceptChildren_traversesDirectChildrenOnly`**：拆分为 `testAcceptChildren_blockProperty_traversesDirectChildren()` 与 `testAcceptChildren_nonBlockProperty_visitsNothing()`。
    - **`CwtMemberConfigExpandedRecursiveVisitorTest.testForSingleAliasFlag_controlsExpanding`**：拆分为 `testForSingleAliasFalse_skipsExpanding()` 与 `testForSingleAliasTrue_expandsSingleAlias()`。
    - **`CwtMemberConfigExpandedRecursiveVisitorTest.testForAliasFlag_controlsExpanding`**：拆分为 `testForAliasFalse_skipsExpanding()` 与 `testForAliasTrue_expandsAlias()`。

### 3.3 `@see`、`// region` 与稳定性隐患审计结论

- **`@see <TestTarget>` 标注**：24 个测试类全部存在 `@see`，覆盖质量整体较高；仅以下 3 处建议补全精确目标：
  - `CwtConfigInjectionTest`：补充 `@see CwtConfigService`、`@see CwtInjectedConfigProvider`（当前仅指向了两个 post-processor EP）。
  - `CwtConfigSelectDslTest`：补充 `@see CwtConfigSelectScope`、`@see CwtConfigSelectScopeImpl`、`@see selectConfigScope`（当前仅指向 `@DslMarker` 注解）。
  - `CwtDeclarationConfigAttributesEvaluatorTest`：可补充 `@see CwtDeclarationConfigAttributes`。
- **`// region ... // endregion` 分组注释**：
  - 全包 24 个测试类中仅 `CwtTemplateMatchServiceTest`、`CwtDataExpressionTest`、`CwtConfigServiceTest` 3 个做到了完整规范分组；`CwtPropertyConfigTest`、`CwtValueConfigTest`、`CwtConfigExpansionServiceTest` 仅对部分方法做了分组；其余 **18 个测试类完全缺少 `// region` 分组**（包括 586 行 17 用例的 `CwtMemberConfigExpandedRecursiveVisitorTest`、265 行 16 用例的 `CwtConfigSelectDslTest`、255 行的 `CwtConfigManipulationServiceTest` 与 253 行的 `CwtDeclarationConfigAttributesEvaluatorTest`）。
- **静默跳过与测试环境稳定性隐患**：
  - **高风险静默跳过**：`CwtTemplateExpressionTest` 中 11 个测试方法开头使用 `if (!hasEp()) return` 守卫（`CwtDataExpressionSupport.EP_NAME.extensionList.isNotEmpty()`），一旦扩展点注册异常或加载失败，这 11 个测试会直接静默返回并通过（假绿）。同类测试 `CwtDataExpressionTest` 在同等 `BasePlatformTestCase` 下不带该静默回退；建议直接移除 `hasEp()` 静默返回，改为显式断言扩展点非空或依赖平台夹具直接报错。
  - **过重基类可优化空间**：`CwtConfigServiceTest` 中 `// region getNameByConfigType` 区域的 17 个 `@Test` 完全不涉及 PSI 或项目上下文，仅测试纯字符串截取方法，却绑定在 `BasePlatformTestCase` 类中。可考虑将其拆分到纯 JUnit4 测试类（或轻量单元测试组），降低平台夹具启动开销。
  - **`@TestDataPath` 写法不一致**：`CwtConfigResolverServiceTest` 与 `CwtConfigFileServiceTest` 注解为 `@TestDataPath("/testData")`，而仓库其余测试统一写作 `@TestDataPath("\$CONTENT_ROOT/testData")`，建议统一规范。

---

## 四、优先级评估与后续补充建议

### 4.1 按实际风险与测试价值分级

#### 高优先级（核心引擎空白与已定位行为隐患）

1. **补齐 `CwtConfigMatchService` 专项测试（零直接测试 + 存在实际分支异常风险）**
   - 对象：`icu.windea.pls.config.match.CwtConfigMatchService`。
   - 重点覆盖：21 种 `CwtIdMatchableConfig` 在 `processMatchedConfigsById` 中的全部分派（重点覆盖 `CwtAliasConfig` 按 `:` 拆分与常量忽略大小写规则，以及 `CwtLocalisationCommandConfig` 匹配分支异常排查）、`matchesFilePath` 全部优先级组合（`pathPatterns` > `pathFile`/`pathExtension` > `paths` + `pathStrict`、`filePath == null`、全空配置返回 `false`）、`isAliasEntry`/`isSingleAliasEntry`/`getConfigToMatchFilePath`。
   - 推荐形态：平台集成测试（基于 `CwtConfigGroup.create` 与 `CwtFileConfig.resolve`，或轻量 `BasePlatformTestCase`）。

2. **补齐 `CwtOptionMetadataService` 与 `CwtOptionMetadataResolutionScope` 专项测试**
   - 对象：`icu.windea.pls.config.option.CwtOptionMetadataService`、`CwtOptionMetadataBase`、`CwtOptionMetadataResolutionScope`、`CwtOptionConfig`、`CwtOptionValueConfig`。
   - 重点覆盖：全量 20+ `processOptionConfig` 键分支（含 `predicate` 联动 `usePredicateBasedMatch`、`replace_scopes`/`push_scope`、`type_key_filter`、`type_key_regex`、`file_extensions`）、`processOptionValueConfig`（排查 `"inherit"` 选项标志赋值目标）、`CwtConfigThreadContext.skipProcessingOptionMetadata` 跳过机制、`processFinal` 对 `Constant`/`EnumValue` 默认基数 `1..~1` 与初始 `scopeContext` 推导、以及 `CwtOptionConfig`/`CwtOptionValueConfig` 的强缓存复用、嵌套块与畸形跳过。
   - 推荐形态：`CwtOptionMetadataResolutionScope` 与 `CwtOptionMetadataService` 可大量利用 `CwtOptionConfig.create` / `CwtOptionValueConfig.create` 编写纯单测或轻量测试；PSI 解析与嵌套块部分使用 `BasePlatformTestCase`。

3. **补齐 `CwtConfigManipulationService` 合并矩阵与 `CwtConfigInlineService` 专项测试**
   - 对象：`CwtConfigManipulationService`（第 138-337 行）与 `CwtConfigInlineService`。
   - 重点覆盖：`mergeConfigs`（单块递归、单非块、同键属性、类型互斥、列表交集与去重）、`mergeDataExpression` 全类型兼容矩阵（含 `Expandable` 递归守卫）、`mergeValueConfig`、`mergeAndMatchValueConfigs`、`skipMergedConfigs`、`extractSubtypeExpression`/`mergeSubtypeExpression`；`CwtConfigInlineService` 的 `inlineAlias`（`DoubleEqual` 分隔符保留 + 链式单别名内联）、`inlineSingleAlias`、`inlineMacro`、`inlineWithConfig` 4 种 `CwtConfigInlineMode`、`inlineForConfig` 与 `inlineForContextConfig`。
   - 推荐形态：纯逻辑助手部分用纯单测，涉及 `CwtConfigGroup` 展开的部分用 `BasePlatformTestCase`。

4. **补齐 `attributes/` 其余 3 个评估器与 `CwtDeclarationConfigAttributesEvaluator` 遗漏维度**
   - 对象：`CwtExpandableConfigAttributesEvaluator`、`CwtTypeConfigAttributesEvaluator`、`CwtRowConfigAttributesEvaluator`（同时修复或验证空结果比较 `CwtTypeConfigAttributes.EMPTY` 的误判风险）与 `CwtDeclarationConfigAttributesEvaluator`（补充 `involveScopeInferrableDefinitionReference` 与 `involveExternalReference`）。
   - 推荐形态：`CwtTypeConfigAttributesEvaluator` 可轻量/纯单测；其余 3 个采用 `BasePlatformTestCase` + `ChronicleTestScope`。

5. **补齐 `CwtConfigManager`、`CwtConfigKeyManager`、`CwtConfigExpressionManager` 与 `CwtConfigExpressionService.collectLiterals`**
   - 对象：`util/CwtConfigManager`、`util/CwtConfigKeyManager`、`util/CwtConfigExpressionManager`、`configExpression/CwtConfigExpressionService`。
   - 重点覆盖：`getDistinctKey`（`single_alias` 内联与循环守卫 `"..."`）、`getIdentifierKey`（`maxDepth` 与 `CwtOptionMemberConfig` 重载）、`selectFirstPrioritizedConfig`/`selectSinglePrioritizedConfig`/`sortedByPriority`（含 `CwtDataTypes.EnumValue` 动态优先级）、`resolvePlaceholder`（`forceUpperCase` 与无占位符回退）、`extract` 异常、`getEntryName`/`getEntryConfigs`/`getModifierCategories`/`getConfigByLinkPath`/`collectLiterals`。
   - 推荐形态：纯逻辑（`resolvePlaceholder`、`extract`、`sortedByPriority`）用纯单测；其余使用轻量平台测试。

#### 中优先级（规则分组加载、变更监听、复杂委托解析与 Schema）

6. **补齐 `configGroup/` 分组生命周期、文件归属与变更监听测试**
   - 对象：`CwtConfigGroup`、`CwtConfigGroupService`（非 UI 部分）、`CwtConfigFileService`、`CwtConfigFileChangeCollector`、`CwtConfigFileListener`、`CwtConfigGroupPsiTreeChangePreprocessor`。
   - 重点覆盖：`init()` 并发锁与二次刷新（`modificationTracker` 递增 + `clearUserData()`）、`clear()` 退化行为、`getFilePath` 与 `isInternalFile` 3 重载、`VFileEvent` 收集过滤、`afterVfsChange` 与 `treeChanged` 中 `Core` 变更扩散标记所有具体游戏类型分组。

7. **补齐 `config/delegated/` 与 `config/extended/` 复杂解析器及 `CwtConfigSchemaManager` 测试**
   - 对象：`CwtTypeConfig`、`CwtSubtypeConfig`、`CwtTypeImagesConfig`、`CwtLinkConfig`（含 `resolveForLocalisation(linkConfig)` 校验）、`CwtModifierConfig`、`CwtComplexEnumConfig`、`CwtRowConfig`、`CwtMacroConfig`、`CwtDeclarationConfig`、`CwtDatabaseObjectTypeConfig`、`CwtLocaleConfig`、`CwtExtendedParameterConfig`、`CwtExtendedInlineScriptConfig`、`CwtOverrideConfig`、`CwtSchemaConfig` 与 `CwtConfigSchemaManager`。
   - 重点覆盖：各解析器的畸形跳过返回 `null` 分支、`base_type == name` 自引用防护、`from_data`/`from_argument` 缺 `data_source` 校验、`getContextConfigs`（`Single` vs `Multiple`）与 Schema 上下文推导。

8. **补齐 `CwtConfigService` 遗漏服务方法与 `CwtConfigVisitorManager`、`CwtConfigScopeAwareManipulationService`**
   - 重点覆盖：`resolveConfigPath`、`getFilePathPatterns`、`getFilePathPatternsForOverride`、`getWithinBlockKeys`/`isWithinBlockKey`、`getConfigByLinkPath`、`CwtConfigExtensions.kt`（`resolved`/`resolvedOrNull`/`isSamePointer`）；`CwtConfigVisitorManager`（`UnionValue`/`AliasMatchLeft` 与普通 Visitor 路径）；`CwtConfigScopeAwareManipulationService`（`withinTriggerClause` / `withinEffectClause`）。

9. **消除 `CwtTemplateExpressionTest` 静默跳过风险并补全表达式残余边界**
   - 移除 11 处 `if (!hasEp()) return` 假绿守卫；补充 `CwtTemplateExpression` 非标识符符号拆分、`CwtTemplateMatchService.toRegex`、`CwtDataExpression` 后缀与 EU5 多前缀路径剥离、`CwtFilePathResolutionScope.resolvePath`/`resolvePathExtension`、`CwtCardinalityExpression` `min > max` 与 `isRequired()`。

#### 低优先级（轻量解析器、辅助工具与既有测试结构重构）

10. **补齐轻量解析器与辅助枚举方法**
    - 为 `config/delegated/` 中其余 13 个轻量解析器、`config/extended/` 中其余 5 个轻量解析器、`CwtFoldingSettingsConfig`、`CwtPostfixTemplateSettingsConfig`、`CwtConfigApiStatus` 及 `config/_models.kt`/`config/_accessors.kt` 补充参数化边界测试。

11. **既有测试结构规范化重构**
    - 拆分第 3.2 节列出的 33 个“一对多”测试方法，确保测试方法与测试点遵循一对一或多对一原则。
    - 为 21 个缺少或仅局部使用 `// region ... // endregion` 的测试类补齐区域分组；补全 `CwtConfigInjectionTest` 与 `CwtConfigSelectDslTest` 的 `@see` 标注；统一 `@TestDataPath("\$CONTENT_ROOT/testData")` 写法；评估将 `CwtConfigServiceTest.getNameByConfigType` 拆离 `BasePlatformTestCase`。

---

## 五、报告数据来源与方法说明

- **生产代码盘点**：基于对 `src/main/kotlin/icu/windea/pls/config/` 下全部 144 个 `.kt` 源文件的索引检索与核心文件逐一阅读，结合 `src/main/resources/META-INF/chronicle-config.xml` 注册项（`psi.treeChangePreprocessor`、`vfs.asyncListener` 等）核对扩展与服务边界。
- **测试代码盘点**：基于对 `src/test/kotlin/icu/windea/pls/config/` 下全部 24 个 `.kt` 测试文件（共 300 个 `@Test` 方法）的逐方法阅读与结构审计，以及通过 IDE 语义索引检索 `src/test/kotlin/` 下对 `icu.windea.pls.config`、`icu.windea.pls.ep.config`、`features/config` 与具体规则服务/管理器的跨包引用与回归测试（`lang/`、`ep/`、`test/features/`、`test/issues/`、`tools/config/generators/`）。
- **覆盖度与规范判定**：以生产代码的控制流分支、异常处理、缓存/并发语义和契约边界为基准，区分“纯载体/薄胶水”与“含非平凡逻辑组件”进行人工比对，并严格对照 [testing.md](../guidelines/testing.md) 评估既有测试粒度与稳定性。
