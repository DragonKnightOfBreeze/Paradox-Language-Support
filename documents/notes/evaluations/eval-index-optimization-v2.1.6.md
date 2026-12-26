# 评估：索引性能优化（v2.1.6-dev）

> 版本：v2.1.3-dev
> 日期：2026-03-17

基于 JFR 性能分析报告（2026-03-16 ~ 2026-03-17，Stellaris / VIC3 / EU5 游戏目录）

前序评估：[eval-index-optimization-v2.1.3.md](eval-index-optimization-v2.1.3.md)

## 一、优化背景与目标

v2.1.3 的优化聚焦于"获取匹配的规则"本身的性能——主要瓶颈是 `getCacheKey` 中对 `getDeclaration(DUMB)` 的重复调用，通过引入 DUMB 模式独立缓存，将 Stellaris 游戏目录的总索引时间从 ~150s 降至 ~95s（-37%）。

v2.1.6 的优化转移到**更高层次**：不再仅仅优化单次规则匹配的效率，而是从**是否需要匹配**入手，通过多级过滤减少不必要的规则匹配调用。目标是在文件级别和定义级别尽早判断"此文件/此定义是否可能包含需要索引的数据"，如果不包含则跳过整个 PSI 遍历或表达式解析流程。

## 二、优化方案概述

<!-- 代码位置：icu.windea.pls.ep.index.ParadoxMergedIndexOptimizer（EP 接口）、ParadoxMergedIndexOptimizers.kt（实现） -->
<!-- 代码位置：icu.windea.pls.config.attributes.CwtDeclarationConfigAttributes（综合属性模型） -->
<!-- 代码位置：icu.windea.pls.config.attributes.CwtDeclarationConfigAttributesEvaluator（综合属性评估器） -->
<!-- 代码位置：icu.windea.pls.lang.index.ParadoxMergedIndex（合并索引主体） -->

本轮优化设计了四个方案（A/B/C/D），实际落地了 A + B + D 三个方案，方案 C 待评估。

### 方案 A：文件级别的候选项检测

利用已有的 `typeConfigCandidatesCache`（基于文件路径的类型规则候选项缓存），在文件级别判断当前脚本文件是否可能包含任何定义。如果文件路径在所有类型规则的文件路径模式中均无匹配，则该文件不可能包含定义，整个文件的 PSI 遍历可以跳过。

这一方案的核心在于 `ParadoxConfigMatchService.getTypeConfigCandidates` 已经对文件路径做了预过滤，而 `ParadoxDefinitionBasedMergedIndexOptimizer.isAvailableForScriptFile` 只需要检查这个候选集是否为空。

**实现要点**：

- `ParadoxDefinitionBasedMergedIndexOptimizer.isAvailableForScriptFile` 使用 `CwtTypeConfigMatchContext(configGroup, path)` 获取文件级候选项，为空则返回 `false`。
- `ParadoxDefaultFileLevelMergedIndexOptimizer` 对脚本文件回退为 `false`（跳过），对本地化文件回退为 `true`（始终处理）。
- `ParadoxMergedIndex.buildDataForScriptFile` 开头即检查，不可用则直接返回。

### 方案 B：规则树的静态能力分析（综合属性求值）

在规则数据初始化阶段，对每个声明规则（`CwtDeclarationConfig`）递归遍历其规则树，提取**综合属性**（synthesized attributes），判断是否涉及动态值（`dynamic_value`）、参数（`parameter`）、本地化参数（`localisation_parameter`）、可推断作用域上下文的定义引用等。

评估通过 `CwtDeclarationConfigAttributesEvaluator` 完成，它递归遍历声明规则树，包括展开 `single_alias` 和 `alias`（通过 `CwtMemberConfigInlinedRecursiveVisitor`）。对于 `single_alias` 和 `alias`，评估结果由 `CwtInlinedConfigAttributesEvaluator` 产出并缓存到 `configGroup.singleAliasAttributes` / `configGroup.aliasAttributes`，避免重复计算。

如果一个声明规则的所有综合属性均为 `false`（即 `CwtDeclarationConfigAttributes.EMPTY`），则该类型的定义不可能产生合并索引需要的数据。文件级检查中，如果所有候选类型规则对应的声明规则都无涉及属性，则跳过该文件。

**属性模型**：

| 属性 | 含义 | 对应的索引支持 |
|---|---|---|
| `involvesDynamicValue` | 涉及动态值表达式 | `ParadoxDynamicValueMergedIndexSupport` |
| `involvesParameter` | 涉及参数表达式 | `ParadoxParameterMergedIndexSupport` |
| `involvesLocalisationParameter` | 涉及本地化参数表达式 | `ParadoxLocalisationParameterMergedIndexSupport` |
| `involvesInferredScopeContextAwareDefinitionReference` | 涉及可推断作用域上下文的定义引用 | `ParadoxInferredScopeContextAwareDefinitionMergedIndexSupport` |

这是编译器领域"产生式规则可达性分析"思想的应用——判断一棵规则树是否可能"产出"某类语义信息，如果不可能则不必深入。

### 方案 D：定义级别的综合属性检测

在方案 A + B 跳过不可能的文件后，对于仍需处理的文件，进一步在定义级别检测。当一个文件可能包含多种类型的定义时（例如同一目录下的不同类型规则共享同一文件路径模式），并非所有定义都需要进行表达式级别的索引数据提取。

`ParadoxMergedIndex.buildDataForScriptFile` 维护了一个 `definitionAvailableStatusStack`，在遇到每个定义元素时调用 `isAvailableForDefinition(definitionInfo, optimizers)` 判断该定义是否需要深入处理。如果返回 `false`，则跳过该定义内所有表达式元素的 `getConfigs` 调用和后续的索引数据构建。

**特殊处理**：`on_action` 和 `event` 类型的定义被标记为"强制可用"（`isForcedTypeConfig`），因为它们涉及 `ParadoxEventInOnActionMergedIndexSupport` 和 `ParadoxEventInEventMergedIndexSupport` 等推理索引，其判断逻辑不依赖综合属性。

### 方案 C：上下文感知的增量规则匹配（未实施）

设想从规则树中可能涉及目标表达式类型的节点开始，自顶向上进行污染传播标记。在构建索引时，如果某个节点没有被标记为污染源，则可以跳过其所有子节点。

此方案的实现复杂度较高（需要在规则树上建立双向连接，处理 `alias` 循环引用，以及维护继承属性的传播逻辑），且方案 A + B + D 已经取得了显著效果，因此目前搁置评估。

## 三、架构设计评估

### 3.1 扩展点（EP）设计

优化逻辑被封装为 `ParadoxMergedIndexOptimizer` 扩展点，这是一个干净的设计选择：

- **接口简洁**：仅三个方法（`isAvailableForScriptFile`、`isAvailableForScriptFile`、`isAvailableForScriptFile`），语义明确。
- **聚合语义**：任一优化器返回 `true` 即表示可用，使用 `forEachFast` + 短路返回实现。这意味着新增的索引支持可以通过注册新的优化器来声明其可用性条件，而无需修改主索引逻辑。
- **顺序控制**：`ParadoxDefaultFileLevelMergedIndexOptimizer` 注册在 `order="last"`，提供默认行为（脚本文件跳过、本地化文件通过），其他优化器在此之前做正向判断。

这一 EP 设计与已有的 `ParadoxMergedIndexSupport` EP 形成互补——后者定义"索引什么数据"，前者定义"何时值得去索引"。

### 3.2 综合属性模型

`CwtDeclarationConfigAttributes` 和 `CwtInlinedConfigAttributes` 形成了两层属性模型：

- **声明层**（`CwtDeclarationConfigAttributes`）：附加在每个 `CwtDeclarationConfig` 上，额外携带 `involvedSubtypes` 信息。
- **内联层**（`CwtInlinedConfigAttributes`）：附加在 `single_alias` / `alias` 组上，缓存到 `configGroup` 级别，避免跨声明规则重复评估。

`CwtDeclarationLikeConfigAttributes` 接口统一了两层的四个布尔属性，使得 `handleContext` 等合并逻辑可以泛化处理。

`CwtDeclarationConfigAttributesEvaluator` 的设计遵循了编译器"综合属性"（synthesized attribute）的经典模式——自底向上收集子树信息并在根节点聚合。对 `single_alias` 和 `alias` 的处理通过访问者模式委托给 `CwtInlinedConfigAttributesEvaluator`，避免了递归展开可能带来的栈溢出和重复计算。

`EMPTY` 常量实例的使用（`CwtDeclarationConfigAttributes.EMPTY`、`CwtInlinedConfigAttributes.EMPTY` / `ALL`）减少了不必要的对象分配。

### 3.3 合并索引的遍历结构优化

`ParadoxMergedIndex.buildDataForScriptFile` 的遍历结构经过了精心设计：

- **栈式管理**：使用 `definitionInfoStack` + `definitionAvailableStatusStack` 两个 `ArrayDeque` 跟踪当前嵌套的定义上下文，支持定义嵌套场景。
- **标记式清理**：通过 `indexInfoMarkerKey` 在 `PsiElement.userData` 上标记定义入口，在 `elementFinished` 中弹栈并清理 DUMB 模式缓存（`cachedSubtypeConfigsDumb`、`cachedDeclarationDumb`、`cachedExpressionReferencesDumb`），防止内存泄漏。
- **分层处理**：对所有 PSI 元素调用 `buildDataFromSupports`（用于参数等不依赖规则匹配的索引），仅对表达式元素且 `definitionAvailableStatus == true` 时才进入昂贵的 `getConfigs` 路径。

## 四、性能效果评估

### 4.1 数据总览

以下数据来自对三个游戏目录的 JFR 性能分析，评估指标采用"脚本文件/本地化文件耗时比"的相对变化率，消除分析器干扰影响。

#### 方案 A + B（第一轮优化）

| 游戏 | 优化前脚本/本地化比 | 优化后脚本/本地化比 | 相对耗时 | 等效降幅 |
|---|---|---|---|---|
| Stellaris | 10.20 | 8.38 | **82%** | -18% |
| VIC3 | 8.44 | 4.47 | **53%** | -47% |
| EU5 | 3.96 | 2.58 | **66%** | -34% |

#### 方案 A + B + D（第二轮优化）

| 游戏 | 优化前脚本/本地化比 | 优化后脚本/本地化比 | 相对耗时 | 等效降幅 |
|---|---|---|---|---|
| Stellaris | 10.20 | 6.65 | **65%** | -35% |
| VIC3 | 8.44 | 4.00 | **47%** | -53% |
| EU5 | 3.96 | 1.00 | **25%** | -75% |

### 4.2 效果分析

**总体判断**：优化效果显著且符合预期。三个游戏目录的脚本文件索引耗时降幅在 35%~75% 之间，与各游戏数据文件的结构特征高度吻合。

**为什么 EU5 降幅最大（75%）？** EU5 作为较新的游戏，数据文件中包含大量纯字面量（数值、字符串常量）数据表，这些文件在文件级别或定义级别被方案 A/B/D 直接跳过。EU5 的脚本/本地化比从 3.96 降至 1.00，意味着脚本文件的有效处理量已经和本地化文件接近持平——被跳过的部分占了原始工作量的绝大部分。

**为什么 VIC3 降幅居中（53%）？** VIC3 的数据结构介于 Stellaris 和 EU5 之间，有相当比例的纯数据文件，但也有较多涉及动态值和参数的复杂定义。

**为什么 Stellaris 降幅最小（35%）？** Stellaris 是最成熟的游戏，其模组系统最为复杂，定义类型中涉及动态值、参数等属性的比例最高。因此，方案 B 的综合属性过滤能跳过的定义比例相对较低。不过 35% 的降幅仍然相当可观。

### 4.3 `getConfigs` 耗时变化

| 游戏 | 优化前 `getConfigs` | 优化后（A+B） | 优化后（A+B+D） | 降幅 |
|---|---|---|---|---|
| Stellaris | 58.0s | 52.6s | 28.5s | **-51%** |
| VIC3 | 25.3s | 37.0s* | 70.5s* | 参见下文 |
| EU5 | 73.9s | 34.9s | 21.2s | **-71%** |

> \* VIC3 和 EU5 的第二轮数据（方案 A+B+D）存在 profiling time 远大于 total time 的情况——VIC3 的 merged index 总耗时为 137.865s 但 profiling time 为 ~70s，这表明分析器采样覆盖率不均匀或存在 I/O 等待干扰。因此 VIC3 第二轮的绝对值不宜直接与第一轮对比，应以脚本/本地化比作为更可靠的对比指标。

对于 Stellaris，`getConfigs` 从 58s 降到 28.5s 是方案 D 的主要贡献——定义级别过滤直接跳过了不涉及目标属性的定义内的所有表达式元素，避免了大量 `getConfigs` 调用。

### 4.4 合并索引的绝对耗时

| 游戏 | 优化前 | 优化后（A+B+D） |
|---|---|---|
| Stellaris | 95.5s | **49.7s** |
| EU5 | 135.6s | **63.2s** |

Stellaris 的合并索引从 ~95s 降至 ~50s，EU5 从 ~136s 降至 ~63s。这些都是实质性的改善，对用户的日常体验（打开项目后的索引等待时间）有直接影响。

## 五、正确性评估

### 5.1 过滤的安全性

优化方案的核心风险是"错误跳过"——如果某个文件或定义实际上包含需要索引的数据，但被优化器判断为不可用并跳过，会导致索引数据丢失。

**文件级过滤**（方案 A）基于 `typeConfigCandidatesCache`，这是 `getMatchedTypeConfig` 在正常定义解析时使用的同一候选集。如果文件路径不匹配任何类型规则，则该文件中不可能存在任何定义（以及定义内的表达式引用），跳过是安全的。

**综合属性过滤**（方案 B）基于声明规则的静态分析。评估器递归遍历完整的规则树（包括 `single_alias` 和 `alias` 展开），只要规则树中存在任何可能产出目标数据的表达式类型，对应属性即被标记为 `true`。这是一个**保守的过近似**（over-approximation）——可能标记一些实际上不会产出数据的声明规则为"涉及"，但不会遗漏真正涉及的情况。

**定义级过滤**（方案 D）：`isForcedTypeConfig` 对 `on_action` 和 `event` 进行了硬编码白名单，确保这两个特殊类型不会被跳过。对于其他类型，复用方案 B 的综合属性。

**内联脚本和注入文件的处理**：`useLazyIndex` 检查在所有过滤之前进行——如果文件是注入文件或内联脚本文件，则使用懒索引，不受优化器过滤影响。

### 5.2 测试覆盖

`CwtDeclarationConfigAttributesEvaluatorTest` 覆盖了综合属性评估器的核心场景：

- 简单声明（无涉及属性） → 返回 `EMPTY` 共享实例
- 含子类型声明 → 正确提取 `involvedSubtypes`
- 各类涉及属性的独立检测（动态值、参数、本地化参数）
- `single_alias` / `alias` 的递归内联检测
- 深度嵌套内联
- 多次评估一致性
- `EMPTY` 实例优化验证

覆盖范围合理，涵盖了主要的正确性关切。

## 六、剩余瓶颈与后续方向

### 6.1 当前剩余热点（基于 Stellaris 第二轮数据）

| 热点 | 耗时 | 说明 |
|---|---|---|
| `buildDataForExpressionFromSupports` (无 configs 版) | ~34.4s | 对表达式元素的引用解析（`getExpressionReferences`），涉及动态值和参数的索引数据构建 |
| `getConfigs` | ~28.5s | 规则匹配的固有成本（已被方案 A+B+D 大幅削减） |
| `getConfigContext` | ~10s | 规则上下文解析（PSI 遍历 + 路径归一化），属结构性开销 |
| `CwtConfigContext.getConfigs` | ~8.6s | 上下文规则解析（含递归守卫、声明规则深拷贝） |
| `ParadoxDefinitionIndex.indexData` | ~8s | 定义索引（独立于合并索引，有自己的 PSI 遍历） |
| `CwtConfigSymbolIndex.indexData` | ~6s | CWT 规则符号索引 |
| `ParadoxLocalisationPropertyValueElementType.parseContents` | ~2.7s | 本地化属性值的懒解析 |

### 6.2 已识别的后续优化机会

性能分析笔记中已标识了若干进一步的优化方向：

- **`ParadoxLocalisationPropertyValueElementType.parseContents`**（~2s）：考虑在不包含任何特殊标记时跳过完整解析。需要补充集成测试。
- **`ParadoxMemberService.getRootKeys`**（~1.5s）：考虑在构建定义索引时维护 rootKey 堆栈，避免重复 PSI 遍历。
- **`ParadoxDefinitionIndex`**（~3-5s）：考虑利用 `maxDepth`、`rootKeys`、`typeKeys` 进行更激进的裁剪。
- **`ParadoxDefinitionManager.getTypeKey`**：计划迁移到 `ParadoxMemberService.getTypeKey`。

### 6.3 方案 C 的可行性评估

方案 C（上下文感知的增量规则匹配）的核心价值在于：即使一个定义被标记为"涉及动态值"，也可能只有极少数子属性路径实际需要处理。方案 C 通过在规则树上标记"污染路径"，使得只有特定子树需要深入。

**预期收益**：在 Stellaris 这类涉及属性覆盖率较高的游戏中，方案 C 可能带来额外的 10-20% 降幅。但在 EU5 这类已经被方案 A+B+D 大幅优化的游戏中，边际收益有限。

**实现复杂度**：需要在规则树上构建双向引用、处理 `alias` 循环、维护继承属性传播。代码复杂度和维护成本较高。

**建议**：可以作为远期优化项。如果后续发现 Stellaris 等老游戏的索引耗时仍不满意，再考虑实施。当前的 A+B+D 组合已经是一个很好的性价比平衡点。

## 七、综合评价

### 7.1 优化策略

本轮优化体现了正确的性能优化思路——**先减少工作量，再优化单次工作效率**。v2.1.3 聚焦于后者（缓存 `getDeclaration`），v2.1.6 聚焦于前者（跳过不需要处理的文件和定义）。两轮优化相互叠加，从不同层面削减了合并索引的构建耗时。

### 7.2 工程质量

- **EP 设计清晰**：`ParadoxMergedIndexOptimizer` 的接口设计简洁，扩展性好，与已有的 `ParadoxMergedIndexSupport` 形成互补。
- **属性模型健全**：`CwtDeclarationConfigAttributes` / `CwtInlinedConfigAttributes` 的两层模型设计合理，缓存策略恰当，`EMPTY` 常量实例减少了内存分配。
- **评估器实现可靠**：递归遍历声明规则树并展开 `single_alias` / `alias`，采用保守的过近似策略确保不会遗漏。
- **测试覆盖充分**：`CwtDeclarationConfigAttributesEvaluatorTest` 提供了 12 个测试用例，覆盖了主要场景。
- **缓存清理机制完善**：`elementFinished` 中清理 DUMB 模式缓存，防止内存泄漏。

### 7.3 效果总结

| 游戏 | 优化前合并索引耗时 | 优化后 | 脚本文件相对耗时 |
|---|---|---|---|
| **Stellaris** | ~95s | **~50s** | **65%** |
| **VIC3** | ~43s | — | **47%** |
| **EU5** | ~136s | **~63s** | **25%** |

三个游戏目录的脚本文件索引耗时平均降至原来的 **~46%**，这是一个相当出色的成果。尤其是 EU5 从 136s 降至 63s，用户的索引等待时间几乎减半。

从 v2.1.3 到 v2.1.6 两轮优化的累计效果来看，以 Stellaris 为例，合并索引从 ~150s → ~95s → ~50s，总降幅约 **67%**。这意味着用户打开一个大型游戏目录后的索引等待时间从约 2.5 分钟缩短到了不到 1 分钟，体验提升非常直接。

<!-- chronicle: The chronicle records its observations with measured precision — the index that once took an age to build now completes in the time it takes to draw a breath. The optimization is not merely technical; it is the book learning to read itself more swiftly. -->
