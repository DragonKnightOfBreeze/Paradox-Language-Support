# `TextValidator` 引入与 `core.text` 策略体系重构

> - 模块：后端 > 通用基础设施与语义层
> - 版本：v3.1.2+
> - 日期：2026-12-28
> - 状态：孵化中
> - 标签：`core` / `text` / `validator` / `refactor`

## 概述

本提案记录围绕 `TextValidator` 抽象引入与 `icu.windea.pls.core.text` 策略体系重构的阶段性预研与探讨结论。

`v3.1.1` 在 `icu.windea.pls.lang.text` 中引入了 `ParadoxTextValidator` 与 `ParadoxResolutionTextValidator`，初步收敛了部分重命名与参数解析场景的文本合法性校验。随着适用场景扩大，现有静态门面对象的设计暴露出语义漂移、逻辑重复与职责边界模糊等问题；同时，将 `TextValidator` 下沉至 `icu.windea.pls.core.text` 时，也有必要连带审视该包中既有的 `QuotePattern`、`EscapePattern`、`ColorPattern` 与 `TextPattern` 的命名、设计模式与功能边界。

本课题涉及跨模块抽象设计与存量调用面评估，暂不在 `v3.1.2` 直接定案或实施代码修改，先以本提案沉淀共识与待决问题，后续继续迭代收敛。

## 背景与现状

### 现有校验器与散落的校验逻辑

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

### `icu.windea.pls.core.text` 现有策略类盘点

当前 `icu.windea.pls.core.text` 包含四套名称均带 `Pattern` 后缀的抽象，各自的实际定位并不统一：

| 抽象 | 实际定位 | 是否携带元数据 | 现状特征 |
| :--- | :--- | :--- | :--- |
| `TextPattern<R>` | 结构化文本匹配与提取模式（配 `TextPatternResult` / `Provider` / `Builder`） | 是（字面量、前后缀、分隔符、优先级） | 实现带参数，天然适合 `data class`，兼具匹配与提取职能，不适合归入 `core.match` |
| `QuotePattern` | 引号断言与增删策略（配 `QuotePatterns` 与 `TextExtensions.kt`） | 是（`quoteChar`、`lenient`） | 通过 `PsiQuoteAwareElement.quotePattern` 渗透至四门语言生成 PSI，已形成跨模块挂载范式 |
| `EscapePattern` | 纯转义与反转义策略（配 `EscapePatterns` 与 `TextExtensions.kt`） | 否（`Base` 为空抽象类） | 逻辑包含上下文相关的特殊处理，难以抽象为纯静态映射表 |
| `ColorPattern<T>` | 颜色格式校验（`isAvailable` vs `isValid`）与 `Color` 双向转换（配 `ColorPatterns`） | 是（`name`） | 兼具格式标识、两级合法性校验与编解码职能 |

横向对照 `icu.windea.pls.core` 中的其他能力组件（如 `DateMatcher`、`SimilarityMatcher`、`MathExpressionEvaluator`、`Optimizer`、`Accessor`、`HtmlBuilder`），纯行为策略普遍采用 `-er` / `-or` 角色名词。早先引入 `QuotePattern`、`EscapePattern`、`ColorPattern` 时，出于与 `TextPattern` 对齐及“策略模型”设想沿用了 `Pattern` 后缀；但随着演进，后三者已更偏向行为策略而非匹配模式，元数据本身往往次要甚至缺失，`Pattern` 命名逐渐显得别扭。

## 已基本确定的方向与共识

- **`TextValidator` 的命名与基础设施定位**：采用 `TextValidator` 作为策略接口命名（不采用 `TextValidatorPattern` 或 `TextValidationPattern` 等冗余形态），放置于 `icu.windea.pls.core.text` 作为通用基础设施。当前阶段先不急于扩展非语义层的其他模块校验器，但架构上应自然支持后续按需新增（例如针对特定字符串参数或字符串选项的校验）。
- **语义层两级尺度的并列分层**：宽松级别（检查非空与是否携带参数）与严格级别（检查非空与逐字符合法性）本质上是语义级别的两种尺度，应并列放置于 `icu.windea.pls.lang.text` 中，沿用类似 `QuotePattern` 的跨模块分层方式。
- **语义目标的显式区分**：在语义层中，不同领域目标（如 `scriptedVariableName` 与 `definitionName`）必须保持显式区分，即使当前底层校验逻辑完全一致，以便后续按具体语义独立调整严格程度与规则细节。
- **严格级别默认排除 `$`**：严格级别默认不应允许 `$` 字符，除非显式声明为 `parameterAware` 场景。
- **`core.text` 命名排除项与 `TextPattern` 定位**：
  - `TextPattern` 与 `Regex` / `Pattern` 同源，承担带参数的匹配与提取职责，其命名与在 `core.text` 中的位置均保持合理。
  - 对于其余偏向行为策略的抽象，`Pattern` 语义不够贴切；同时排除 `Type`（偏向枚举）、`Strategy`（过长且不便拼写）与 `Policy`（项目已在 `icu.windea.pls.model.policies` 中约定该词专指用户可配置策略）。

## 待进一步探讨的问题

### `TextValidator` 接口契约与扩展 API

- **接口签名与空值语义**：
  - 是否定义为 `fun interface TextValidator`，以便同时支持具名单例对象与轻量 lambda 实现。
  - 核心方法入参采用 `validate(text: String): Boolean` 还是 `validate(text: String?): Boolean`：前者可避免具体实现反复判空，由扩展方法统一对 `null` 返回 `false`；后者允许个别策略自定义 `null` 语义。
- **扩展方法命名与返回类型**：
  - 基本形态已考虑 `validator.validate(text)`、`text.validateBy(validator)` 与 `text.validated(validator): Boolean`。
  - 需进一步权衡 `validated(validator): Boolean` 的语义清晰度：在 Kotlin 惯例中过去分词易被误解为返回变换后的值，需对比 `isValid(validator)` / `validateBy(validator)` 返回 `Boolean`、以及是否需要 `validatedOrNull(validator): String?` 等衍生扩展。
- **组合能力与性能边界**：是否需要 `and` / `or` 等组合运算与内置通用策略（如 `NotEmpty`、`Identifier`），同时确保索引构建与表达式匹配等热路径上不引入多余的临时对象分配。

### `lang.text` 的策略组织方式与 `parameterAware` 边界

- **策略容器与调用风格对比**：
  - 方案 A（扩展属性挂载）：在 `core.text` 定义 `TextValidators` 容器对象，在 `lang.text` 挂载 `TextValidators.Paradox` 与 `TextValidators.ParadoxResolution`（或对应分组），风格最贴近 `QuotePatterns` / `EscapePatterns`，但调用链相对较长。
  - 方案 B（独立顶层容器）：在 `lang.text` 中提供 `ParadoxTextValidators` 与 `ParadoxResolutionTextValidators`（或 `ParadoxTextValidators.Strict` / `Lenient`），调用更简短，便于直接作为值注入 `ParadoxRenameInputValidator` 基类以消除子类样板代码。
  - 方案 C（按目标实体聚合多级策略）：以目标实体为主轴（例如同一目标对象同时暴露严格级与宽松级策略），从结构上杜绝 `scriptedVariableName` 与 `scriptVariableName` 这类跨级命名漂移。
- **特例参数建模**：现有 `ParadoxResolutionTextValidator.parameterName(text, forInlineScript = true)` 额外排除 `"script"`，转为策略对象后需决定是拆分为独立策略（如 `InlineScriptParameterName`），还是采用工厂/带参构造。
- **第三种尺度（`parameterAware`）的归属**：复杂表达式校验器广泛使用的 `isParameterAwareIdentifier(extraChars)` 与严格级校验共享同一套 `extraChars`，需讨论是否将其作为第三种语义尺度纳入 `TextValidator` 体系，或是通过共享底层字符集定义保持独立。

### `$` 字符与 `isIdentifier` 的收敛边界

- 需要评估是在 `StdlibExtensions.kt` 的 `Char.isIdentifierChar` / `String.isIdentifier` 源头收紧对 `$` 的放行（仅在确需 `$` 的调用点显式传入 `extraChars`），还是保留 `StdlibExtensions` 既有行为并仅在 `TextValidator` 层隔离 `$`。
- 需同步核查 `ParadoxExpressionManager.isParameterAwareIdentifier` 因 `isIdentifierChar` 放行 `$` 而带来的孤立 `"$"` 与未闭合参数放行行为，以及严格级字符校验对非 ASCII Unicode 字母的预期策略（`isJavaIdentifierPart` vs ASCII 单词字符）。

### `core.text` 既有 `*Pattern` 类的命名与改造取舍

结合 `core` 层的 `-er` / `-or` 角色命名惯例，后续需逐一评估是否重命名以及改造时机：

- `EscapePattern` → 候选 `TextEscaper` / `Escaper`（全仓约 22 处引用且不涉及生成代码，改造成本最低）。
- `ColorPattern` → 候选 `ColorFormat` / `ColorCodec`（更贴合 `hex` / `rgb` / `hsv` / `hsv360` 的格式标识、校验与双向转换定位）。
- `QuotePattern` → 候选 `TextQuoter` / `Quoter`（需避开平台已占用的 `QuoteHandler`；因涉及 `PsiQuoteAwareElement` 与四门语言 `src/main/gen/` 下的生成 PSI 及设计文档，改动面较大，需审慎权衡收益与时机）。

### 存量调用点的推广优先级

在抽象定型后，还需排定分阶段推广范围，避免一次性铺开过大改动面：

- 优先收敛 `ParadoxScriptExpressionMatchers.Core`、`ParadoxCsvExpressionMatchers.Core` 与 `ParadoxDynamicValueManager` 等处重复维护的 `isIdentifier(extraChars)` 魔术字符集。
- 利用 `TextValidator` 策略对象简化 5 个 `ParadoxRenameInputValidator` 子类与 `MarkdownInlineCodeRenameValidator` 的分派样板。
- 评估索引构建、内联支持、快速文档与补全路径中的 `isEmpty() || isParameterized()` 守卫，确定哪些适合切换为宽松级 `TextValidator`，哪些属于纯语法判断应保持直接调用 `isParameterized()`。

## 关联代码与参考

- `src/main/kotlin/icu/windea/pls/lang/text/ParadoxTextValidator.kt`
- `src/main/kotlin/icu/windea/pls/lang/text/ParadoxResolutionTextValidator.kt`
- `src/main/kotlin/icu/windea/pls/core/TextExtensions.kt`
- `src/main/kotlin/icu/windea/pls/core/StdlibExtensions.kt`
- `src/main/kotlin/icu/windea/pls/core/text/TextPattern.kt`
- `src/main/kotlin/icu/windea/pls/core/text/QuotePattern.kt`
- `src/main/kotlin/icu/windea/pls/core/text/EscapePattern.kt`
- `src/main/kotlin/icu/windea/pls/core/text/ColorPattern.kt`
- [adr/quote-pattern.md](../adr/quote-pattern.md)
- [adr/escape-pattern.md](../adr/escape-pattern.md)
- [adr/color-pattern.md](../adr/color-pattern.md)
- [roadmap/v3.1.2.md](../roadmap/v3.1.2.md)
