# 命名规范

> 本文档拆自 [开发规范](../guidelines.md)，作为代码、文件、测试、文档与领域命名约定的活规范。
>
> 关于领域术语与中英译名，参见 [术语概览与翻译约定](../../design/terminology-overview.md) 与 [领域名词与术语表](../../design/terminology.md)。关于文档排版、注释与提交写作约定，参见 [writing.md](writing.md)。

## 核心原则

高频通用命名原则见 [开发规范](../guidelines.md#命名)。涉及领域概念与用户可见文案时，需同时遵循 [术语概览与翻译约定](../../design/terminology-overview.md)（例如英文语境下 CWT 规则统一称 `config` 而非 `rule`，本地化统一使用英式拼写 `localisation`）。

## 文件与符号

| 类别 | 约定 | 示例 |
| :--- | :--- | :--- |
| 单类 / 单对象文件 | `PascalCase` | `ParadoxDefinitionManager.kt` |
| 包级辅助文件 | `_types.kt`、`_accessors.kt`、`_models.kt`、`_extensions.kt`、`_reflectionAccessors.kt`、`_buildExtensions.kt` | `_extensions.kt`、`_models.kt` |
| 类级辅助文件 | `SomeExtensions.kt`、`SomeAccessors.kt` | `ParadoxScriptPsiExtensions.kt`、`CwtPsiExtensions.kt` |
| 预设集合文件 | `*Presets.kt`、`*Presets.<Scope>.kt`（替代旧 `*Impls.kt`） | `AiProviderPresets.kt`、`ParadoxDefinitionDataPresets.Stellaris.kt` |
| EP 分组实现文件 | `SomeProviders.kt`、`SomeProviders.<Category>.kt` | `ParadoxHintTextProviders.kt`、`ParadoxRootMetadataProviders.Game.kt` |
| 类名 | `PascalCase`，按需加领域前缀（`Cwt`、`CwtConfig`、`Paradox`） | `ParadoxDefinitionInfo`、`CwtTypeConfig` |
| 抽象类后缀 | `Base` | `ParadoxMergedIndexSupportBase` |
| Action / Intention / Inspection | 动词或形容词开头，通用类默认不加领域前缀；插件或子系统限定类允许使用前缀 | `CopyDefinitionNameIntention`、`GoToPathActionBase`、`MissingParameterInspection`、`ParadoxShowDiffAction`、`ChronicleTigerLintInspection` |
| 函数与变量 | `camelCase` | `getInfo`、`resolveInfo` |
| 常量 | `UPPER_SNAKE_CASE` | `EMPTY_OBJECT` |
| 工厂方法 | `PascalCase()` | `SomeFactoryMethod()` |
| 枚举值 | `PascalCase` 或 `UPPER_SNAKE_CASE`（无严格限定） | `Stellaris`、`GAME_TYPE` |

## 特定用途命名

### 接口

- `*Aware`：表示可感知某一领域模型。
- `*Resolver`：用于在语义级别解析特定领域模型（规则、表达式等）。
- `*Scope`：用于限定作用域并提供仅适用于特定组件的工具方法（包括扩展方法）。

### 数据类

- `*Options`：表示选项，通常不可变，可能提供默认值。
- `*Settings`：表示设置，通常可变。
- `*Attributes`：表示综合属性或继承属性（synthesized / inherited attribute），通常不可变。
- `*Context`：表示上下文对象，通常不可变。

### EP 实现类

建议格式为 `[Domain][Layer][ImplementationType][Role]`，始终保持“领域优先”以确保自然分组：

- `[Domain]`：领域前缀，如 `Cwt`、`Paradox`、`Stellaris`。
- `[Layer]`：分层限定，如 `Base`、`Core`、`Default`。
- `[ImplementationType]`：具体的实现类型，暗示实现逻辑。
- `[Role]`：角色名，即 EP 接口名的核心部分，如 `ExpressionSupport`。

常见分层词与前后缀语义如下：

- `Default`：默认实现，适用于唯一默认场景，或比后续实现更一般的场景。
- `Basic`：用于表达对应 CWT “基本数据类型 / basic data types”的分组实现（如 `ParadoxBasicScriptExpressionSupport`、`ParadoxBasicCsvExpressionSupport`、`ParadoxBasicScriptExpressionMatcher`、`ParadoxBasicCsvExpressionMatcher`）。
- `Base`：兼具两种模式。作为前缀分层词（`ParadoxBase*`）用于内置基础实现（如 `ParadoxBaseOverrideStrategyProvider`、`ParadoxBaseDefinitionScopeContextProvider`）；作为后缀（`*Base`）用于抽象基类（如 `ParadoxMergedIndexSupportBase`、`GoToPathActionBase`）。
- `Core`：核心实现，同样内置，但相比基础实现更为高级。

关于 `Service`、`Manager` 与 `Util` / `Factory` / `Builder` 的分层职责，参见 [开发规范](../guidelines.md#备注)。

## 命名选型

### `calculate` vs `evaluate`

- 评估内联数学表达式（inlineMathExpression）时使用 `evaluate`，因为涉及参数解析与上下文。
- 评估触发器（trigger）时使用 `evaluate`，因为需要将动态游戏数据加入上下文。

### `call` vs `invoke`

两者核心含义相同，均指执行一段代码（如函数或方法），但侧重不同：

- `call` 偏向基础、直接的静态调用或普通函数执行，适用于 `scripted_trigger`、`scripted_effect`、`script_value`、`inline_script`。
- `invoke` 偏向间接、动态或特殊执行（如反射、委托、回调、跨线程调度），适用于 `event`（亦可使用 `trigger` / `fire`）。

## 其他载体命名

- 语法文件：`.flex` 规则名使用 `snake_case`，`.bnf` 宏名使用 `PascalCase`，参见 [开发规范](../guidelines.md#代码格式)。
- 测试与基准测试：测试数据推荐使用 `snake_case` 与 `.test.<ext>`，回归测试使用 `Issue<N>Test`，打印辅助测试使用 `*PrintTest`，JMH 基准类使用 `*Benchmark`，基准行为校验测试使用 `*BenchmarkTest`，分别参见 [测试指南](testing.md) 与 [基准测试指南](benchmarking.md)。
- 文档路径与文件名：参考文档与维护者文档路径及文件名统一使用小写 `kebab-case` 英文命名，参见 [写作指南](writing.md) 与 [维护者文档说明](../../README_zh.md)。
- 文字报告与附件现状惯例：专题文字报告通常采用 `report-<topic>-v<version>.md`，`documents/notes/.assets/` 下按时间命名的附件通常采用 `YYYYMMDD-HHMM.txt`（均为现状惯例，而非硬性约束）。
