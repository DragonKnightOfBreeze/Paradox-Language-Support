# 开发路线

## 概述

此文档作为项目版本路线的总览索引，汇总后续暂定规划、当前进行中版本与已发布版本的演进记录。

备注：
- 此文档相比想法记录笔记（[ideas.md](ideas.md)）更加规范，相比面向用户的更新日志（[CHANGELOG.md](../../CHANGELOG.md)）拥有更多面向开发者的工程细节、重构项与分析决策链接。
- 具体版本的详细任务拆解与实施进度（或暂定版本的轻量摘要）统一维护在 [`roadmap/`](roadmap/) 下，不在本文档重复维护正文。
- 跨版本或尚未排期的专题设计与重构草案统一维护在 [`proposals/`](proposals/) 中（全量目录参见 [proposals.md](proposals.md)），实施落地后沉淀为 [`adr/`](adr/)（参见 [adr.md](adr.md)）。
- 版本迭代围绕单主题与演进时机动态组织，中版本通常在“清理/整理/重构”与“完备性里程碑”之间推进，小版本用于后续评估、延伸与打磨，暂定规划的范围与顺序不作硬性锁定。

元数据与格式约定见 [写作指南](guidelines/writing.md)。

## 版本路线

### 后续规划

以下为后续暂定版本与未确定具体中版本号的独立专题摘要，具体实现方案与细节以对应提案为准：

| 版本 | 状态 | 概述 | 详细路线 |
| :--- | :--- | :--- | :--- |
| **`v3.1.3`** | 计划中 | 延续 AI 模块后续评估与改进事项，按优先级收口实用打磨项 | [roadmap/v3.1.3.md](roadmap/v3.1.3.md) |
| **`v3.2.x`** | 计划中 | 合并索引线程本地上下文改造，以及基于剖析结果的索引、内存与热路径性能优化 | [roadmap/v3.2.x.md](roadmap/v3.2.x.md) |
| **`v3.3.x`** | 计划中 | 插件设置体系重设计、`Options`/`EP` 边界收敛、外部工具集成与图片处理收尾，以及零散功能完善 | [roadmap/v3.3.x.md](roadmap/v3.3.x.md) |
| **`v3.4.x`** | 计划中 | 核心 API 规范化（`select` / `search` / `presentation` / `visualization`）、`Data API`、通用图模型解耦与跨模块引号偏移重构 | [roadmap/v3.4.x.md](roadmap/v3.4.x.md) |
| **`v3.5.x`** | 计划中 | 规则文件（CWT）QoL 增强、检查器与导航体验优化，以及低风险规则冲突与语法小修 | [roadmap/v3.5.x.md](roadmap/v3.5.x.md) |
| **`v3.6.x`** | 计划中 | 内联定义初步支持：存根索引、`inlineDefinitionInfo`、`definitionLightElement` 与基础导航/重命名语义 | [roadmap/v3.6.x.md](roadmap/v3.6.x.md) |
| **`v3.x`** | 计划中 | 复杂表达式体系重构：迁入 `icu.windea.pls.expression` 分层重写，并衔接 Jomini 本地化命令高级语义支持 | [roadmap/v3.x-complex-expressions.md](roadmap/v3.x-complex-expressions.md) |
| **`v3.x`** | 计划中 | 前缀标签匹配：扩展规则选项与匹配语义（如 `#263`），视调研结论评估词法与语法改造 | [roadmap/v3.x-prefix-tag-match.md](roadmap/v3.x-prefix-tag-match.md) |
| **`v3.x`** | 计划中 | 高级宏展开与求值：`inline_script`、`scripted_trigger/effect`、定义注入合并展开与 `script_value` 数值求值 | [roadmap/v3.x-macro-expansion-and-evaluation.md](roadmap/v3.x-macro-expansion-and-evaluation.md) |

### 版本记录

| 版本 | 状态 | 周期 | 概述 | 详细路线 |
| :--- | :--- | :--- | :--- | :--- |
| **`v3.1.2`** | 已完成 | `2026-12-22 ~ 2026-12-29` | AI 代理、GitHub 与工程写作规范工作流完善，测试用例与测试数据继续完善 | [roadmap/v3.1.2.md](roadmap/v3.1.2.md) |
| **`v3.1.1`** | 已完成 | `2026-12-01 ~ 2026-12-18` | AI 模块轻量化重构落地、测试体系治理与覆盖率提升、语法高亮查表优化、CI 偶发抖动治理、许可证合规细节修订 | [roadmap/v3.1.1.md](roadmap/v3.1.1.md) |
| **`v3.1.0`** | 已完成 | `2026-11-19 ~ 2026-12-01` | 清场换代：GPL-3.0 许可证迁移、IDEA 2026.3 (`263`) 与 Kotlin 2.4 基线升级、维护者文档架构重整、`.agents/` 与首批 Skill 落地 | [roadmap/v3.1.0.md](roadmap/v3.1.0.md) |
| **`v3.0.7`** | 已完成 | `2026-11-24 ~ 2026-11-24` | 紧急修复：兼容 Stellaris 4.6+ `common/name_lists` 移除 UTF-8 BOM 后的编码检查规范 | [roadmap/v3.0.7.md](roadmap/v3.0.7.md) |
| **`v3.0.6`** | 已完成 | `2026-11-04 ~ 2026-11-19` | 规则匹配与本地化命令修复、`Options` 体系、图片缓存/动作/图表异步化隔离、发布工作流解耦 | [roadmap/v3.0.6.md](roadmap/v3.0.6.md) |
| **`v3.0.5`** | 已完成 | `2026-10-13 ~ 2026-11-03` | 维护者笔记结构整理、轻量推流重构、命令行与图片处理隔离优化、JMH 微基准测试 | [roadmap/v3.0.5.md](roadmap/v3.0.5.md) |
| **`v3.0.4`** | 已完成 | `2026-09-30 ~ 2026-10-07` | 片段匹配初步支持、`WildcardAny/Literal`、Jackson 迁至 kotlinx-serialization、覆盖规则重命名 | [roadmap/v3.0.4.md](roadmap/v3.0.4.md) |
| **`v3.0.3`** | 已完成 | `2026-09-15 ~ 2026-09-23` | 规则匹配回归修复、语法/语义宏区分、并集/别名索引展开优化、模式与模板重构 | [roadmap/v3.0.3.md](roadmap/v3.0.3.md) |
| **`v3.0.2`** | 已完成 | `2026-08-10 ~ 2026-09-08` | 词法与语法支持完善、并集作用域、引号处理、`core` 模块测试用例与依赖整理 | [roadmap/v3.0.2.md](roadmap/v3.0.2.md) |
| **`v3.0.1`** | 已完成 | `2026-07-20 ~ 2026-08-05` | 测试作用域（`ChronicleTestScope`）、规则展开、大规模索引性能与内存剖析优化 | [roadmap/v3.0.1.md](roadmap/v3.0.1.md) |
| **`v3.0.0`** | 已完成 | `2026-07-09 ~ 2026-07-13` | 大重命名（Paradox Chronicle）与门面文档、参考手册体系重建 | [roadmap/v3.0.0.md](roadmap/v3.0.0.md) |
| **`v2.2.0`** | 已完成 | `2026-06-30 ~ 2026-07-05` | CSV 文件与 `rowConfig` 完整支持、并集规则初步支持 | [roadmap/v2.2.0.md](roadmap/v2.2.0.md) |
| **`v2.1.10`** | 已完成 | `2026-06-13 ~ 2026-06-24` | 解析器与代码补全重构、定值引用与标签集表达式支持、安全赋值运算符兼容 | [roadmap/v2.1.10.md](roadmap/v2.1.10.md) |
