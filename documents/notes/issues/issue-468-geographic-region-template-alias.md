# Issue #468 / #430：地理区域模板别名在 `should_be_involved` 中无法匹配

## 背景

- [#468](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/468)：Victoria 3 的 `should_be_involved = { any_state_in_owens_valley = { ... } }` 报错 `Cannot resolve data source 'any_state_in_owens_valley' (expect matching: <script_value>, <static_value>)`。
- [#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430)：用户反馈 `geographic_region_short_key` 与地理区域本身均能被识别，但 `any_state_in_<geographic_region_short_key>` 迭代器仍然报错。

## 症状与定位

- 报错来自 `IncorrectValueFieldExpressionInspection` 与 `ParadoxDataSourceNode`，说明属性键最终回退到了 `scope_links.cwt` 中的 `alias[trigger:value_field]`。
- 在 `Issue430Test` 中同时启用 `UnresolvedExpressionInspection` 与 `IncorrectValueFieldExpressionInspection` 后，`is_shown_when_inactive` 与 `should_be_involved` 都会复现同样的报错。
- 调试 `ParadoxConfigExpansionService.expandAndMatchAlias` 可见：`any_state_in_<geographic_region_short_key>` 位于 `aliasModel.expandedForNonConst["trigger"]`，但它的匹配结果为 `NotMatch`，最终只有 `value_field` 产生 `LenientWildcardMatch`。
- 进一步验证模板表达式本身可以成功解析：`greek_heartlands` 已被索引为 `geographic_region_short_key` 定义，模板片段与输入文本也匹配。

## 根因

- 提交 `3f82ea5426`（模板表达式与模式匹配重构）将 `ParadoxScriptExpressionMatchers.Core.ForTemplate` 改为依赖非空的 `config` 来取得模板字符串，并新增 `if (config == null) return ParadoxMatchResult.NotMatch`。
- 但别名展开 (`ParadoxConfigExpansionService.expandAndMatchAliasWith`) 在匹配非恒定别名键时传入的 `config` 为 `null`，此时只有 `configExpression`（即别名的子名表达式）可用。
- 因此所有形如 `alias[x:any_<y>]` 的模板别名都无法匹配，属性键退化为通用 `value_field`，进而被 `IncorrectValueFieldExpressionInspection` 误报。
- 这是插件匹配逻辑的回归，不是 `cwt/cwtools-vic3-config` 的规则缺失；上游 `geographic_regions.cwt` 与 `lists.cwt` 已无新增改动。

## 修复

- 明确 `ParadoxScriptExpressionMatcher.match` 的接口约定：规则展开、模板匹配等特殊情况不会传入 `config`，实现通常应仅检查 `context` 和 `configExpression`，或在需要时改为使用模拟规则。
- `ForTemplate`、`ForTags` 与 `ForNameFormat` 在 `config == null` 时不再直接返回 `NotMatch`，而是通过 `CwtValueConfig.mock(context.configGroup, configExpression.expressionString)` 构造模拟规则后继续匹配。
  - 对模板别名，模拟规则使 `ParadoxTemplateMatchService.matches` 能够按子名表达式继续匹配。
  - 对标签集合与名字格式别名，模拟规则保留了对应的数据表达式元数据，避免规则展开场景下被误判为不匹配。
- 提取 `CwtTemplateExpression.resolveFromConfig(config)`，统一从规则中解析模板表达式：修正规则使用 `config.template`，普通模板规则使用 `config.configExpression`，非模板规则返回 `null`。
- `ParadoxMatchResultFactory.forTemplate` 保持原有签名，仅接收非空 `config`（缺少所属规则时由匹配器先构造模拟规则），并与 `ParadoxTemplateExpressionResolver` 共同复用 `resolveFromConfig`。
- `ForBlock` 与 `ParadoxPredicateBasedScriptExpressionMatcher` 补充边界注释，明确仅适用于显式的成员规则，排除规则展开等特殊情况。
- 保留原有 `LazyTemplateAwareMatch` 流程，因此模板匹配结果仍会参与后续候选处理与优先级选择。

## 设计说明

- 匹配器不应假设 `config` 一定存在：规则展开时通常只有 `configExpression`，因此模拟规则比直接回退更接近实际语义。
- 模板解析逻辑需要同时服务于引用解析与匹配流程，集中到 `resolveFromConfig` 可避免两处对修正规则和普通模板规则的分支判断逐渐分叉。
- 只对确实需要规则上下文的匹配器（如 `ForBlock` 和基于 `predicate` 的匹配器）保留显式成员规则边界，其他匹配器优先使用模拟规则兜底。

## 回归测试

- 新增 `icu.windea.pls.test.issues.Issue468Test`，覆盖 `should_be_involved` 中的 `any_state_in_owens_valley`。
- 更新 `icu.windea.pls.test.issues.Issue430Test`。
  - 同时启用 `UnresolvedExpressionInspection` 与 `IncorrectValueFieldExpressionInspection`。
  - 新增 `should_be_involved` 场景，确保实际写法也能通过检查。
- 新增 `icu.windea.pls.config.configExpression.CwtTemplateExpressionResolveFromConfigTest`，覆盖修正规则、普通模板规则与非模板规则的 `resolveFromConfig` 行为。
- 新增 `icu.windea.pls.ep.match.expression.ParadoxScriptExpressionMatcherMockConfigTest`，覆盖 `config == null` 时 `ForTemplate`、`ForTags` 与 `ForNameFormat` 的模拟规则兜底路径。

## 相关文件

- `src/main/kotlin/icu/windea/pls/config/configExpression/CwtTemplateExpression.kt`
- `src/main/kotlin/icu/windea/pls/ep/match/expression/ParadoxScriptExpressionMatcher.kt`
- `src/main/kotlin/icu/windea/pls/ep/match/expression/ParadoxScriptExpressionMatchers.Basic.kt`
- `src/main/kotlin/icu/windea/pls/ep/match/expression/ParadoxScriptExpressionMatchers.Core.kt`
- `src/main/kotlin/icu/windea/pls/ep/match/expression/ParadoxScriptExpressionMatchers.Others.kt`
- `src/main/kotlin/icu/windea/pls/lang/match/util/ParadoxMatchResultFactory.kt`
- `src/main/kotlin/icu/windea/pls/lang/resolve/complexExpression/ParadoxTemplateExpression.kt`
- `src/main/kotlin/icu/windea/pls/lang/manipulation/ParadoxConfigExpansionService.kt`
- `src/test/kotlin/icu/windea/pls/config/configExpression/CwtTemplateExpressionResolveFromConfigTest.kt`
- `src/test/kotlin/icu/windea/pls/ep/match/expression/ParadoxScriptExpressionMatcherMockConfigTest.kt`
- `src/test/kotlin/icu/windea/pls/test/issues/Issue468Test.kt`
- `src/test/kotlin/icu/windea/pls/test/issues/Issue430Test.kt`
