# AI 代理工作流长期演进蓝图

> - 模块：工程治理与工作流 > AI 代理工作流
> - 版本：v3.1.x+（长期提案）
> - 状态：演进中
> - 标签：`ai-agent` / `skills` / `triage` / `automation` / `draft-and-approve`
> - 已孵化 ADR：[ai-agent-workflow-v3.1.0.md](../adr/ai-agent-workflow-v3.1.0.md)、[cross-cli-mcp-sync-v3.1.1.md](../adr/cross-cli-mcp-sync-v3.1.1.md)
> - 关联专题提案：[cross-cli-compatibility.md](cross-cli-compatibility.md)

## 概述

本提案作为 Paradox Chronicle 在仓库内 AI 协同工作流、项目级 Skill 体系与半自主生命周期的长期活蓝图。
所有写回本仓规范体系的设计均严格保持**公开仓库视角**（仅约束项目工程契约、Skill 规范与协作者安全边界，不混入任何私有设备地址、个人代理网络或特定本地运行环境配置）。

## 已落地里程碑

- **`v3.0.7`**：确立公开交互的英文单源基准（Canonical Language）与语言镜像原则，以及 `regression` / `game-compatibility` / `ide-compatibility` 三维 Issue 归因标签语义。
- **`v3.1.0`**：将 `agents/` 标准化为 `.agents/`，消除碎片化上下文切片并理顺 `AGENTS.md` / `guidelines.md` / `CONTRIBUTING.md` 分工，落地首批 3 个项目级 Skill（`release`、`grammar-kit-codegen`、`issue-triage`）。
- **`v3.1.1`（进行中）**：增补 `config-sync` 与 `mcp-sync` Skill，精简 `opencode.jsonc` 并打通从 `opencode.jsonc` 向 `agy` / `codex` 本地忽略配置同步的工程链路；跨 CLI 架构边界与后续演进见 [cross-cli-compatibility.md](cross-cli-compatibility.md)，已落地决策见 [cross-cli-mcp-sync-v3.1.1.md](../adr/cross-cli-mcp-sync-v3.1.1.md)。
- 完整前期设计决策与实施记录见 [ai-agent-workflow-v3.1.0.md](../adr/ai-agent-workflow-v3.1.0.md)。

## 候选演进方向（待观察 / 暂不实施）

### 1. 项目级 Skill 候补扩展

在 `v3.1.0` 坚持“少而精”落地首批 3 项 Skill 之后，后续可按实际高频痛点逐步增补：
- **`test-and-diagnostics-loop`**：沉淀定向单测过滤语法、JUnit4/Platform 夹具陷阱检查，以及利用 IDE 静态检查（diagnostics）做收尾清理的标准闭环。
- **`cwt-config-maintenance`**：沉淀 CWT 规则目录结构、`CwtOnActionConfigGenerator` 等内置生成器使用约定与规则回归校验方式。
- **文档与收口辅助流程**：从已合并提交与测试结果半自动起草 `CHANGELOG.md` 双语条目、`roadmap/` 版本进度、`documents/notes/issues/` 案卷及 ADR 初稿（仍由维护者人工审定定稿）。

### 2. 高复杂度工作流：规则自动维护（暂不实施，仅作记录）

- **设想场景**：当 Paradox 游戏发布大版本更新时，由代理或自动化流水线对比游戏原版文件、上游 `cwtools-*-config` 仓库与旧版规则，自动发现新增的 effect/trigger/modifier/scope 并生成规则补丁 PR。
- **暂缓原因**：该方向涉及多款游戏引擎语法差异、CWT 规则覆盖策略、原版脚本提取与误报验证等极高复杂度；即便降低到可用标准，也需要大量前置调研与工程基建。在具备充足调研与决心之前，不在近期版本中盲目试错。

### 3. 自主外循环演进阶梯与安全红线（Draft-and-Approve）

若未来探索由 AI 代理辅助监听 GitHub Issue / PR 或在隔离沙盒（如 Git Worktree）中预研修复，须严格遵守以下分级契约：
- **静默侦察与私密简报（推荐甜点区）**：代理可自动检索代码与规则、起草 `documents/notes/issues/` 案卷草稿与英文回复草稿，但**对外保持绝对静默**，仅呈递给维护者审阅；经人类确认后才可执行公开回复或打标。
- **隔离沙盒修复与 Draft PR**：针对复现路径清晰的 Bug，可在独立 Worktree 分支按 TDD 流程先补失败回归测试（如 `Issue<N>Test`）再尝试修复，最终产物仅限发起带有测试报告的 Draft PR，合并裁决权完全保留在人类维护者手中。
- **明确禁止的反模式**：严禁未经人类审查的代理直接在公共 Issue / PR 评论区自动发言，避免产生低质量机器人噪音并透支项目声誉。
