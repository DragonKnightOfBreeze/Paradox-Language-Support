# 测试数据分层清理、`lang` 语义模块补测与关联缺陷修复（v3.1.2）

> - 模块：测试 > 通用
> - 版本：`v3.1.2`
> - 日期：`2026-12-25`
> - 状态：进行中（第 1 类已落地，第 2–3 类待后续补充，第 4 类暂不纳入本版本）
> - 标签：`testing` / `fixtures` / `lang` / `bugfix` / `v3.1.2`
> - 现行规范：[testing.md](../guidelines/testing.md)
> - 承接档案：[测试体系治理、规范校准与覆盖率提升规划（v3.1.1）](test-improvement-and-coverage-v3.1.1.md)

## 背景与问题

承接 `v3.1.1` 测试体系治理收尾结论，本版本继续推进测试数据整理与 `lang` 语义模块补测，主要面对两类问题：

1. **既有测试数据存在主题耦合与历史占位命名**：部分外围测试（作用域匹配/合并、求值器、意向动作、渲染器、分析资源与 Markdown 扩展测试）仍挂载 `chronicle/` 根目录或混用旧命名占位符，影响夹具自包含性与后续演化。
2. **`lang` 语义模块仍存覆盖盲区**：`type/`、`data/`、`overrides/`、`psi/`、`complexExpression/`、意向动作以及若干代码检查快速修复与边界分支缺少直接或充分的回归用例。

## 分层决策

结合夹具耦合度与版本控制边界，将 `v3.1.2` 的测试数据清理与补测工作拆分为四类渐进推进：

- **第 1 类：外围夹具脱钩中性化与 `lang` 补测（已落地）**：完成外围模块与 `chronicle/` 根挂载解耦及占位名中性化，补齐 `type/`、`data/`、`overrides/`、表达式检查、`psi/`、`complexExpression/`、意向动作与检查快速修复等板块的测试与回归用例，并通过对抗性复核收口。
- **第 2 类：`inlayHints/` 彩蛋整理与同步（待后续补充）**：聚焦内嵌提示既有特征夹具的主题整理与对应断言校准，不与第 1 类混合改动。
- **第 3 类：索引魔法书主题整理与补测（待后续补充）**：聚焦索引相关既有特征夹具的主题收敛及 `index/`、`search/` 后续补测规划。
- **第 4 类：`chronicle/` 快照（暂不纳入本版本）**：维持既有展示快照目录只读冻结，不在 `v3.1.2` 中调整其结构与内容。

## 第 1 类实施结果

第 1 类共按 6 轮补测/整理提交叠加 1 轮对抗性复核收口提交落地（对应 `dev/3.1.2-dev` 上 `412ad54805`–`059f7148f3`）：

- **外围夹具脱钩与中性化（`412ad54805`）**：将 `ParadoxScopeMatchServiceTest` 与 `ParadoxScopeMergeServiceTest` 切至 `features/scope`，移除 `JsonTestBase` 中未使用的 `chronicle` 根挂载；在 `features/evaluators/` 与 `features/intentions/` 下新增自包含 defines 夹具并修正 `ParadoxArrayDefineReferenceExpressionEvaluatorTest` 的根路径笔误；中性化 `features/renderers/localisation/main.test.yml` 与 `src/test/resources/analysis/` 占位名称并同步断言。
- **Markdown 夹具迁移（`6750ec99ec`）**：在 `src/test/testData/features/markdown/` 下新增最小自包含规则、角色定义与双语本地化夹具，将 `MarkdownTestBase` 默认路径与 `prepareInlineCodeTargets()` 迁出 `chronicle/`，同步更新 7 个受影响的 Markdown 测试类。
- **`type`、`data`、`overrides` 与表达式检查补测（`13ab3c66cf`）**：新增 `ParadoxTypeServiceTest`、`CwtTypeServiceTest`、`ParadoxScriptDataResolverTest`、`ParadoxScriptDataExtensionsTest` 与 `ParadoxOverrideComparatorTest`；扩充 `ParadoxOverrideServiceTest` 的 `DUPL` 与跨根 `FIOS`/`LIOS` 断言；补齐表达式检查 ADR 追踪用例并修正既有笔误与重复报错用例。
- **`psi` 服务与 `complexExpression` 契约补测（`8966384942`）**：扩充 `ParadoxPsiServiceTest` 内联与引入重构用例；新增 `ParadoxPsiFileServiceTest`、`ParadoxPsiTreeChangePreprocessorTest`、`ParadoxPsiExtensionsTest`、`ParadoxComplexExpressionAttributesEvaluatorTest` 与 `ParadoxComplexExpressionContractTest`。
- **意向动作补测与负向边界加固（`5162b536ca`）**：新增 `ReplaceLocalisationFromLocaleIntentionTest`，加固 `CopyLocalisationListIntentionsTest`、`CopyOnElementIntentionsTest`（`csv`/`localisation`/`script`）与值替换类意向动作的负向边界。
- **代码检查快速修复验证与边界补强（`f535d2cd76`）**：验证 `UnsupportedParameterInspection`、`IncorrectSyntaxInspection`、`IncorrectCommandExpressionInspection` 与 `IncorrectDatabaseObjectExpressionInspection` 的快速修复应用效果，并补充作用域、脚本变量与颜色检查的负向边界。
- **对抗性复核收口（`059f7148f3`）**：补齐 `inlineInlineScript` 参数替换后仅剩空白文本的守卫与回归用例；补充 `EscapeCommandFix` 概念命令、本地化三步链式作用域切换、`DeleteStringByElementTypeFix` 仅管道符与反向区间及内联数学/行尾注释场景的边界测试；取消 `ReplaceLocalisationFromLocaleIntentionTest` 超时协程任务，在 `ParadoxScriptDataExtensionsTest` 拆卸阶段重置 `NestedData` 计数器，并同步将 `missing-expression-inspection-fix.md`、`too-many-expression-inspection-fix.md`、`unresolved-expression-inspection-fix.md` 状态标记为已实施。

## 延伸事项：顺带暴露并修复的 7 处生产代码缺陷

第 1 类补测与对抗性复核过程中共暴露并就地修复了 7 处真实生产代码缺陷：

1. **`ParadoxScriptDataResolver.resolveBlock` 忽略构造参数（`13ab3c66cf`）**
   - **根因**：`resolveBlock` 硬编码调用 `element.members(conditional = true, inline = true)`，完全忽略了构造参数 `forward`、`conditional` 与 `inline`。
   - **修复**：改为传递 `element.members(conditional = conditional, inline = inline).context { forward(forward) }`。
   - **回归验证**：`ParadoxScriptDataResolverTest`。
   - **延伸待评估提示**：`ParadoxScriptDataResolver.DEFAULT` 默认 `conditional = false, inline = false`，`INLINE` 默认 `conditional = false, inline = true`。修复后生产调用方 `ParadoxTechnologyService`（使用 `DEFAULT`）、`ParadoxBaseDefinitionDataProvider`（使用 `INLINE`）与 `ParadoxRootMetadataUtil`（使用 `DEFAULT`）不再默认展开条件块；后续需结合真实模组样本评估上述调用方是否依赖条件块展开语义。
2. **`ParadoxTypeService.findTypeDeclarations` 属性键提前返回导致漏查复杂枚举值（`13ab3c66cf`）**
   - **根因**：处理 `ParadoxScriptPropertyKey` 时直接 `return findTypeDeclarations(element.parent)`，即使父节点结果为空也不再继续下探 `complexEnumValueInfo`。
   - **修复**：仅在 `fromParent.isNotEmpty()` 时提前返回，允许空结果继续走后续复杂枚举值声明查找分支。
   - **回归验证**：`ParadoxTypeServiceTest`。
3. **`ParadoxPsiService.inlineInlineScript` 在空文件或替换后为空白文本时抛异常（`8966384942`、`059f7148f3`）**
   - **根因**：目标内联脚本文件为空，或经参数替换后文本仅剩空白时，调用 `ParadoxScriptElementFactory.createRootBlockFromText(project, newText)` 会抛出 `IncorrectOperationException`。
   - **修复**：在带参替换解析与最终块解析前均增加 `newText.isNotBlank()` 守卫，空白场景直接删除原用法节点。
   - **回归验证**：`ParadoxPsiServiceTest`。
4. **`script/ReplaceScriptedVariableReferenceWithResolvedValueIntention` 去引号破坏带空格字符串（`5162b536ca`）**
   - **根因**：`getResult` 返回去引号后的 `resolved.value` 而非原始字面量 `resolved.text`，替换含空格的字符串变量后会丢失引号。
   - **修复**：改为返回 `resolved.text` 以保留原始字面量文本（含引号）。
   - **回归验证**：`ReplaceScriptedVariableReferenceWithResolvedValueIntentionTest`。
5. **`DeleteStringByElementTypeFix` 与 `UnsupportedParameterInspection` 误删结尾 `$`（`f535d2cd76`）**
   - **根因**：`DeleteStringByElementTypeFix` 始终包含结束词元 `endElementType` 删除区间，导致移除参数默认值时连带删掉了结尾的 `$`（`PARAMETER_END`）。
   - **修复**：为 `DeleteStringByElementTypeFix` 新增 `endInclusive: Boolean = true`（为 `false` 时取 `e2.prevSibling ?: return` 并守卫 `end.startOffset < e1.startOffset`），并在 `UnsupportedParameterInspection.getDeleteDefaultValueFix` 中传入 `endInclusive = false`。
   - **回归验证**：`UnsupportedParameterInspectionTest`。
6. **`EscapeCommandFix` 不支持 `ParadoxLocalisationConceptCommand`（`f535d2cd76`）**
   - **根因**：仅尝试将 `startElement.parent` 强转为 `ParadoxLocalisationCommand`，导致数据库对象概念命令上的快速修复静默失效。
   - **修复**：通过 `when` 分支同时支持 `ParadoxLocalisationCommand` 与 `ParadoxLocalisationConceptCommand`。
   - **回归验证**：`EscapeCommandFixTest`、`IncorrectDatabaseObjectExpressionInspectionTest`。
7. **本地化 `IncorrectScopeSwitchInspection` 报错作用域报告错误（`f535d2cd76`）**
   - **根因**：切换失败时传入消息模板的是切换后的 `outputScopeContext.scope` 对象，而非切换前的作用域 id。
   - **修复**：在更新上下文前暂存 `val currentScope = inputScopeContext.scope`，报错时传入 `currentScope.id`。
   - **回归验证**：`IncorrectScopeSwitchInspectionTest`。

## 后续预留（第 2–3 类）

本 ADR 维持进行中状态，待以下两类完成后按同结构补充实施记录与关联缺陷：

- [ ] **第 2 类：`inlayHints/` 彩蛋整理与同步**（完成后补充夹具清单、改动提交与验证结果）。
- [ ] **第 3 类：索引魔法书主题整理与补测**（完成后补充夹具收敛方案、`index/` 与 `search/` 补测范围及验证结果）。
- [ ] **延伸评估跟进**：核查 `ParadoxScriptDataResolver` 修复后 `ParadoxTechnologyService` 与 `ParadoxBaseDefinitionDataProvider`（以及 `ParadoxRootMetadataUtil`）默认 `conditional = false` 的语义影响。

## 修订记录

- `2026-12-25`：创建本 ADR，确立 `v3.1.2` 测试数据清理与补测四类分层决策，归档第 1 类 6 轮与对抗性复核落地结果及顺带修复的 7 处生产代码缺陷。
