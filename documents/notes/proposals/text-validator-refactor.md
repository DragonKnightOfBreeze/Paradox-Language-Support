# `TextValidator` 引入与语义层文本校验重构

> - 模块：后端 > 通用基础设施与语义层
> - 版本：`v3.1.2+`
> - 日期：`2026-12-29`
> - 状态：孵化中
> - 标签：`core` / `lang` / `text` / `validator` / `refactor`

## 概述

本提案记录围绕 `TextValidator` 抽象引入与 Paradox 语义层文本校验体系重构的阶段性预研与分层规划。

`v3.1.1` 在 `icu.windea.pls.lang.text` 中引入了 `ParadoxTextValidator` 与 `ParadoxResolutionTextValidator`，初步收敛了部分重命名与参数解析场景的文本合法性校验。随着适用场景扩大，现有静态门面对象的设计暴露出语义漂移、逻辑重复与职责边界模糊等问题。

本提案遵循 [core-strategy-refactor.md](core-strategy-refactor.md) 确立的策略接口通用范式，并将实施范围划分为**第一层（API 形态重构）**与**第二层（实现细节完善与存量代码迁移）**。当前仅沉淀共识与待决问题，不计划在 `v3.1.2` 实施代码修改，具体落地版本待后续结合排期确定。

## 背景与现状

当前 `icu.windea.pls.lang.text` 下存在两个无状态单例验证器：

- `ParadoxTextValidator`（迁移自旧 `ParadoxNameValidators`，偏向严格级）：检查非空并通过 `String.isIdentifier(extraChars)` 逐字符验证，涵盖 `scriptPropertyName`（`".-"`）、`localisationPropertyName`（`".-"`）、`scriptedVariableName`、`definitionName`（`".-"`）、`localisationName`（`".-'"`）、`parameterName` 与 `localisationParameterName`（`".-'"`），当前主要应用于 5 个 `*RenameInputValidator`、`MarkdownInlineCodeRenameValidator`、重构对话框、语言注入、PSI 改名保护及部分补全与 Markdown 扩展逻辑。
- `ParadoxResolutionTextValidator`（偏向宽松级）：检查 `!text.isNullOrEmpty() && !text.isParameterized()`，仅在 `parameterName(..., forInlineScript = true)` 时额外排除 `"script"`，涵盖 `scriptVariableName`、`definitionName`、`localisationName`、`inlineScriptExpression`、`parameterName` 与 `localisationParameterName`，当前仅用于 `ParadoxParameterSupports`、`ParadoxParameterSupportFactory` 与 `ParadoxLocalisationParameterSupportFactory`。

现有实现暴露出以下主要问题：

- 两套验证器存在命名漂移与高度重复：`ParadoxResolutionTextValidator` 中 6 个方法有 5 个实现完全一致，且 `scriptVariableName` 与 `ParadoxTextValidator.scriptedVariableName` 命名不一致（前者目前无生产调用），两边方法集合亦不对称。
- 严格级与宽松级存在隐蔽的语义倒挂：`StdlibExtensions.kt` 中的 `Char.isIdentifierChar` 底层调用 `StringUtil.isJavaIdentifierPart`，默认放行 `$`。导致诸如 `"$PARAM$"` 或 `"$foo"` 之类的输入在严格级 `ParadoxTextValidator` 中返回 `true`，而在宽松级 `ParadoxResolutionTextValidator` 中反而返回 `false`。
- 大量同类校验仍散落在代码库各处，尚未收口：
  - 逐字符校验：`ParadoxScriptExpressionMatchers.Core.kt`、`ParadoxCsvExpressionMatchers.Core.kt`、`ParadoxDynamicValueManager.kt` 与 `ParadoxEventManager.kt` 等多处直接手写 `isIdentifier(".-")`、`isIdentifier(".-'")`、`isIdentifier(".")` 等魔术字符集，与 `ParadoxTextValidator` 重复维护。
  - 宽松级守卫：全仓存在 200 余处 `isParameterized()` 调用，索引构建（`ParadoxDefinitionIndex`、`ParadoxDefinitionInjectionIndex`、`ParadoxComplexEnumValueIndex`）、内联支持（`ParadoxInlineSupports`）、快速文档（`ParadoxQuickDocTextProviderBase`）及本地化上下文工厂等多处重复编写 `isEmpty() || isParameterized()` 风格的前置判断。
  - 参数感知的逐字符校验：`ParadoxExpressionManager.isParameterAwareIdentifier(extraChars)` 广泛用于 10 余个复杂表达式校验器，其额外字符集（如 `"."`、`".-'"`）与严格级规则存在隐式同源关系。

关于 `icu.windea.pls.core.text` 既有策略接口的重命名与通用范式设计，参见独立提案 [core-strategy-refactor.md](core-strategy-refactor.md)。

## 已基本确定的方向与共识

- 基础设施定位与统一入口：在 `icu.windea.pls.core.text` 中定义纯接口 `TextValidator`（不设嵌套 `Base` 及公开基类）与极简复数入口单例 `object TextValidators`。不另行设立带 `Paradox` 前缀的中间入口，语义层扩展方法直接挂载在 `icu.windea.pls.lang.text` 包内的 `TextValidators` 上，通过包作用域与精确的 `camelCase` 方法名（如 `TextValidators.definitionName(...)`）消歧。
- 反转式扩展 API：在 `icu.windea.pls.core.TextExtensions.kt` 中提供 `text.validate(validator): Boolean`（不加 `By` 后缀）与 `text.validated(validator): String?`（相当于 `takeIf` 封装），不强求 `infix` 形式以保留后续补充参数的弹性。
- 选取机制与底层实现：统一使用小写 `camelCase` 方法式入口，并通过带默认值的可选参数选取目标策略，底层静态分派至预定义单例（零运行时分配）。具体实现默认私有隐藏，按需混用 `private object` 与 `private class` 搭配文件级 `private val` 预定义实例。
- 语义层两级尺度与目标显式区分：宽松级别（检查非空与是否携带参数）与严格级别（检查非空与逐字符合法性）本质上是语义级别的两种尺度，并列归属 `icu.windea.pls.lang.text`。不同领域目标（如 `scriptedVariableName` 与 `definitionName`）必须保持显式区分，即使当前底层校验逻辑完全一致，以便后续独立调整严格程度与规则细节。
- 严格级别默认排除 `$`：严格级别默认不应允许 `$` 字符，除非显式指定 `parameterAware` 语义。
- 按需扩展非语义场景：当前阶段先不急于扩展非语义层的其他模块校验器，但架构上应自然支持后续按需新增（例如针对特定字符串参数或字符串选项的校验）。

## 重构分层规划

本课题拆分为两个相对独立的层次，便于控制单次变更风险并按阶段定案落地。

### 第一层：API 形态重构

- 在 `icu.windea.pls.core.text` 引入 `interface TextValidator`、`object TextValidators`，并在 `TextExtensions.kt` 补充 `validate` 与 `validated` 扩展函数。
- 在 `icu.windea.pls.lang.text` 基于 `TextValidators` 的 `camelCase` 扩展方法与可选参数重塑语义校验入口，消除 `ParadoxTextValidator` 与 `ParadoxResolutionTextValidator` 之间的命名漂移（修正 `scriptVariableName` 与 `scriptedVariableName`）及方法集合不对称。
- 将 `TextValidator` 策略对象作为一等公民接入 5 个 `ParadoxRenameInputValidator` 子类、`MarkdownInlineCodeRenameValidator`、重构对话框及现有 `ParadoxResolutionTextValidator` 调用点，收敛重复分派样板代码。
- 该层次聚焦接口形态迁移与低风险替换，可独立于第二层的行为收紧与大规模存量迁移率先定案落地。

### 第二层：实现细节完善与存量代码迁移

- 落实严格级别默认排除 `$` 的行为收紧，并同步厘清 `Char.isIdentifierChar`、`String.isIdentifier` 与 `ParadoxExpressionManager.isParameterAwareIdentifier` 的底层语义边界及对应单测。
- 明确 `parameterAware` 作为第三种语义尺度的落位方式，与严格级共享底层额外字符集定义。
- 分批迁移散落的存量校验逻辑：
  - 优先收敛 `ParadoxScriptExpressionMatchers.Core`、`ParadoxCsvExpressionMatchers.Core`、`ParadoxDynamicValueManager` 与 `ParadoxEventManager` 等处重复维护的 `isIdentifier(extraChars)` 魔术字符集。
  - 评估索引构建、内联支持、快速文档与补全路径中的 `isEmpty() || isParameterized()` 守卫，确定哪些属于语义实体合法性校验（应切换为宽松级 `TextValidator`），哪些属于纯语法或流程短路判断（保持直接调用 `isParameterized()`）。

## 待进一步探讨的问题

### `TextValidator` 接口契约细节

- 是否声明为 `fun interface TextValidator`，以便同时支持具名私有单例与轻量 lambda 实现。
- 核心方法入参采用 `validate(text: String): Boolean` 还是 `validate(text: String?): Boolean`：前者可避免具体实现反复判空，由扩展方法统一对 `null` 返回 `false`，而后者允许个别策略自定义 `null` 语义。
- 是否需要 `and` / `or` 等组合能力与通用内置策略（如 `notEmpty`、`identifier`），同时确保索引构建与表达式匹配等热路径上不引入多余的临时对象分配。

### 语义尺度在统一入口下的参数表达与互斥约束

- 在统一使用 `TextValidators` 作为入口的前提下，需进一步敲定严格级、宽松级与 `parameterAware` 三种尺度的具体方法签名形式（例如通过可选参数选取还是对称方法名区分）。
- 需特别规避互斥布尔开关同时生效的非法组合：例如宽松级要求 `!isParameterized()`，而 `parameterAware` 允许参数，两者互斥，不宜在同一函数上同时暴露两个可并立为 `true` 的布尔参数，必要时应拆分为独立模式枚举或仅在同一尺度内挂载正交开关（如 `forInlineScript: Boolean = false`）。

### `$` 字符与 `isIdentifier` 的收敛边界

- 需评估是在 `StdlibExtensions.kt` 的 `Char.isIdentifierChar` / `String.isIdentifier` 源头收紧对 `$` 的放行（仅在确需 `$` 的调用点显式传入 `extraChars`），还是保留 `StdlibExtensions` 既有行为并仅在 `TextValidator` 层隔离 `$`。
- 需同步核查 `ParadoxExpressionManager.isParameterAwareIdentifier` 因 `isIdentifierChar` 放行 `$` 而带来的孤立 `"$"` 与未闭合参数放行行为，以及严格级字符校验对非 ASCII Unicode 字母的预期策略（`isJavaIdentifierPart` vs ASCII 单词字符）。

## 关联代码与参考

- `src/main/kotlin/icu/windea/pls/lang/text/ParadoxTextValidator.kt`
- `src/main/kotlin/icu/windea/pls/lang/text/ParadoxResolutionTextValidator.kt`
- `src/main/kotlin/icu/windea/pls/lang/refactoring/rename/validators/ParadoxRenameInputValidator.kt`
- `src/main/kotlin/icu/windea/pls/lang/util/ParadoxExpressionManager.kt`
- `src/main/kotlin/icu/windea/pls/core/TextExtensions.kt`
- `src/main/kotlin/icu/windea/pls/core/StdlibExtensions.kt`
- [core-strategy-refactor.md](core-strategy-refactor.md)
- [roadmap/v3.1.2.md](../roadmap/v3.1.2.md)

## 修订记录

- `2026-12-28`：创建提案，记录 `TextValidator` 引入与 `core.text` 策略体系重构的阶段性预研。
- `2026-12-29`：将通用策略范式与 `core.text` / `core.optimizer` 重构拆分至 [core-strategy-refactor.md](core-strategy-refactor.md)，本提案聚焦 `TextValidator` 并按 API 形态重构与实现细节完善/存量迁移两层重组，同时更新 `validate` / `validated` 扩展 API 与统一 `TextValidators` 方法式入口定论。
