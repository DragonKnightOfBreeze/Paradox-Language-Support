# `core` 策略接口体系设计规范与重构

> - 模块：后端 > 核心基础设施
> - 版本：`v3.1.2+`
> - 日期：`2026-12-29`
> - 状态：孵化中
> - 标签：`core` / `strategy` / `text` / `optimizer` / `refactor`

## 概述

本提案自 [text-validator-refactor.md](text-validator-refactor.md) 拆分独立，聚焦 `icu.windea.pls.core`（当前主要涉及 `core.text` 与 `core.optimizer`）中各类策略接口的设计范式、命名体系与既有实现重构候选。

本提案当前仅沉淀架构共识与待决评估，不计划在 `v3.1.2` 实施代码修改，具体落地版本与分阶段节奏待后续结合排期确定。

## 概念边界：EP、组件与策略

结合 [ep-vs-component.md](ep-vs-component.md)，代码库中的三类抽象保持明确的功能与控制流边界，不以“策略组件”混称：

- 扩展点（EP）：面向开放扩展，隐藏具体实现，由平台注册表隐式路由与编排。
- 组件（Component）：需要显式注册并由上层管理器编排或组合，常接收不可变 `Options` 并根据配置区分可用性与合法性（如外部工具提供者、评估器、渲染器、AI 上下文提供者）。
- 策略（Strategy）：调用方总是明确选择一个（直达预定义单例或按需构造的实例），不需要注册表与编排，也不涉及基于环境配置探测可用性（如 `core.text` 与 `core.optimizer` 下的各类策略接口）。

## 背景与现状

### `icu.windea.pls.core.text` 既有策略盘点

当前 `icu.windea.pls.core.text` 包含四套名称均带 `Pattern` 后缀的抽象，各自的实际定位并不统一：

| 抽象 | 实际定位 | 是否携带元数据 | 现状特征 |
| :--- | :--- | :--- | :--- |
| `TextPattern<R>` | 结构化文本匹配与提取模式（配 `TextPatternResult` / `Provider` / `Builder`） | 是（字面量、前后缀、分隔符、优先级） | 实现带参数，天然适合 `data class`，兼具匹配与提取职能，不适合归入 `core.match` |
| `QuotePattern` | 引号断言与增删策略（配 `QuotePatterns` 与 `TextExtensions.kt`） | 是（`quoteChar`、`lenient`） | 通过 `PsiQuoteAwareElement.quotePattern` 渗透至四门语言生成 PSI，已形成跨模块扩展范式 |
| `EscapePattern` | 纯转义与反转义策略（配 `EscapePatterns` 与 `TextExtensions.kt`） | 否（`Base` 为空抽象类） | 逻辑包含上下文相关的特殊处理，难以抽象为纯静态映射表 |
| `ColorPattern<T>` | 颜色格式校验（`isAvailable` vs `isValid`）与 `Color` 双向转换（配 `ColorPatterns`） | 是（`name`） | 兼具格式标识、两级合法性校验与编解码职能 |

横向对照 `icu.windea.pls.core` 中的其他能力接口（如 `DateMatcher`、`SimilarityMatcher`、`MathExpressionEvaluator`、`Optimizer`、`Accessor`、`HtmlBuilder`），纯行为策略普遍采用 `-er` / `-or` 角色名词。早先引入 `QuotePattern`、`EscapePattern`、`ColorPattern` 时，出于与 `TextPattern` 对齐及“策略模型”设想沿用了 `Pattern` 后缀，但实际演进中后三者更偏向行为策略而非匹配模式，元数据本身往往次要甚至缺失，`Pattern` 命名显得不够贴切。

同时，以下常见替代后缀均已排除：

- `Type`：偏向枚举。
- `Strategy`：偏长且不便拼写。
- `Policy`：项目已在 `icu.windea.pls.model.policies` 中约定该词专指用户可配置策略。

### `icu.windea.pls.core.optimizer` 现状

当前 `icu.windea.pls.core.optimizer` 通过 `OptimizerFactory` 同时承载两类职责：动态创建匿名实例的 `create(...)`，以及在 `Optimizers.kt` 中以扩展方法形式暴露预定义单例的 `forString()`、`forList<E>()` 等入口。由于这些常用入口返回的均是预先提供的单例对象而非新创建实例，`Factory` 命名存在明显语义失真；但采用复数入口配合方法式选取的思路本身具备很强的普适性。

## 已确立的策略接口设计范式

### 接口与基类分离

- 策略接口保持纯粹，不在接口内部嵌套 `Base` 抽象类（避免如 `EscapePattern.Base` 留下无意义的空基类）。
- 仅当策略确需跨模块被多处继承以复用模板逻辑时，按 [命名规范](../guidelines/naming.md) 独立提供顶层 `abstract class XxxBase`（如引号策略的模板基类），不需要跨模块继承的策略不提供公开基类。

### 统一复数入口与方法式选取

- 每类策略在 `core` 下仅提供一个极简的复数名词单例作为统一入口（如 `object TextValidators`、`object TextQuoters`、`object TextEscapers`、`object ColorFormats`、`object Optimizers`），入口单例自身通常无需声明任何成员属性或方法。
- 摒弃 `Factory`（并不创建新对象）与 `Registry`（无需显式注册与编排）。
- 统一使用小写 `camelCase` 扩展方法作为选取入口，取代属性式 `PascalCase`：
  - 统一兼容泛型参数（如 `Optimizers.forList<E>()`）与可选默认参数（静态分派至预定义单例，零运行时分配），相比链式选择器更简洁且参数空间更严格。
  - 不另行引入带 `Paradox` 前缀的跨模块中间入口（避免跨语言非语义入口在 `base` 与 `lang` 模块之间的归属困境），而是依靠“模块包作用域 + 精确方法名”两层机制消歧。
  - 扩展方法名自身不出现 `paradox` 前缀，同时避开过泛的裸名词（例如使用 `TextQuoters.scriptFile()`、`TextQuoters.csvFile()`、`TextValidators.definitionName()`，而非容易产生歧义的 `script()`、`csv()`、`definition()`）。

### 反转式扩展 API 约定

- 在对应 `*Extensions.kt` 中为目标值提供直观的反转式调用入口（数据在前、策略在后）。
- 执行断言或转换时直接复用核心动词原形，不额外拼接 `By` 后缀，例如 `text.validate(validator): Boolean`、`text.quote(quoter): String`、`text.escape(escaper): String`。
- 使用过去分词返回经处理或筛选后的值本身，例如 `text.validated(validator): String?`（相当于 `takeIf` 封装）与 `value.optimized(optimizer): R`。
- 不强求 `infix` 形式：除接收者与策略本身外，部分操作在演进中可能需要携带额外参数，而 Kotlin 的 `infix` 函数仅允许单个无默认值参数。

### 底层实现组织与公开性分层

- 底层实现优先流向预定义单例对象，可根据结构差异混用 `private object`（适合特例或持有独立缓存状态的实现）与 `private class` 搭配文件级 `private val` 预定义实例（适合共享逻辑、仅构造参数不同的同构实现），并在同文件内通过 `region ... endregion` 折叠收纳。
- 不同策略接口的实现公开性按实际使用需求区分，不做一刀切私有化：
  - 默认私有：适用于纯行为策略，调用方既不需要继承扩展，也不需要做 `is` 类型窄化或访问子类特有成员（如 `TextValidator`、`Optimizer`、各语言的引号与转义具体实现）。
  - 按需公开基类：跨模块需要继承复用模板逻辑时，公开顶层 `XxxBase`。
  - 按需公开具体实现或子接口：调用方需要基于子类型做分支处理或依赖精确泛型（如颜色格式的 `Inline` / `Block` 与具体格式），或外部需要按运行时参数直接构造实例（如 `DefaultDateMatcher`）时，保持公开。
  - 当多文件确需共享同一批内部预置实例时，可按仓内 `*Presets` 惯例提供模块内可见的预置集合载体，避免与对外复数入口重名。

## 既有策略的重命名与重构候选

- `EscapePattern` → 候选 `TextEscaper`（入口 `TextEscapers`，如 `default()`、`htmlLineBreak()`、`localisationFile()` 或 `localisationText()`）：移除空的 `EscapePattern.Base`，全仓仅约 22 处引用且不涉及生成代码，改造成本最低。
- `ColorPattern` → 候选 `ColorFormat`（或 `ColorCodec`，入口 `ColorFormats`，如 `hex()`、`rgb()`、`hsv()`、`hsv360()`、`byName(...)`）：更贴合颜色格式标识、两级校验与双向转换定位，同时保留 `Inline` / `Block` 子类型区分。
- `QuotePattern` → 候选 `TextQuoter`（入口 `TextQuoters`，如 `default()`、`commandLine()`、`cwtFile()`、`scriptFile()`、`localisationFile()`、`csvFile()`、`literalNode()`）：避开平台已占用的 `QuoteHandler`，并将模板基类独立为顶层 `TextQuoterBase`。由于已通过 `PsiQuoteAwareElement` 渗透至四门语言 `src/main/gen/` 下生成 PSI 与历史 ADR，改动面较大，需审慎权衡收益与实施时机。
- `TextPattern` → 保持不变：与 `Regex` / `Pattern` 同源，承担带参数的 `data class` 匹配与提取职责，继续保留在 `core.text`。
- `OptimizerFactory` → 候选 `Optimizers`（`Optimizer` 接口名保持不变）：消除“返回预定义单例却称 `Factory`”的语义失真，保留 `forString()`、`forList<E>()` 等面向基础类型名的清晰方法名。

## 待进一步探讨的问题

- 精确方法名细节敲定：包括 `TextEscapers` 的本地化入口命名（`localisationFile()` vs `localisationText()`）、`TextQuoters` 的 CWT 入口命名（`cwtFile()` vs `cwt()`），以及 `ColorFormats` 下具体格式与 `byName(...)` 的接口形态。
- `OptimizerFactory.create(...)` 与 `get(...)` / `getTyped(...)` 的归宿：评估动态构造匿名优化器的 `create(...)` 迁入 `Optimizer` 伴生对象还是保留在 `Optimizers` 中，以及旧 `OptimizerFactory` 的平滑替换方式。
- 既有策略重构的实施优先级与拆分节奏：评估是否优先落地改动面小的 `OptimizerFactory` 与 `EscapePattern`，将涉及生成 PSI 的 `QuotePattern` 独立评估并延后处理。

## 关联代码与参考

- `src/main/kotlin/icu/windea/pls/core/TextExtensions.kt`
- `src/main/kotlin/icu/windea/pls/core/OptimizerExtensions.kt`
- `src/main/kotlin/icu/windea/pls/core/text/TextPattern.kt`
- `src/main/kotlin/icu/windea/pls/core/text/QuotePattern.kt`
- `src/main/kotlin/icu/windea/pls/core/text/QuotePatterns.kt`
- `src/main/kotlin/icu/windea/pls/core/text/EscapePattern.kt`
- `src/main/kotlin/icu/windea/pls/core/text/EscapePatterns.kt`
- `src/main/kotlin/icu/windea/pls/core/text/ColorPattern.kt`
- `src/main/kotlin/icu/windea/pls/core/text/ColorPatterns.kt`
- `src/main/kotlin/icu/windea/pls/core/optimizer/Optimizer.kt`
- `src/main/kotlin/icu/windea/pls/core/optimizer/OptimizerFactory.kt`
- `src/main/kotlin/icu/windea/pls/core/optimizer/Optimizers.kt`
- [text-validator-refactor.md](text-validator-refactor.md)
- [ep-vs-component.md](ep-vs-component.md)
- [adr/quote-pattern.md](../adr/quote-pattern.md)
- [adr/escape-pattern.md](../adr/escape-pattern.md)
- [adr/color-pattern.md](../adr/color-pattern.md)
- [roadmap/v3.1.2.md](../roadmap/v3.1.2.md)

## 修订记录

- `2026-12-29`：自 [text-validator-refactor.md](text-validator-refactor.md) 拆分独立提案，明确 EP、组件与策略边界，沉淀策略接口统一范式并登记 `core.text` 与 `core.optimizer` 重构候选。
