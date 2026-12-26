# `v3.1.1` 待评估与后续改进事项侦查报告

> - **版本**：`v3.1.1`
> - **日期**：`2026-12-17`
> - **状态**：已归档（`test-improvement-and-coverage-v3.1.1` ADR 收尾执行衍生报告，已附维护者定案）
> - **目标定位**：`v3.1.1` 收尾核查
> - **侦查范围**：[AGENTS.md](../../../AGENTS.md)、[test-improvement-and-coverage-v3.1.1.md](../../../documents/notes/adr/test-improvement-and-coverage-v3.1.1.md)（重点第 6 节、第 7 节及修订记录）、[lightweight-ai-module-v3.1.1.md](../../../documents/notes/adr/lightweight-ai-module-v3.1.1.md)、8 份 `report-test-coverage-*-3.1.1.md`、以及 [report-review-items-v3.1.1.md](../../../documents/notes/reports/report-review-items-v3.1.1.md)
> - **侦查方式**：只读语义追踪（`intellij-index` MCP 符号/引用/全文检索与源码直读），未修改仓库内任何文件或工作树

---

## 1. 总览与处置分级摘要

经过将 ADR 第 6–7 节、[lightweight-ai-module-v3.1.1.md](../../../documents/notes/adr/lightweight-ai-module-v3.1.1.md) 尾节、8 份测试覆盖度报告及 [report-review-items-v3.1.1.md](../../../documents/notes/reports/report-review-items-v3.1.1.md) 逐项与当前代码库交叉核对后，Phase 5–12 与首轮 `TODO [review]` 定案已消解了绝大部分高优先级缺陷与离线盲区。真正仍挂起或需要做出收尾决策的事项按处置建议等级汇总如下：

| 等级 | 定位 | 核心条目清单 |
| --- | --- | --- |
| **A. 推荐 `v3.1.1` 收尾顺带处理** | 缺陷边界清晰、改动局部可控且有明确回归收益 | 1. **核心 1a**：[ParadoxParameterSupportFactory.kt:443](../../../src/main/kotlin/icu/windea/pls/lang/resolve/util/ParadoxParameterSupportFactory.kt#L443)（ADR 记 `:431`）管道符偏移比较扣减引号起始偏移（连带第 461 行统一用 `expressionStartOffset`）<br>2. **AI ADR #4**：[JsonService.kt:80](../../../src/main/kotlin/icu/windea/pls/core/data/JsonService.kt#L80) 仅在 `options.prettyPrint` 为 `true` 时设置 `prettyPrintIndent`，修复 `JsonOptions(prettyPrint = false)` 必崩隐患<br>3. **ADR Phase 12 既定收尾**：`syntaxHighlighter` 查表优化（`A6 & A7`）、杂项与少数测试数据整理、`CHANGELOG.md` 归并、`roadmap/v3.1.1.md` 更新与发版检查 |
| **B. 推荐裁定“保持现状并归档说明”** | 现行实现符合平台契约或已有充分防护与门控 | 1. **核心 1b**：5 个复杂表达式节点引用保持不覆写 `isReferenceTo`（`ParadoxScriptPropertyKey` 非 `PsiNamedElement` 且非搜索目标）<br>2. **ADR §6.2 门控边界**：[SpecialPathServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/tools/SpecialPathServiceTest.kt) 与 [SpecialUrlServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/tools/SpecialUrlServiceTest.kt) 的 `*PrintTest` 拆分、注释与 `toleratedStatusCodes` 保持现状<br>3. **低投入 UI / `ep/` 边界**：`lang/ui/`、`lang/diff/`、`lang/projectView/`、`ep/`、及各模块高 UI 胶水继续维持零/低独立单测策略<br>4. **AI ADR #2 / #5 / #6**：Prompt Caching 与局部校验持续监控、`ParadoxGameType.Core` 默认参数及在线矩阵分层抽样、`AiSettings.kt` / `AiErrors.kt` 成组维护<br>5. **Part 1 零星低风险边缘**：`CodeInjectorsTest` 现有结构及 `core/` 非阻塞极小边缘（如零星 `fixes/`、`ChronicleBundle`）保持按需演进 |
| **C. 推荐留待 `v3.1.2+` 或单独专题处理** | 跨系统映射改造、既定冻结板块、重型重构或缺少前置设计 | 1. **核心 1c**：[ParadoxExpressionService.kt:113](../../../src/main/kotlin/icu/windea/pls/lang/resolve/ParadoxExpressionService.kt#L113) 在 `\"` 转义引号前的非固定局部偏移映射（涉及 55 处调用点与 2 套坐标系，需归入 `[complex-expression-refactor]`）<br>2. **冻结板块收束（红线）**：`index/`、`search/`、`chronicle/`、`inlayHints/`、`evaluators/`、`renderers/`<br>3. **Part 3 非冻结余项**：`data/`、`type/`、`psi/` 余项、`analysis/` 余项、`injection/` 边缘、`overrides/` 余项<br>4. **其他专题与远期演进**：根级 `tools/` 规则生成器重构、`inject/injectors/{fix,opt}/` 专题校验、`A9`（扩充 `vic3`/`hoi4` AI 数据集）、`C2` 远期 `[api-refactor]` / `[complex-expression-refactor]`、AI ADR #1/#3/#7/#8/#9/#10/#11 |

---

## 2. 核心一：ADR §6.3.1 三项未决实现边界深度分析

### 2.1 核心 1a：`ParadoxParameterSupportFactory.kt:443`（原 `:431`）`InContextReference` 管道符偏移比较的引号偏差 — **建议等级 A**

#### 代码定位与调用链

- **目标代码**：[ParadoxParameterSupportFactory.kt:436-479](../../../src/main/kotlin/icu/windea/pls/lang/resolve/util/ParadoxParameterSupportFactory.kt#L436-L479)（因 `07340b8965` 在第 394–397 行补入多行 `NOTE 3.1.1` 注释，原 ADR 记录的 `:431` 现位于第 `443` 行）。
- **上游调用方（通过 `ide_find_references` 检索 `From.InContextReference` 与 `getContextReferenceInfoForScriptValueReference` 核实）**：
  1. [ParadoxParameterInfoHandler.kt:23-24,41-42](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/parameterInfo/ParadoxParameterInfoHandler.kt#L23-L42)：`findElementForParameterInfo` 与 `findElementForUpdatingParameterInfo` 均以 `element = context.file.findElementAt(context.offset)` 和 `context.offset` 作为 `extraArgs[0]` 调用。
  2. [ParadoxLanguageInjectionService.kt:58-59](../../../src/main/kotlin/icu/windea/pls/lang/injection/ParadoxLanguageInjectionService.kt#L58-L59)：未传 `extraArgs`（`offset == -1`），不受第 443 行守卫分支影响。
  3. [ParadoxParameterSupportFactoryTest.kt:234-238](../../../src/test/kotlin/icu/windea/pls/lang/resolve/util/ParadoxParameterSupportFactoryTest.kt#L234-L238)：当前仅测试 `pipeOffset - 1`（断言 `null`）与 `pipeOffset + 2`（断言非 `null`），恰恰绕过了真正存在歧义的边界点 `pipeOffset` 与 `pipeOffset + 1`。

#### 问题语义与平台交互分析

1. `expressionString` 取自 `expressionElement.value`，已经过 `unquote(QuotePatterns.ParadoxScript)` 去除了开头双引号（如 `"value:my_sv|SV1|10|"` -> `value:my_sv|SV1|10|`），因此 `pipeIndex` 是去引号后的字符串下标（本例为 `11`）。
2. 当脚本值引用带双引号时，`expressionElement.startOffset` 指向开头双引号 `"`，而第一个 `|` 在文档中的实际偏移为 `expressionElement.startOffset + ParadoxExpressionService.getExpressionOffset(expressionElement) + pipeIndex`（即 `startOffset + 1 + 11 = startOffset + 12`）。
3. **当前偏差表现**：
   - 当光标处于 `|` **左侧**紧邻位置 `"value:my_sv<caret>|SV1|10|"` 时，`offset == pipeOffset == startOffset + 12`，`offset - expressionElement.startOffset` 为 `12`；现行判断 `pipeIndex >= offset - expressionElement.startOffset` 即 `11 >= 12` 求值为 `false`，从而**错误放行**并返回参数信息。
   - 对照不带引号写法 `value:my_sv<caret>|SV1|10|`：`offset - expressionElement.startOffset == 11`，`11 >= 11` 求值为 `true`，正确返回 `null`。
   - 对照同文件第 253 行与第 337 行的定义/内联脚本 `{` 边界：`my_trig = <caret>{ P1 = 1 }` 时 `findElementAt(offset)` 为 `LEFT_BRACE`，代码显式跳出当前块并返回外层或 `null`，要求光标越过 `{` 进入内部（`my_trig = {<caret>}`）才激活参数信息；同理，脚本值引用也应要求光标越过首个 `|`（即在 `pipeOffset + 1` 及之后，`"value:my_sv|<caret>..."`）才激活参数提示并在左移回 `pipeOffset` 时即时关闭提示。
4. **连带顺手发现（第 460–479 行）**：
   - 第 461 行 `val startOffset = element.startOffset + offset` 与第 465 行 `val expressionStartOffset = expressionElement.startOffset + offset` 语义本应一致；在 `From.InContextReference` 下，由 `ParadoxParameterInfoHandler` 传入的 `element` 是 `findElementAt(context.offset)` 得到的内部叶子节点（如 `STRING_TOKEN`），若前置存在参数插值分段（例如 `"$SCOPE$.value:my_sv|SV1|10|"`），`element.startOffset` 不等于 `expressionElement.startOffset`，第 462、472、474 行的 `rangeInExpression.shiftRight(startOffset)` 应统一复用第 465 行的 `expressionStartOffset`（或将其上提到第 461 行）。

#### 推荐方案与待补测试

- **改动方案**：在 [ParadoxParameterSupportFactory.kt:443](../../../src/main/kotlin/icu/windea/pls/lang/resolve/util/ParadoxParameterSupportFactory.kt#L443) 扣减 `ParadoxExpressionService.getExpressionOffset(expressionElement)`，并在第 461 行统一以 `expressionElement.startOffset` 计算基准偏移：
  ```kotlin
  val expressionOffset = ParadoxExpressionService.getExpressionOffset(expressionElement)
  if (offset != -1 && pipeIndex >= offset - expressionElement.startOffset - expressionOffset) return null // 要求光标在管道符之后
  ```
- **待补测试**：
  - 在 [ParadoxParameterSupportFactoryTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/resolve/util/ParadoxParameterSupportFactoryTest.kt) 补充双引号场景下 `pipeOffset`（返回 `null`）与 `pipeOffset + 1`（返回 `my_sv`）的精确边界断言，并补充无引号 `value:my_sv|SV1|10|` 对照用例。
  - 在 [ParadoxParameterInfoHandlerTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/codeInsight/parameterInfo/ParadoxParameterInfoHandlerTest.kt) 补充 `"value:my_sv<caret>|..."`（不触发）与 `"value:my_sv|<caret>..."`（触发并可 `update`）测试。

---

### 2.2 核心 1b：5 个复杂表达式节点引用的 `isReferenceTo` 兼容性 — **建议等级 B**

#### 涉及对象与现状对照

ADR §6.3.1 列出的 5 个节点引用均为 `ParadoxIdentifierNode.Reference` 的 `PsiPolyVariantReferenceBase` 子类：

1. [ParadoxDataSourceNode.Reference](../../../src/main/kotlin/icu/windea/pls/lang/resolve/complexExpression/nodes/ParadoxDataSourceNode.kt#L85-L172)（解析至定义 `ParadoxScriptProperty`、动态值轻元素、复杂枚举轻元素或 CWT 规则属性）
2. [ParadoxScriptValueNode.Reference](../../../src/main/kotlin/icu/windea/pls/lang/resolve/complexExpression/nodes/ParadoxScriptValueNode.kt#L54-L99)（解析至 `script_value` 定义 `ParadoxScriptProperty`）
3. [ParadoxDatabaseObjectNode.Reference](../../../src/main/kotlin/icu/windea/pls/lang/resolve/complexExpression/nodes/ParadoxDatabaseObjectNode.kt#L125-L204)（解析至定义 `ParadoxScriptProperty` 或本地化 `ParadoxLocalisationProperty`）
4. [ParadoxTemplateSnippetNode.Reference](../../../src/main/kotlin/icu/windea/pls/lang/resolve/complexExpression/nodes/ParadoxTemplateSnippetNode.kt#L64-L134)（解析至定义 `ParadoxScriptProperty`、本地化 `ParadoxLocalisationProperty` 或轻元素）
5. [ParadoxNameFormatDefinitionNode.Reference](../../../src/main/kotlin/icu/windea/pls/lang/resolve/complexExpression/nodes/ParadoxNameFormatDefinitionNode.kt#L58-L102)（解析至 `{format}_name_parts_list` 定义 `ParadoxScriptProperty`）

仓内所有 `PsiReferenceBase` / `PsiPolyVariantReferenceBase` 实现中，**仅 2 处**覆写了 `isReferenceTo`：
- [ParadoxScriptExpressionPsiReference.kt:44-48](../../../src/main/kotlin/icu/windea/pls/lang/references/script/ParadoxScriptExpressionPsiReference.kt#L44-L48)：`if (element is ParadoxScriptPropertyKey && isReferenceTo(element.parent)) return true`
- [CwtConfigSymbolPsiReference.kt:25-29](../../../src/main/kotlin/icu/windea/pls/lang/references/cwt/CwtConfigSymbolPsiReference.kt#L25-L29)：`if (element is CwtPropertyKey && isReferenceTo(element.parent)) return true`

而其余同样可解析到 `ParadoxScriptProperty` 的引用（如 [ParadoxDefineNamespaceNode.Reference](../../../src/main/kotlin/icu/windea/pls/lang/resolve/complexExpression/nodes/ParadoxDefineNamespaceNode.kt#L60)、[ParadoxDefineVariableNode.Reference](../../../src/main/kotlin/icu/windea/pls/lang/resolve/complexExpression/nodes/ParadoxDefineVariableNode.kt#L60)、[ParadoxLocalisationExpressionPsiReference](../../../src/main/kotlin/icu/windea/pls/lang/references/localisation/ParadoxLocalisationExpressionPsiReference.kt#L20)、[ParadoxCsvExpressionPsiReference](../../../src/main/kotlin/icu/windea/pls/lang/references/csv/ParadoxCsvExpressionPsiReference.kt#L24)、[ParadoxDefinitionInjectionTargetPsiReference](../../../src/main/kotlin/icu/windea/pls/lang/references/script/ParadoxDefinitionInjectionTargetPsiReference.kt#L19)、[ParadoxEventNamespacePsiReference](../../../src/main/kotlin/icu/windea/pls/lang/references/script/ParadoxEventNamespacePsiReference.kt#L25)）均未覆写 `isReferenceTo`。

#### 平台契约与历史溯源核查

1. **历史溯源**：经查看 Git 历史，`ParadoxScriptExpressionPsiReference.isReferenceTo` 在 `1.3.15`（`1335ed79b5`）之前注释明确写过“输入的 PsiElement 永远不会是 propertyKey，只会是 property”，彼时是为了反向兼容 `resolve()` 可能返回 `propertyKey` 的旧逻辑；`1.3.15` 顺手将其简化为检查入参是否为 `ParadoxScriptPropertyKey`。而 `CwtConfigSymbolPsiReference`（`a7d4ce6dd8`）则在早期重构改为返回 `CwtConfigSymbolLightElement` 前抄入了同样模式——在现行代码中，[CwtConfigSymbolPsiReference.resolve()](../../../src/main/kotlin/icu/windea/pls/lang/references/cwt/CwtConfigSymbolPsiReference.kt#L35-L38) 永远只返回 `CwtConfigSymbolLightElement`，因此 `isReferenceTo(CwtProperty)` 与 `isReferenceTo(CwtPropertyKey)` 实际上恒为 `false`（已由 [ParadoxCsvAndCwtPsiReferenceTest.kt:195-196](../../../src/test/kotlin/icu/windea/pls/lang/references/ParadoxCsvAndCwtPsiReferenceTest.kt#L195-L196) 验证）。
2. **PSI 命名与搜索契约**：
   - [ParadoxScriptProperty.java](../../../src/main/gen/icu/windea/pls/script/psi/ParadoxScriptProperty.java) 是 `ParadoxScriptNamedElement`（即 `PsiNameIdentifierOwner`）与 `ParadoxDefinitionElement`，[ParadoxScriptPsiImplUtil.getNameIdentifier](../../../src/main/kotlin/icu/windea/pls/script/psi/impl/ParadoxScriptPsiImplUtil.kt#L169-L171) 返回 `element.propertyKey.idElement`（即 `PROPERTY_KEY_TOKEN` 叶子节点，而非 `ParadoxScriptPropertyKey`）。
   - [ParadoxScriptPropertyKey.java](../../../src/main/gen/icu/windea/pls/script/psi/ParadoxScriptPropertyKey.java) **未实现** `PsiNamedElement` 或 `ParadoxDefinitionElement`，也不覆写 `isEquivalentTo`。
   - 当用户在编辑器中把光标置于定义键名上触发 `TargetElementUtil`（Find Usages / Highlight Usages / Rename / Call Hierarchy）时，平台经 `getNamedElement` 向上定位到的目标元素始终是 `ParadoxScriptProperty`，而不是 `ParadoxScriptPropertyKey`；若光标位于引用侧，上述 5 个引用的 `resolve()` 返回的目标也是 `ParadoxScriptProperty`。
   - 在下游搜索与重构链路中：[ParadoxDefinitionUsagesSearcher.kt:35-36](../../../src/main/kotlin/icu/windea/pls/lang/search/searchers/usages/ParadoxDefinitionUsagesSearcher.kt#L35-L36) 显式过滤 `if (target !is ParadoxDefinitionElement) return`；[ParadoxScriptFindUsagesProvider.kt:13-20](../../../src/main/kotlin/icu/windea/pls/lang/findUsages/ParadoxScriptFindUsagesProvider.kt#L13-L20) 仅对 `ParadoxScriptProperty` 返回 `true`；[ParadoxCallerHierarchyTreeStructure.kt:37-47](../../../src/main/kotlin/icu/windea/pls/lang/hierarchy/call/ParadoxCallerHierarchyTreeStructure.kt#L37-L47) 仅处理 `ParadoxDefinitionElement`；[ParadoxScriptPropertyRenameInputValidator.kt:11](../../../src/main/kotlin/icu/windea/pls/lang/refactoring/rename/validators/ParadoxScriptPropertyRenameInputValidator.kt#L11) 匹配 `ParadoxScriptProperty`。全仓 `ReferencesSearch.search`（10 处调用）与 `.isReferenceTo(`（18 处调用）均不存在向这 5 个节点引用传入 `ParadoxScriptPropertyKey` 的生产路径。

#### 裁定建议

- 推荐直接裁定 **保持现状并归档说明**：这 5 个复杂表达式节点引用无需为兼容 `ParadoxScriptPropertyKey` 扩散覆写 `isReferenceTo`，[ParadoxComplexExpressionPsiReferenceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/references/ParadoxComplexExpressionPsiReferenceTest.kt) 当前保持不测试 `propertyKey` 的克制是合理的。可在 ADR 或 `ParadoxIdentifierNode.Reference` KDoc 中补充说明“定义引用与检索目标均以 `ParadoxScriptProperty` / `ParadoxDefinitionElement` 为契约基准，平台不会以 `ParadoxScriptPropertyKey` 作为引用等价判定的常规输入”。

---

### 2.3 核心 1c：`ParadoxExpressionService.getExpressionOffset` 在引用片段前存在转义引号（`\"`）时的局部偏移对齐与范围映射 — **建议等级 C**

#### 根因与影响面核查

1. **词法与去引号机制**：
   - [ParadoxScript.flex:402,408](../../../src/main/kotlin/icu/windea/pls/script/ParadoxScript.flex#L402-L412) 允许双引号包裹的属性键与字符串内含 `\\.` 转义序列（如 `\"`）。
   - [ParadoxScriptPsiImplUtil.getValue](../../../src/main/kotlin/icu/windea/pls/script/psi/impl/ParadoxScriptPsiImplUtil.kt#L279-L282) 调用 `element.text.unquote(QuotePatterns.ParadoxScript)`。
   - [QuotePattern.Base.unquote](../../../src/main/kotlin/icu/windea/pls/core/text/QuotePattern.kt#L119-L137) 不仅剥离首尾 `"`，还会**逐个删除**内部 `\"` 的反斜杠 `\`（第 133 行 `builder.deleteCharAt(...)`），使 `element.value` 相比 `element.text` 在每个 `\"` 处缩短 1 个字符。
2. **现行偏移换算的线性假设失效**：
   - [ParadoxExpressionService.getExpressionOffset](../../../src/main/kotlin/icu/windea/pls/lang/resolve/ParadoxExpressionService.kt#L113-L118) 仅返回一个标量 `Int`（左引号存在为 `1`，否则为 `0`）。
   - 经 `ide_find_references` 检索，全仓共有 **55 处**直接引用 `getExpressionOffset`：
     - 复杂表达式节点引用构造 `rangeInExpression.shiftRight(offset)`（14+ 个节点类及 `ParadoxDataSourceNode.getAttributesKeyConfig`）；
     - 语法/语义注解与错误注册（`ParadoxExpressionSupportFactory`、`ParadoxComplexExpressionError`、`ParadoxScriptSemanticHighlightingAnnotator`）；
     - 补全（5 个脚本补全提供器）；
     - 编辑器与作用域/检查（`ParadoxHeavyBraceHighlighter`、`ParadoxScriptSemanticWordSelectionHandler`、`ParadoxLocalisationSemanticWordSelectionHandler`、`ParadoxScopeService`、`ParadoxParameterSupportFactory`、`IncorrectScope*Inspection`、`CwtInComplexExpressionRelatedConfigProvider`）。
   - 只要引用片段前出现 $k$ 个 `\"`，所有基于 `rangeInExpression.shiftRight(offset)` 的区间就会向**左**错位 $k$ 个字符（若片段内部含 `\"`，区间长度也会少算）；此外 [ParadoxExpressionService.getExpressionText](../../../src/main/kotlin/icu/windea/pls/lang/resolve/ParadoxExpressionService.kt#L68) 在传入 `rangeInElement` 时直接截断原始 `element.text`，也不会对片段内的 `\"` 做反转义。
3. **实际出现场景**：
   - 纯标识符节点本身不含引号，但在两类脚本复杂表达式中仍可能在其前置文本出现 `\"`：`ParadoxTemplateExpression` 的模板字面量前缀（如 `pre_\"x\"_target`）以及 `ParadoxScriptValueReferenceExpression` 中前序参数值内含 `\"` 后的参数名节点（如 `"value:sv|P1|\"v\"|P2|1|"`）。

#### 为什么留待 `v3.1.2+`（`[complex-expression-refactor]`）

- 该问题无法通过修改 `getExpressionOffset(element)` 的返回值类型或实现单点修复：`Int` 只能表达起始偏移，无法表达字符级的分段映射。
- 正确治理需要引入类似 IntelliJ `LiteralTextEscaper` 的双向位置映射原语（如在 `ParadoxExpressionService` 提供 `mapRangeToElement(element, rangeInExpression)` 与 `mapOffsetToExpression(element, offsetInElement)`），并在全仓 ~55 处调用点同步迁移，同时核验带转义串的重命名回写（`handleElementRename` 对 `element.setValue(...)` 触发再次转义时的二次转义边界）。回归影响面跨引用、补全、高亮、检查与重命名，适合作为 `[complex-expression-refactor]` 专题在 `v3.1.2+` 整体推进。

---

## 3. 核心二：跨报告、AI ADR 与 ADR §6.2–§6.3.2 遗留事项交叉盘点

### 3.1 已落地消解清单（本次予以剔除）

以下曾出现在 8 份覆盖度调研报告与两份 ADR 中的高/中优先级项，经核实仓库源码与测试目录树，**均已在 Phase 5–12 及首轮 `TODO [review]` 定案整改中实际闭环**，不再作为遗留待评估项：

- **Part 1（`core`/`base`/`model`/`inject`/`config`/语言/`images`/`extensions`/`integrations`/`ai`）**：
  - `model/` 21 个含逻辑文件（已全补齐至 22 个测试类）；`core/math/` `evaluateOrNull`（已补齐 `TokenBasedMathExpressionEvaluatorTest` 与 `TextBasedMathExpressionEvaluatorTest`）；`core/psi/`、`core/accessor/`、`core/match/`、`DocumentationBuilderTest`、`base/` 纯逻辑类、`ChronicleCapabilitiesTest` 均已补测；`ChronicleSqliteServiceTest` 已脱离 `BasePlatformTestCase`；`misc/` 与 `unused/` 已归档至只读分支 `archive/unused-tests` 并从工作分支移除。
  - `inject/` 已移除未使用的 `ForPropertyKey`/`ForPropertyValue` 注入器，并在 `359fa74a24` 补充 `CodeInjectorContext` 与 `CodeInjectorsTest` 核心机制测试；`config/` 全部高/中优先级服务、4 个属性评估器、监听与变更收集器、`delegated/`、`internal/`、`extended/`、`CwtTemplateExpressionTest`（已去 11 处假绿）均已补测；`ParadoxConfigMatchService` 冗余参数（`A3`）与 `CwtConfigContextProvider.onConfigsRecursion`（`C1-2`）已落地。
  - 语言模块（`cwt`/`script`/`localisation`/`csv`）：`cwt.editor.worldSelection` 已重命名为 `wordSelection`；9 处 P0/P1 缺陷已修复；`ParadoxLocalisationPsiService.isLocalisationLocaleLike`（`A2`）已修复并修正测试；`ParadoxLocalisationSmartEnterProcessor`、`ParadoxCsvHighlightingAnnotator`、`wordSelection`、`QuoteHandler`、`EnterHandler`、`BraceMatcher`、`StructureView`、语法快照补齐与 `ParadoxScriptSyntaxAnnotatorTest` 死注释清理已全部落地；`CwtSyntaxHighlighter` 等纯查表测试（`CwtParsingTest` 等）的 `ChronicleTestScope` 误判已于 ADR §4.1 正式核校。
  - `images/`、`extensions/`、`integrations/`：`DdsInfoReaderTest`、`TigerLintResultTest`、`TigerLintToolUtilTest`、`TigerLintToolProviderOfflineTest`、`ImageRenderServiceGuardsAndCoalescingTest`、`ImageServiceOfflineEdgesTest`、`TranslationToolServiceTest`、`CommandLineBasedImageToolProviderTest`、`ExternalToolDownloadServiceTest`、`diagram/` 7 个测试类、`markdown/` 12 个测试类已全部落地；`.part` 临时文件与原子落位已统一上收至 `ImageService`（`C1-1` 与 `A5`）；`MarkdownInlineCodeManager` 及其冗余测试在补齐 `preferredLocale` 测试后已整体移除（`A4`）。
  - `ai/`：`AiModelDialectsTest`、`AiProviderAndDialectSupportTest`、`AiSettingsOperationsTest`、`AiTokenEstimatorTest`、`AiErrorParserTest`、`AiStreamDecoderEdgeTest`、`LocalisationAiManagerOfflineEdgesTest`、`LocalisationRichTextValidatorTest`、`AiAuditUnitTest` 已落地；`SseParser` 规范与取舍说明（`A8`）、`runValidDatasetTest` 显式传入 `dataset`（`A10`）、在线矩阵分层抽样（`C1-5`）及 Phase 12 目录单数化/`AiSettingsService` 拆分均已完成。
- **Part 2 & Part 3 选定区**：
  - 全仓 15 处 `@RunWith(Parameterized::class)` 已统一迁至 `MatrixFailureCollector`，并拆出 4 个 `*PrintTest`；Phase 9 新增 194 类（605+ `@Test`）覆盖 `lang` Part 2 核心编辑器/高亮/折叠/检查/修复/重构/操纵/导航/查找用法/层级/监听/VFS 等；Phase 11 新增 45 类（278 `@Test`）覆盖 `scope/`、`match/`、`resolve/` 根包与 `util/`、`codeInsight/completion/`、`references/`，且 `B1`–`B7` 与 `C1-3`/`C1-4` 已通过生产核验并转为多行 `NOTE 3.1.1`。

---

### 3.2 真正挂起的待评估与改进事项清单（按 A / B / C 分类）

#### 等级 A：推荐在 `v3.1.1` 收尾顺带处理

1. **核心 1a — [ParadoxParameterSupportFactory.kt:443](../../../src/main/kotlin/icu/windea/pls/lang/resolve/util/ParadoxParameterSupportFactory.kt#L443) 管道符偏移比较扣减引号偏移**
   - 详见第 2.1 节。改动仅 2 行（扣减 `ParadoxExpressionService.getExpressionOffset(expressionElement)`，并顺带将第 461 行 `startOffset` 统一为 `expressionElement.startOffset + offset`），配合在 `ParadoxParameterSupportFactoryTest` 与 `ParadoxParameterInfoHandlerTest` 补齐 2–3 个边界断言即可闭环。
2. **AI ADR #4 — [JsonService.kt:80](../../../src/main/kotlin/icu/windea/pls/core/data/JsonService.kt#L80) `prettyPrintIndent` 条件守卫（实证必崩缺陷）**
   - **现状与实证**：[JsonOptions.kt:21-22](../../../src/main/kotlin/icu/windea/pls/core/data/JsonOptions.kt#L21-L22) 默认 `prettyPrint = true` 且 `prettyPrintIndent = "  "`（2 个空格）。而在当前编译/运行期使用的 `kotlinx-serialization-json 1.11.0` `JsonBuilder.build()` 中，显式校验 `if (!prettyPrint) require(prettyPrintIndent == "    ")`（默认 4 空格）。当前 `JsonService.resolveFormat` 无条件执行 `prettyPrintIndent = options.prettyPrintIndent`，一旦任何调用方传入 `JsonOptions(prettyPrint = false)`，**必然抛出 `IllegalArgumentException: Indent should not be specified when default printing mode is used`**。
   - **推荐方案**：将 [JsonService.kt:80](../../../src/main/kotlin/icu/windea/pls/core/data/JsonService.kt#L80) 改为 `if (options.prettyPrint) prettyPrintIndent = options.prettyPrintIndent`，并在 [JsonServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/core/data/JsonServiceTest.kt) 补充 `JsonOptions(prettyPrint = false)` 的序列化往返测试。
3. **ADR Phase 12 既定收尾计划项（按原定专题推进，不属意外遗留）**
   - `syntaxHighlighter` 查表优化（`A6 & A7`：[CwtSyntaxHighlighter.kt:13](../../../src/main/kotlin/icu/windea/pls/cwt/highlighting/CwtSyntaxHighlighter.kt#L13)、[CwtHighlighterColorSets.kt:3](../../../src/main/kotlin/icu/windea/pls/cwt/highlighting/CwtHighlighterColorSets.kt#L3) 及其余三门语言对应类，按 ADR §7.2 单开专题推进）。
   - 维护者杂项清理、少数既有测试数据整理、`CHANGELOG.md` 归并、`roadmap/v3.1.1.md` 更新与最终发版检查。

#### 等级 B：推荐明确裁定“保持现状并归档说明”

1. **核心 1b — 5 个复杂表达式节点引用的 `isReferenceTo`（详见第 2.2 节）**
   - 不建议强行向 `ParadoxIdentifierNode.Reference` 扩散 `ParadoxScriptPropertyKey` 兼容分支；保持现状并在 ADR/KDoc 记录“平台查找/重构以 `ParadoxScriptProperty` 为基准目标”的依据。
2. **ADR §6.2 — `SpecialPathService*Test` 与 `SpecialUrlService*Test` 门控与容错边界**
   - 已核验 [SpecialPathServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/tools/SpecialPathServiceTest.kt)、[SpecialPathServicePrintTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/tools/SpecialPathServicePrintTest.kt)、[SpecialUrlServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/tools/SpecialUrlServiceTest.kt) 与 [SpecialUrlServicePrintTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/tools/SpecialUrlServicePrintTest.kt)：离线逻辑已完全剥离并用 `TemporaryFolder` / 纯断言覆盖，本地环境与远端探测已受 `ChronicleAssume.includeLocalEnv()` / `includeRemote()` 门控，诊断打印已拆为 `*PrintTest`。`toleratedStatusCodes = setOf(403, 427, 429, 503)`（对应 Steam/Paradox Wikis 常见 WAF/反爬码）和注释用模组参考信息当前运行合理，保持现状即可。
3. **ADR §6.2 & §2.2 — 低投入 UI 胶水子包与 `ep/` 边界**
   - `lang/ui/`（38 生产文件）、`lang/diff/`（10 生产文件）、`lang/projectView/`（16 生产文件）、`ep/`、以及 `extensions/diagram/{components,extras}`、`images/{actions,editor}`（除格式转换与编辑器状态外）、`ai/settings/{AiSettingsConfigurable,AiSettingsDialogs}`（除持久化外）均为重 Swing/平台 UI 胶水或已由调用链集成覆盖的扩展点集合，建议继续维持“不编写脆弱 UI 模拟测试”的既定边界并归档确认。
4. **AI ADR #2 / #5 / #6 — 可观测性、预设平台参数与高内聚单文件**
   - **#2 Prompt Caching 实际命中率与局部富文本校验**：已在 Phase 6–11 通过实测 `session.json` 验证 `cached_tokens` 命中，且 [LocalisationRichTextValidatorTest.kt](../../../src/test/kotlin/icu/windea/pls/ai/localisation/validation/LocalisationRichTextValidatorTest.kt) 已覆盖 6 类定界符独立校验；后续仅属常规运行期观察，无需代码改动。
   - **#5 `ParadoxGameType.getDefault()` 与在线矩阵跳过机制**：纯组装接口以 `ParadoxGameType.Core` 兜底以避免无 `Application` 单测 NPE 的策略稳妥；`LocalisationAiMatrixTest` 已确立 `C1-5` 在线分层抽样与环境缺失跳过契约。
   - **#6 存量高内聚多类型单文件**：Phase 12 已将 `AiSettingsService`、`AiRole`、`AiFinishReason`、`AiStreamFraming`、`LocalisationAiProgressStage`、`LocalisationAiPromptModels` 等拆出；剩余 [AiSettings.kt](../../../src/main/kotlin/icu/windea/pls/ai/settings/AiSettings.kt)（主设置模型及其 5 个嵌套子配置段）与 [AiErrors.kt](../../../src/main/kotlin/icu/windea/pls/ai/model/AiErrors.kt)（`AiError` 密封层次与对应异常类）属于紧耦合的同源模型家族，保持成组单文件维护更清晰。
5. **Part 1 剩余极低风险结构与边缘项**
   - [CodeInjectorsTest.kt](../../../src/test/kotlin/icu/windea/pls/inject/injectors/CodeInjectorsTest.kt) 的 `BasePlatformTestCase` 拆离、`core/fixes/` 与 `ChronicleBundle` 零星未覆盖小分支、`ParadoxScriptSpellcheckerStrategyTest` 的深度加深等，均不涉及已知生产缺陷且已有充分间接/集成兜底，可明确在 `v3.1.1` 归档收口，后续仅在触及对应代码时按需补充。

#### 等级 C：推荐留待 `v3.1.2+` 或单独专题处理

1. **核心 1c — [ParadoxExpressionService.kt:113](../../../src/main/kotlin/icu/windea/pls/lang/resolve/ParadoxExpressionService.kt#L113) `\"` 转义引号下的复杂表达式局部偏移与范围映射**
   - 详见第 2.3 节。前置依赖：设计统一 `rangeInExpression <-> rangeInElement` 映射原语并整体迁移全仓 55 处 `getExpressionOffset` 调用点（建议并入 `[complex-expression-refactor]` 专题）。
2. **`lang` 第 3 部分冻结板块收束（严格遵守只读冻结边界，仅作定位归类）**
   - **`index/`（42 生产 / 22 测试）与 `search/`（71 生产 / 0 独立测试，含暂落位于 `index/` 的 11 个 `*SearchTest`）**：留待 `v3.1.2` 合并索引性能优化及既有测试夹具主题收束方案落地后，再统一补齐 `ParadoxMergedIndexTest`、`ParadoxConstrainedIndexTest`、`ChronicleIndexService` 测试、6 个缺失 `*SearchTest`、`implementations/`、`usages/`、`search/scope/` 与 `ParadoxQuery.onlyMostRelevant`。
   - **`chronicle/`（5 既有测试类）与镜像特征套件（`inlayHints/` 含 14 个传统提示提供器、`evaluators/` 6 测试类、`renderers/` 8 测试类）**：现有测试与 `src/test/testData/chronicle/` 等成套展示夹具继续保持只读冻结，留待后续版本明确测试数据规划后再统筹扩充与加深（包括传统提示提供器与声明式提示的参数化/配置截断深化）。
3. **`lang` 第 3 部分非冻结但明确延后的边缘板块（ADR §6.3.2 第 3 点）**
   - **`data/`（6 生产 / 0 测试）**：包含 `ParadoxDefinitionDataService`、`ParadoxScriptDataResolver`、`ParadoxScriptData`、`ParadoxScriptDataImpl`、`ParadoxScriptDataExtensions`、`ParadoxAnnotatedDataFactory`。其中 `ParadoxDefinitionDataService.kt:7` 带有 `// TODO [review] [api-refactor]`，宜在 `[api-refactor]` 后或同步补测。
   - **`type/`（2 生产 / 0 测试）**：`ParadoxTypeService`、`CwtTypeService`。虽无直接单测，当前经 `ParadoxExpressionServiceTest` 等间接验证；待后续版本按需补建直测。
   - **`psi/` 余项（36 生产 / 1 测试）**：`ParadoxPsiService`（内联/引入/重命名方法已由 `refactoring/inline/` 与 `references/` 测试间接覆盖）、`ParadoxPsiFileService`、`ParadoxPsiTreeChangePreprocessor`、`ParadoxPsiMatchService` 等。
   - **`analysis/` 余项（10 生产 / 6 测试）**：核心调度 `ParadoxAnalysisManager`、`ParadoxAnalysisDataManager`、`ParadoxAnalysisInjectionManager`、`ParadoxAnalysisLifecycleService` 仍缺直接单测（当前主要依赖集成测试间接覆盖）。
   - **`injection/` 边缘分支（4 生产 / 1 测试）**：[ParadoxLanguageInjectionServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/injection/ParadoxLanguageInjectionServiceTest.kt) 已锁定主路径，多层嵌套注入与含转义字符多 shred 边缘留待与核心 1c 协同治理。
   - **`overrides/` 余项（2 生产 / 1 测试）**：[ParadoxOverrideServiceTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/overrides/ParadoxOverrideServiceTest.kt) 已覆盖核心策略与上下文排序，`ParadoxOverrideComparator` 与跨根/`DUPL` 细节可按需补充。
   - **其他零星非冻结余项**：`lang/listeners/`（18 生产 / 1 测试）中的部分文件/索引变更监听器、`lang/resolve/` 少数边缘服务分支及 `config/config/` 轻量配置项，可随后续迭代零散补齐。
4. **其他重型重构、数据集扩充与专题演进**
   - **根级 `tools/` 模块（`icu.windea.pls.tools`）**：规则生成器存在较多历史结构待重构，前置依赖结构改造后再建立对应测试。
   - **`inject/` 生产注入器专题（`injectors/fix/` 4 文件、`injectors/opt/` 5 文件 27 个 `@FieldCache` 类、`injectors/` 根包 9 个具体注入器）**：在 `v3.1.2+` 可作为“IDE 平台升级兼容性字节码守卫测试”专题单独补齐（结合 `ClassPool` 真实类签名校验与镜像隔离验证）。
   - **`A9`（扩充 `vic3` / `hoi4` 本地化 AI 测试数据集）**：[LocalisationAiMatrixTest.kt:204](../../../src/test/kotlin/icu/windea/pls/ai/matrix/LocalisationAiMatrixTest.kt#L204) 已明确留待单独迭代，扩充至与 `stellaris_localisation/` 对齐的脚本支撑与分组语料规模。
   - **`C2` 远期架构重构标记（6 处）**：[lang/_extensions.kt:78](../../../src/main/kotlin/icu/windea/pls/lang/_extensions.kt#L78)、[StellarisTechnologyCardBuilder.kt:169](../../../src/main/kotlin/icu/windea/pls/lang/presentation/StellarisTechnologyCardBuilder.kt#L169)、[ParadoxDefinitionDataService.kt:7](../../../src/main/kotlin/icu/windea/pls/lang/data/ParadoxDefinitionDataService.kt#L7)、[ParadoxDefinitionPresentationService.kt:7](../../../src/main/kotlin/icu/windea/pls/lang/presentation/ParadoxDefinitionPresentationService.kt#L7)（以上 `[api-refactor]`），以及 [ParadoxComplexExpressionCompletionManager.kt:939,946](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/completion/ParadoxComplexExpressionCompletionManager.kt#L939-L947)（`[complex-expression-refactor]`）。
   - **AI ADR 远期功能与底层演进（#1、#3、#7、#8、#9、#10、#11）**：
     - `#1` Provider 列表卡片式 UI 重构；
     - `#3` JDK `HttpClient` 随配置切换/卸载的 `Disposable` 闲置回收（需先评估多 timeout key 积累实况）；
     - `#7` 基于 `ParadoxLocalisationService.resolveRelatedDefinitions` 的反向关联定义上下文；
     - `#8` 基于 `contextLength` 的自适应上下文压缩；
     - `#9` 多模态输入/输出扩展；
     - `#10` `ParadoxLocalisation.Text.flex` 跨游戏图标 `£...£` 结束标记放宽（前置依赖 `ParadoxSyntaxConstraint` 与游戏引擎行为核验）；
     - `#11` `ParadoxRootInfo.Injected` 在生产核心分析链路（`resolveFileInfo`、`SearchScope`、`isEquivalent`）的全面兼容梳理。

---

## 4. 维护者定案与后续执行口径（2026-12-17）

经审阅本报告，维护者对以上等级划分与处置建议正式拍板如下：

1. **等级 A 代码修复（本轮 `v3.1.1` 收尾落实）**：
   - **核心 1a**：修复 [ParadoxParameterSupportFactory.kt:443](../../../src/main/kotlin/icu/windea/pls/lang/resolve/util/ParadoxParameterSupportFactory.kt#L443) 管道符偏移比较扣减 `ParadoxExpressionService.getExpressionOffset(expressionElement)`，并将第 461 行统一改为基于 `expressionElement.startOffset + offset`，补充 `pipeOffset` / `pipeOffset + 1`、无引号对照及 `ParadoxParameterInfoHandlerTest` 边界用例，附 `NOTE 3.1.1` 注释说明。
   - **AI ADR #4**：修复 [JsonService.kt:80](../../../src/main/kotlin/icu/windea/pls/core/data/JsonService.kt#L80) 仅在 `options.prettyPrint` 为 `true` 时赋值 `prettyPrintIndent`，消除 `JsonOptions(prettyPrint = false)` 必抛 `IllegalArgumentException` 的隐患，并在 `JsonServiceTest` 补充往返回归用例。
2. **等级 B 保持现状裁定与说明留痕**：
   - 采纳全部等级 B 建议（含 **核心 1b** 5 个复杂表达式节点引用不覆写 `isReferenceTo`、`SpecialPathService*Test` / `SpecialUrlService*Test` 门控与容错码、低投入 UI 与 `ep/` 边界、AI ADR #2/#5/#6 及 Part 1 极小边缘），并在 `ParadoxIdentifierNode.Reference` KDoc 与 ADR 中补充说明平台定义引用契约。
3. **等级 C 延后与标记调整（修正 `核心 1c` 归属标签）**：
   - **核心 1c**（[ParadoxExpressionService.kt:113](../../../src/main/kotlin/icu/windea/pls/lang/resolve/ParadoxExpressionService.kt#L113) `\"` 转义引号局部偏移映射）：在 `getExpressionOffset` 处添加多行 `TODO [review]` 注释说明其全仓影响与根本成因；**特别约定该注释不绑定 `[complex-expression-refactor]` 标签**（因常规带引号表达式同样受其影响，并不限于复杂表达式场景，具体归属主题留待后续再行确定）。
   - 其余冻结板块（`index/`、`search/`、`chronicle/`、`inlayHints/`、`evaluators/`、`renderers/`）、非冻结边缘余项与远期专题均维持延后至 `v3.1.2+` 或各自独立专题处理。
