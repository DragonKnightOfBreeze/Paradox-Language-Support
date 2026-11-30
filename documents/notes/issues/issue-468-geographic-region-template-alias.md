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

- `ParadoxMatchResultFactory.forTemplate` 改为同时接收 `configExpression` 与可空的 `config`：
  - 模板字符串优先从 `configExpression` 取得；仅当 `config is CwtModifierConfig` 时继续使用 `config.template`。
  - `config == null` 时跳过基于 config 的快速预检查，直接进入惰性模板匹配。
- `ForTemplate` 不再要求 `config != null`，并将 `configExpression` 一并传入。
- 保留原有 `LazyTemplateAwareMatch` 流程，因此模板匹配结果仍会参与后续候选处理与优先级选择。

## 回归测试

- 新增 `icu.windea.pls.test.issues.Issue468Test`，覆盖 `should_be_involved` 中的 `any_state_in_owens_valley`。
- 更新 `icu.windea.pls.test.issues.Issue430Test`：
  - 同时启用 `UnresolvedExpressionInspection` 与 `IncorrectValueFieldExpressionInspection`。
  - 新增 `should_be_involved` 场景，确保实际写法也能通过检查。

## 相关文件

- `src/main/kotlin/icu/windea/pls/ep/match/expression/ParadoxScriptExpressionMatchers.Core.kt`
- `src/main/kotlin/icu/windea/pls/lang/match/util/ParadoxMatchResultFactory.kt`
- `src/main/kotlin/icu/windea/pls/lang/manipulation/ParadoxConfigExpansionService.kt`
- `src/test/kotlin/icu/windea/pls/test/issues/Issue468Test.kt`
- `src/test/kotlin/icu/windea/pls/test/issues/Issue430Test.kt`
