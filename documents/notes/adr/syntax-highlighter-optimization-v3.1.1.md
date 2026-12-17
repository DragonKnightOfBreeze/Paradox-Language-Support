# 四门语言 `SyntaxHighlighter` 查表化清理与优化（v3.1.1）

> - 模块：通用基础设施（`icu.windea.pls.core.highlighting`）与四门语言基础设施（`cwt` / `script` / `localisation` / `csv`）
> - 版本：`v3.1.1`
> - 日期：`2026-12-17`
> - 状态：已实施
> - 标签：`highlighting` / `optimization` / `refactoring` / `v3.1.1`
> - 关联文档：[test-improvement-and-coverage-v3.1.1.md](test-improvement-and-coverage-v3.1.1.md)、[report-review-items-3.1.1.md](../reports/report-review-items-3.1.1.md)（`A6 & A7`）

---

## 1. 背景

在 `v3.1.1` 代码审查与测试覆盖度治理（[report-review-items-3.1.1.md](../reports/report-review-items-3.1.1.md) `A6 & A7`）中，核查四门自定义语言（CWT、Paradox Script、Paradox Localisation、Paradox CSV）的词法高亮实现，发现两类可收敛的清理与优化空间：

1. **热路径线性 `when` 分支匹配**：`CwtSyntaxHighlighter`、`ParadoxScriptSyntaxHighlighter`、`ParadoxLocalisationSyntaxHighlighter` 与 `ParadoxCsvSyntaxHighlighter` 均直接实现 `SyntaxHighlighter` 接口，其 `getTokenHighlights(tokenType)` 在编辑器为每个词元上色时高频调用，内部却使用 6 至 27 组分支的线性 `when (tokenType)` 逐项比对。
2. **冗余的 `*HighlighterColorSets` 静态包装文件**：仓内另行维护了 `CwtHighlighterColorSets`、`ParadoxScriptHighlighterColorSets`、`ParadoxLocalisationHighlighterColorSets` 与 `ParadoxCsvHighlighterColorSets` 四个单例对象（各暴露若干 `@JvmField val ... = arrayOf(...)`）。语义引用检索证实，除历史文档外，四个文件的全部代码引用均分别仅来自各自对应的 `*SyntaxHighlighter`，属于没有外部复用需求的冗余中间层。

---

## 2. 目的

1. **热路径查表化与零额外分配**：将四门语言高亮器的 `getTokenHighlights(tokenType)` 改为静态不可变且经 `.optimized()` 优化的 `Map<IElementType, Array<TextAttributesKey>>` 直接查找（`Constants.ATTRIBUTES[tokenType] ?: TextAttributesKey.EMPTY_ARRAY`），在热路径上避免线性分支与任何单元素数组临时分配。
2. **消除冗余文件并内聚常量**：将属性数组映射内聚到各个 `*SyntaxHighlighter` 内部的 `private object Constants`，整体移除四个 `*HighlighterColorSets.kt` 文件及原 `TODO [review] 3.1.1` 标记。
3. **沉淀通用轻量构建器**：在 `icu.windea.pls.core.highlighting` 下提供 `TokenHighlightsBuilder`，统一承载链式声明、构建期数组复用与 `.optimized()` 输出，避免在四个高亮器中重复手写映射构建样板代码。

---

## 3. 候选方案对比

在设计最终方案前，逐一调研并比对了 IntelliJ Platform 及官方语言插件源码中的四种典型实现，以及各文件局部手写 `buildMap` 的做法：

| 方案 | 源码代表 | 映射存储与构建方式 | 热路径行为 | 主要优势与不足 |
| --- | --- | --- | --- | --- |
| **JSON 实例级 `HashMap` + `pack`** | `com.intellij.json.highlighting.JsonSyntaxHighlighterFactory.MyHighlighter` | 继承 `SyntaxHighlighterBase`；每个 `MyHighlighter` 实例持有非静态 `HashMap<IElementType, TextAttributesKey>` 并在实例初始化块 `{ fillMap(...); }` 中填充 | 调用 `SyntaxHighlighterBase.pack(ourAttributes.get(type))` | 每次实例化高亮器都要重复构建 `HashMap`，且 `pack(key)` 在热路径每次非空查询均执行 `new TextAttributesKey[]{key}` 分配单元素数组。 |
| **YAML / Properties 静态映射 + 热路径 `pack`** | `org.jetbrains.yaml.YAMLSyntaxHighlighter`、`com.intellij.lang.properties.PropertiesHighlighterImpl` | 继承 `SyntaxHighlighterBase`；YAML 使用静态 `HashMap<IElementType, TextAttributesKey>`，Properties 通过枚举静态 `elementTypeToComponent` 转查 `TextAttributesKey` | 同样在热路径调用 `SyntaxHighlighterBase.pack(...)` | 映射表已提升为静态常量，避免了实例级重复建表；但映射值仅为单键而非预打包数组，热路径每次查询仍触发 `new TextAttributesKey[]{key}` 堆分配。 |
| **`SyntaxHighlighterBase.safeMap` + `merge` + `companion object`** | `org.intellij.plugins.markdown.highlighting.MarkdownSyntaxHighlighter` | 继承 `SyntaxHighlighterBase`；类上标注 `@Suppress("CompanionObjectInExtension")` 声明 `companion object`，先构建临时 `HashMap` 并调用 `safeMap(...)`，再经 `SyntaxHighlighterBase.merge(keys1, emptyMap())` 生成 `ATTRIBUTES` | 直接查询 `ATTRIBUTES[tokenType]`，未命中再回退处理 | 将数组打包前移至初始化期并消除了热路径分配，但仍有四处缺点：需抑制 `CompanionObjectInExtension` 告警；`merge` 内部额外创建 `HashSet`、`ArrayList` 与 `Map.Entry[]` 并通过 `Map.ofEntries` 生成映射（未统一使用 `.optimized()`）；`pack(map1.get(key), null)` 对每个词元独立分配单元素数组，未能跨词元复用同一键数组；`safeMap` 禁止覆盖且在冲突时打 `LOG.error`。 |
| **各自手写 `buildMap` 局部函数** | （无独立公共组件，四个高亮器各自实现） | 在四个 `*SyntaxHighlighter` 内部分别用 `buildMap` 或局部辅助函数拼接后 `.optimized()` | 直接查询静态 `ATTRIBUTES[tokenType]` | 虽免于新增核心工具类，但四门语言需重复编写单键数组缓存、多键归一化、空数组清理及多组声明复用逻辑，容易退化为反复 `arrayOf(key)` 分配。 |
| **直接实现 `SyntaxHighlighter` + `TokenHighlightsBuilder` + `private object Constants`（采纳）** | `TokenHighlightsBuilder` 与四门语言 `*SyntaxHighlighter` | 保持直接实现 `SyntaxHighlighter`（不继承 `SyntaxHighlighterBase`）；使用 `TokenHighlightsBuilder` 链式声明并在 `private object Constants` 中 `.build()` 产出 `.optimized()` 映射 | `Constants.ATTRIBUTES[tokenType] ?: TextAttributesKey.EMPTY_ARRAY` | 静态不可变映射（Guava `ImmutableMap`）、构建期缓存并复用同键/等价多键数组、热路径零分配、支持后写覆盖与空数组移除、通过 `private object Constants` 天然规避 `CompanionObjectInExtension`，且零重复样板代码。 |

---

## 4. 采用的方案与实现思路

### 4.1 核心构建器 `TokenHighlightsBuilder`

在 `src/main/kotlin/icu/windea/pls/core/highlighting/TokenHighlightsBuilder.kt` 新增 `class TokenHighlightsBuilder`：

- **链式声明与六个 `put` 重载**：所有 `put` 方法均返回 `this`，首参固定为 `key: TextAttributesKey` 或 `keys: Array<out TextAttributesKey>`，第二部分别接收单个 `tokenType: IElementType`、`vararg tokenTypes: IElementType` 与 `tokenSet: TokenSet`。
- **构建期数组缓存与归一化**：构建器内部持有仅在构建期存活的 `singleKeyArrays` 与 `multiKeyArrays` 映射。当多组 `put` 声明指向同一 `TextAttributesKey`（包含传入单元素 `arrayOf(key)` 的情况）时，统一复用同一 `Array<TextAttributesKey>` 实例；当传入多元素 `keys` 数组时，基于键值序列缓存复用并复制隔离外部数组引用，防止调用方后续修改传入数组污染映射。
- **后写覆盖与空数组边界**：对同一 `tokenType` 多次调用 `put` 时采用后写覆盖语义；当传入空 `keys` 数组时，主动从内部映射移除对应 `tokenType`（未映射则跳过），在保持后写覆盖一致性的同时避免映射表中残留无意义的空数组条目。
- **不可变优化输出**：`build()` 调用仓内统一的 `Map<K, V>.optimized()`（委托 `OptimizerFactory.forMap()` 生成 Guava `ImmutableMap`），并与当前构建器快照隔离。

### 4.2 四门语言高亮器改造与类内 `Constants` 收敛

同步改造 `CwtSyntaxHighlighter`、`ParadoxScriptSyntaxHighlighter`、`ParadoxLocalisationSyntaxHighlighter` 与 `ParadoxCsvSyntaxHighlighter`：

- 保持直接实现 `SyntaxHighlighter` 接口，不继承 `SyntaxHighlighterBase`。
- 在各自类内部新增 `private object Constants { val ATTRIBUTES = TokenHighlightsBuilder()...build() }`，`getTokenHighlights(tokenType)` 统一简化为 `return Constants.ATTRIBUTES[tokenType] ?: TextAttributesKey.EMPTY_ARRAY`。
- 删除全部 4 个 `*HighlighterColorSets.kt` 文件及原 `CwtSyntaxHighlighter.kt` 与 `CwtHighlighterColorSets.kt` 上的 `TODO [review] 3.1.1` 注释，并在四个高亮器类上方补充单行 `// NOTE 3.1.1 ...` 注释记录优化取舍与本 ADR 关联。

### 4.3 为何直接传入 `tokenTypes` 而非专设 `TokenSet`

在将分支语句迁入 `TokenHighlightsBuilder` 时，明确选择在高亮器中直接以 `vararg tokenTypes` 传入词元常量，而不是为每组颜色专设一组静态 `TokenSet`（同时保留 `TokenSet` 重载以备不时之需），理由如下：

1. **意图更直观显式**：将词元常量直接按颜色分组列在 `TokenHighlightsBuilder` 链式调用中，阅读 `*SyntaxHighlighter` 本身即可完整掌握“色板键 ↔ 词元集合”的映射全貌，无需在高亮器与外部 `TokenSet` 常量文件之间来回跳转。
2. **与词法/语法 `TokenSet` 职责正交**：现有的 `*TokenSets`（如 `ParadoxScriptTokenSets`）服务于词法分片、语法解析、PSI 查询与注释/空白判别等语言结构契约，而高亮侧按视觉色板键（如 `MARKER`、`OPERATOR`、`INLINE_MATH_OPERATOR`）归类词元，两者划分维度正交，强行复用或绑定同一套 `TokenSet` 会混淆语法结构职责与视觉展示职责。
3. **避免命名污染与额外静态包装对象，且最终仍需拆回 `IElementType`**：为高亮映射专设大量仅被使用一次的 `TokenSet` 常量会造成命名空间膨胀与多余静态对象分配；并且 `TokenSet` 在写入 `Map<IElementType, Array<TextAttributesKey>>` 时最终仍必须通过 `tokenSet.types` 逐一拆回单个 `IElementType` 键，专设 `TokenSet` 并不能省去任何映射条目或运行期查表成本。
4. **保留 `TokenSet` 重载以兼顾扩展性**：`TokenHighlightsBuilder` 仍同时提供了 `put(key, tokenSet)` 与 `put(keys, tokenSet)` 重载，当未来确实存在与视觉高亮边界天然一致的既有 `TokenSet` 时可直接复用。

---

## 5. 影响与验证

### 5.1 影响范围

- **新增生产文件**：`src/main/kotlin/icu/windea/pls/core/highlighting/TokenHighlightsBuilder.kt`。
- **修改生产文件**：`CwtSyntaxHighlighter.kt`、`ParadoxScriptSyntaxHighlighter.kt`、`ParadoxLocalisationSyntaxHighlighter.kt`、`ParadoxCsvSyntaxHighlighter.kt`。
- **删除生产文件**：`CwtHighlighterColorSets.kt`、`ParadoxScriptHighlighterColorSets.kt`、`ParadoxLocalisationHighlighterColorSets.kt`、`ParadoxCsvHighlighterColorSets.kt`。
- **新增测试文件**：`TokenHighlightsBuilderTest.kt`、`CwtSyntaxHighlighterTest.kt`、`ParadoxScriptSyntaxHighlighterTest.kt`、`ParadoxLocalisationSyntaxHighlighterTest.kt`、`ParadoxCsvSyntaxHighlighterTest.kt`。

### 5.2 兼容性与验证

- 四门语言的词元到 `TextAttributesKey` 映射结果与重构前完全一致，不影响任何 `ColorSettingsPage`、语义注解器（`SyntaxAnnotator`）或下游高亮测试行为。
- 通过 `TokenHighlightsBuilderTest` 验证全部 6 个 `put` 重载、同键多组声明合并与单键/多键数组实例复用、同词元后写覆盖、空 `keys` 数组移除/跳过边界及 `build()` 不可变优化映射特性。
- 通过四个 `*SyntaxHighlighterTest` 轻量冒烟测试验证高亮词法器构造、代表性词元返回预期非空属性，以及空白与未映射节点安全返回 `TextAttributesKey.EMPTY_ARRAY`。
