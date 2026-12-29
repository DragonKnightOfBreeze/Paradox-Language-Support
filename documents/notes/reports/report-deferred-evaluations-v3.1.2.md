# 报告：待评估与后续改进事项汇总（v3.1.2）

> - 版本：`v3.1.2`
> - 日期：`2026-12-29`
> - 状态：已归档
> - 目标定位：`v3.1.2` 发版前遗留评估与跨版本衔接盘点
> - 核查范围：[roadmap/v3.1.2.md](../roadmap/v3.1.2.md)、3 份 `v3.1.2` ADR、2 份 `v3.1.2` 专题报告、2 份关联提案及直接对应的源码 `TODO` 与测试注释

## 概述

本报告汇总 `v3.1.2` 正式发版前明确留待后续评估、暂缓实施或尚未纳入本版本的事项，并剔除已在 `v3.1.2` 内完全闭环的改动以及明确不列入待办的历史杂项（如本地备份分支与既有空目录检查结果）。

对于已归入 [v3.1.3.md](../roadmap/v3.1.3.md) 至 [v3.5.x.md](../roadmap/v3.5.x.md) 等后续版本摘要的 `v3.1.1` 历史延后项，本报告仅在边界说明中标注归属，不重复展开。

## 事项总览

以下事项共 10 项，按主题分为 4 组：

### 测试数据与语义解析

| 事项 | 来源 | 当前状态与暂缓原因 | 建议归属 |
| :--- | :--- | :--- | :--- |
| 第 4 类 `chronicle/` 展示快照 | [test-improvement-and-data-cleanup-v3.1.2.md](../adr/test-improvement-and-data-cleanup-v3.1.2.md)（分层决策、实施状态汇总） | 暂不纳入 `v3.1.2`，维持既有展示快照目录只读冻结，避免无明确收益的结构震荡 | 后续小版本或按需重评 |
| `ParadoxScriptDataResolver` 默认 `conditional = false` 语义评估 | [test-improvement-and-data-cleanup-v3.1.2.md](../adr/test-improvement-and-data-cleanup-v3.1.2.md)（缺陷 #1、待评估提示与复核结论）与 [roadmap/v3.1.2.md](../roadmap/v3.1.2.md)（Subtask 2） | 经核查，`ParadoxTechnologyService`、`ParadoxBaseDefinitionDataProvider` 与 `ParadoxRootMetadataUtil` 涉及的场景通常不应也不能使用条件化块，对真实游戏与模组无实际影响 | 后续小版本（出现真实需求时再重评） |

### 内嵌提示预览与校验

| 事项 | 来源 | 当前状态与暂缓原因 | 建议归属 |
| :--- | :--- | :--- | :--- |
| 传统 `InlayHintsProvider` 预览偏移映射替代方案 | [report-inlay-hints-preview-injection-v3.1.2.md](report-inlay-hints-preview-injection-v3.1.2.md)（候选方案对比）与 [test-improvement-and-data-cleanup-v3.1.2.md](../adr/test-improvement-and-data-cleanup-v3.1.2.md)（后续评估和改进） | 目标平台 `IU-2026.3` 无传统预览标记剥离钩子；伪注释破坏词法，语义锚点键分散维护成本，代码注入拦截过于脆弱，构建期剥离脚本复杂度高于收益；现维持 `{providerId}.{offset}` + 双语 `preview{,_zh}.properties`（42 项，其中 12 项逐字重复）并由 `PreviewOffsetAnchorTest` 兜底 | 长期演进（随平台大版本升级重评） |
| `ParadoxScopeContextInfoHintsProvider` 迁移至声明式 API | [report-inlay-hints-preview-injection-v3.1.2.md](report-inlay-hints-preview-injection-v3.1.2.md)（14 个传统 Provider 能力分布、候选方案对比） | 14 个传统 Provider 中唯一可在不损失图标与片段级颜色前提下无损迁移至 `DeclarativeInlayHintsProvider` 的实现；当前暂缓以保持传统架构统一并避免单独拆分例外路径 | 后续小版本或待决策 |
| `PreviewOffsetAnchorTest` 静态与动态校验盲区 | [ParadoxHintsPreviewResourcesTest.kt](../../../src/test/kotlin/icu/windea/pls/lang/codeInsight/hints/ParadoxHintsPreviewResourcesTest.kt#L216-L219)（提交 `a6c510b1d2`、`621a39809c`） | 当前仅验证偏移落在候选 PSI 的 `endOffset` 集合内且资源键一致，不校验文案是否挂错同类型元素、`preview_zh.properties` 文案语义或真实 `collectFromElement` 条件 | 后续小版本（随预览或 Provider 改动按需加固） |
| `ParadoxModifierPresentableNameHintsProvider` 复用 `ParadoxModifierManager.getPresentableNames` | [ParadoxModifierPresentableNameHintsProvider.kt](../../../src/main/kotlin/icu/windea/pls/lang/codeInsight/hints/script/ParadoxModifierPresentableNameHintsProvider.kt#L44)（既有 `TODO 3.1.0+`） | `v3.1.2` 第 2 类仅补齐 `collectForPreview`，未调整 `collectFromElement` 的既有查询实现；属于跨版本既有重构候选 | 后续小版本或并入 [v3.4.x.md](../roadmap/v3.4.x.md) API 规范化 |

### 仓库配置、行尾与空白

| 事项 | 来源 | 当前状态与暂缓原因 | 建议归属 |
| :--- | :--- | :--- | :--- |
| 三层行尾配置对齐（`.editorconfig` / `.gitattributes` / Git `core.autocrlf`） | [writing-guidelines-v3.1.2.md](../adr/writing-guidelines-v3.1.2.md)（后续评估和改进）与 [report-eol-and-whitespace-config-v3.1.2.md](report-eol-and-whitespace-config-v3.1.2.md)（结论摘要、成因总结） | `v3.1.2` 仅修复 `.gitattributes` 中无效属性 `eof=lf` 与 `.opencode/**` 路径规则（`868e006b5c`），未扩展规则至 `*.md` / `*.kt`，未改动 `.editorconfig`，亦未对工作区执行批量行尾转换 | 后续小版本或待决策 |
| 存量尾随空格清理 | [report-eol-and-whitespace-config-v3.1.2.md](report-eol-and-whitespace-config-v3.1.2.md)（工作区分布统计、关键分布明细） | 合计 28 份受管文本文件（121 行），集中于 Markdown（26 份、115 行，含 4 份自动生成统计报告、31 行），另有 `.github/workflows/auto-assign.yml`（5 行）与 `src/{main,test}/resources/`（1 份、1 行）；因 `.editorconfig` 对 `[*.md]` 豁免且无语义影响，暂缓批量清理 | 后续小版本或待决策 |

### 关联架构重构提案

| 事项 | 来源 | 当前状态与暂缓原因 | 建议归属 |
| :--- | :--- | :--- | :--- |
| `core` 策略接口体系规范与重构 | [core-strategy-refactor.md](../proposals/core-strategy-refactor.md)（既有策略的重命名与重构候选、待进一步探讨的问题）与 [roadmap/v3.1.2.md](../roadmap/v3.1.2.md)（次要任务） | 明确不纳入 `v3.1.2` 代码实施；候选含 `EscapePattern` → `TextEscaper`、`ColorPattern` → `ColorFormat`/`ColorCodec`、`QuotePattern` → `TextQuoter`（波及 `src/main/gen/` 生成代码）与 `OptimizerFactory` → `Optimizers`；精确方法名、`create(...)` 归宿及分批节奏尚待敲定 | 待决策（可拆为后续中/小版本，优先评估改动面小的 `OptimizerFactory` 与 `EscapePattern`） |
| `TextValidator` 引入与语义层文本校验重构 | [text-validator-refactor.md](../proposals/text-validator-refactor.md)（重构分层规划、待进一步探讨的问题）与 [roadmap/v3.1.2.md](../roadmap/v3.1.2.md)（次要任务） | 明确不纳入 `v3.1.2` 代码实施；拆为第一层 API 形态重构与第二层实现细节完善/存量迁移（涉及严格级排除 `$` 与 200+ 处 `isParameterized()` 守卫盘点）；`fun interface` 与入参可空性、三档尺度签名与互斥约束、以及 `$` 收敛边界尚待敲定 | 待决策（可与 `core-strategy-refactor.md` 衔接，优先推进第一层 API 迁移） |

## 边界说明与排除项

- `roadmap/v3.1.2.md` 次要任务中的「BUG 修复」开放项属于本版本延伸修复占位，非独立跨版本评估项，发版收口前需确认是否已无新增缺陷并决定结案勾选。
- `workflow-and-maintenance-tools-v3.1.2.md` 中保留 `DESCRIPTION.md` 单文件与仅保留 2 项纯检查脚本均属已决取舍，无新增遗留待评估项。
- `ParadoxExpressionService.getExpressionOffset` 与 `getExpressionRangeInExpression` 的 `\"` 转义引号偏移映射源自 `v3.1.1`（见 [report-deferred-evaluations-v3.1.1.md](report-deferred-evaluations-v3.1.1.md)），已归入 [v3.4.x.md](../roadmap/v3.4.x.md)，不在此重复立项。
- `v3.1.1` AI 模块重构延后项已归入 [v3.1.3.md](../roadmap/v3.1.3.md)，不在此重复立项。
- `ParadoxTextValidator.kt:50` 与 `ParadoxResolutionTextValidator.kt:52` 的 `// TODO 3.1.1+ add more methods on demand` 已被 `text-validator-refactor.md` 吸收覆盖。
- 已明确不做清理的本地备份分支与 `scripts/check/check_empty_dirs.py` 报告的空目录不在本报告待办范围内。

## 修订记录

- `2026-12-29`：汇总 `v3.1.2` 发版前留待后续评估与改进的事项，并明确跨版本衔接与排除边界。
