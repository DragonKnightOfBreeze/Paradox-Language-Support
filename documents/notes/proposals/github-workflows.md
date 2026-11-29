# GitHub 工作流长期演进蓝图

> - 模块：工程治理与工作流 > GitHub 工作流
> - 版本：v3.1.x+（长期提案）
> - 状态：演进中
> - 标签：`github-workflows` / `ci` / `labels` / `issue-templates` / `triage`
> - 已孵化 ADR：[github-workflow-v3.1.0.md](../adr/github-workflow-v3.1.0.md)

## 概述

本提案作为 Paradox Chronicle 在 GitHub 平台侧协作、发布、自动化与分流机制的长期活蓝图，记录已沉淀决策的演进上下文及后续候选方向。
具体版本周期内已落地的方案与取舍会沿途孵化并封存至对应版本的 ADR；本提案本身长期留驻，用于收纳尚未实施或待观察的候选改进，避免为当前阶段尚无明显收益的流程过度设计。

## 已落地里程碑

- **`v3.0.6`**：拆分并解耦 GitHub Release 工作流（`.github/workflows/release-github.yml`）与 JetBrains Marketplace 发布工作流（`.github/workflows/release.yml`），补齐 `ChangelogSupport` 与 `generateReleaseNotes` 预览链路。
- **`v3.1.0`**：梳理并声明化仓库标签清单（`.github/labels.yml`），修复历史拼写与语义重叠，补齐模块标签与主力游戏标签，并落地 YAML Issue Forms（`.github/ISSUE_TEMPLATE/`）。
- 完整设计决策与实施记录见 [github-workflow-v3.1.0.md](../adr/github-workflow-v3.1.0.md)。

## 候选演进方向（待观察 / 暂不实施）

### 1. PR 模板与贡献者检查清单

- **背景与现状**：目前插件仓库外部 PR 极少，日常协作规则已由 `CONTRIBUTING.md`（含 `Inbound = Outbound (GPL-3.0)` 与核心语义层准入边界）承载；在 `v3.1.0` 周期内刻意不增设 `.github/PULL_REQUEST_TEMPLATE.md`，避免为低频场景引入冗余仪式。
- **未来候选示例**：
  - 若后续外部 PR 频率明显上升，可增设轻量 `.github/PULL_REQUEST_TEMPLATE.md`，仅包含关联 Issue、验证方式（Targeted tests / `./gradlew buildPlugin`）与 `GPL-3.0` 贡献条款勾选。
  - 可配合 `CONTRIBUTING.md` 中的“非核心代码 / 文档 / 规则”分流提示，减少未经讨论直接改动核心匹配层的 PR 摩擦。

### 2. 仓库标签体系扩展与优先级标签评估

- **代码模块与标签映射**：`v3.1.0` 仅按实际 Issue 频率增补了 `ui`、`extensions`、`ai` 与 5 个主力游戏 `game:<id>` 标签；其余源码模块（如 `general-infrastructure` 对应 `core`/`base`、`ux` 以及小众/早期游戏 `game:eu4`/`game:ir`/`game:ck2`/`game:vic2`）暂不建空标签，未来按需增补。
- **优先级标签（Priority Labels）评估**：
  - 维护者内部路线图与灵感池（`ideas.md`、`roadmap/`）沿用 `P1`–`P4` 四档粗粒度优先级。
  - 曾有 AI 代理反馈现行内部优先级与公开 Issue 之间缺少显性映射，但公开仓库暴露 `priority:*` 标签容易制造“承诺响应 SLA”的错觉，对单人全职维护者收益有限。
  - 因此暂不在 GitHub 启用优先级标签，后续仅当需要按严重度批量排期外部反馈时再行评估（例如 `priority:high` / `priority:low`）。

### 3. 轻量自动化工作流候选

- **Path-based PR Labeler**：若未来外部 PR 增多，可基于路径自动附加模块标签（例如 `cwt/**` → `config-maintenance`，`docs/**` → `documentation`，`.github/**` → `github_actions`）。
- **表单驱动自动打标**：GitHub Issue Forms 本身不支持按下拉选项动态附加 `game:<id>` 标签；若后续需要全自动归类，可评估引入轻量 Action 解析表单正文中的 `### Game` 字段并追加对应标签。
- **标签清单自动同步（按需）**：目前 `.github/labels.yml` 采用手工/脚本按需经 `gh label` 对账同步，暂不绑定自动删改线上标签的 CI 工作流，以免误伤网页端临时手工微调。
- **明确排斥的反模式**：不引入自动关闭陈旧 Issue 的 Stale Bot，避免误杀复现条件苛刻但真实存在的边缘兼容问题。
