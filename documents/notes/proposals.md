# 架构提案与预研蓝图

## 概述

本目录属于**探索沙盒与活蓝图（Living Proposals）**，存放尚未最终定稿、尚未进入生产实施、或尚在跨版本演进中的架构提案与专题设计草案。

流转与定位约定：
- 边界定位：`proposals/` 记录随技术预研持续修订的未定稿草案与候选项，部分大型提案可能长期保留并承担导航作用。`adr/` 兼具任务列表功能，记录已决并推进中的架构决策，在活跃周期（通常是一个开发中版本，未来也可能是 PR 或分支等）内同步更新，结案后即封存为不可变历史卷宗。
- 聚焦型提案：方案实施落地并经验证后，将文档精炼定稿并迁入 `adr/`（同步更新索引）。
- 大型跨版本蓝图：涉及多个里程碑的大体量规划继续留驻 `proposals/`，在推进过程中按实际落地的子课题沿途孵化并沉淀独立的子 `adr/`（例如 [complex-expression-refactors.md](proposals/complex-expression-refactors.md) 已孵化出 [adr/localisation-command-lexical-defense.md](adr/localisation-command-lexical-defense.md)）。

元数据与格式约定见 [写作指南](guidelines/writing.md)。

## 目录索引

### 工程治理与工作流

#### AI 代理工作流

- [AI 代理工作流长期演进蓝图](proposals/ai-agent-workflows.md)
- [跨 CLI 代理兼容性与 MCP 同步方案](proposals/cross-cli-compatibility.md)

#### GitHub 工作流

- [GitHub 工作流长期演进蓝图](proposals/github-workflows.md)

### 后端（语法与语言基础设施）

- [次要语法与语言基础设施完善](proposals/minor-syntax-enhancement.md)
- [脚本高级插值语法研究与重构](proposals/script-syntax-advanced-interpolations.md)
- [本地化高级富文本语法研究与重构](proposals/localisation-syntax-advanced-rich-text.md)

### 后端（索引与规则系统）

- [为合并索引引入线程本地的上下文](proposals/merged-index-thread-context.md)
- [支持匹配带前缀标签的脚本表达式](proposals/prefix-tag-match.md)
- [规则系统关联 QoL 增强特性](proposals/config-related-qol-features.md)

### 后端（语义、表达式与 API 重构）

- [引入 `ParadoxData` 和 `ParadoxDataSource`（Data API）](proposals/data-api.md)
- [核心与外围 API 集中重构（`select` / `search` / `presentation` / `diagram` / `visualization`）](proposals/api-refactors.md)
- [复杂表达式 API 集中重构](proposals/complex-expression-refactors.md)
- [`[VIC3/CK3]` 本地化命令的高级复杂表达式与单引号字面量语义支持](proposals/localisation-command-advanced-semantic-support.md)

### 后端（语言构造与语言功能）

- [支持内联定义](proposals/inline-definition.md)
- [宏展开与求值支持](proposals/macro-explanation.md)

### 后端（核心架构与设置）

- [扩展点（EP）与显式组件（Component）的边界收敛](proposals/ep-vs-component.md)
- [`Options` 与 `Settings` 的定位边界及序列化实践](proposals/options-vs-settings.md)
- [插件设置体系重构与页面 UI 重设计](proposals/plugin-settings-refactor-and-redesign.md)
- [`core` 策略接口体系设计规范与重构](proposals/core-strategy-refactor.md)
- [`TextValidator` 引入与语义层文本校验重构](proposals/text-validator-refactor.md)

### AI 集成

- [`icu.windea.pls.ai` 模块轻量化瘦身与架构重设计（Spike 1）](proposals/lightweight-ai-module.md) *（已实施，详见 [ADR](adr/lightweight-ai-module-v3.1.1.md)）*
