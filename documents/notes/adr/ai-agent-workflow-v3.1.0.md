# 标准化 AI 代理配置、引导体系与首批项目级 Skill（v3.1.0）

> - 模块：工程治理与工作流 > AI 代理工作流
> - 版本：v3.1.0
> - 日期：2026-11-29
> - 状态：已实施
> - 标签：`ai-agent` / `agents-md` / `skills` / `issue-triage` / `documentation`
> - 关联提案：[ai-agent-workflows.md](../proposals/ai-agent-workflows.md)

## 背景与问题

在 `v3.1.0` 之前，仓库内的 AI 代理协作体系处于过渡状态，存在四类典型摩擦：
1. **目录与上下文碎片化**：`agents/` 目录下混放过时的 `_archived/rules/`、空白占位目录 `tools/` 与 `skills/.gitkeep`，以及与 `documents/notes/guidelines.md` 严重镜像复写的 `context/` 切片；
2. **文档体系二元撕裂**：维护者文档曾按作者身份拆分为 `notes/` 与 `ai-notes/`，导致同一专题出现两份来源，`AGENTS.md`（435 行）亦与 `guidelines.md` 大段重复；
3. **高频工程链路缺少固化 Skill**：版本发布、Grammar-Kit/JFlex 批量生成与清理、GitHub Issue 分诊与回归测试等高门槛重复流程依赖每次对话临时交代；
4. **公开发言与归因规范不统一**：Issue/Commit 曾出现中英混杂及因补回归测试而误标 `regression` 的情况。

## 决策与实施

### 1. 维护者文档生命周期重整与三方边界去重

- **废除 `notes/` vs `ai-notes/` 二元制**：统一收拢至 `documents/notes/`，以“现行活规范（`design/`、`guidelines*`、`roadmap*`、`proposals*`、`ideas.md`）vs 不可变历史卷宗（`adr/`、`issues/`、`solutions/`、`analysis/`、`evaluations/`、`reports/`）”作为唯一组织坐标；
- **三方引导文档定界**：
  - `AGENTS.md` 精简为面向代理的轻量入口（项目速览、Gradle/Grammar-Kit 命令、按需路由索引、行为规范与 MCP 工具偏好）；
  - `documents/notes/guidelines.md` 保留核心架构与编码约定，拆出 `guidelines/testing.md` 与 `guidelines/benchmarking.md`；
  - `CONTRIBUTING.md` 专注外部人类贡献者视角（准入边界与 `Inbound = Outbound (GPL-3.0)`）。

### 2. `.agents/` 目录标准化

- 单独提交移除过时的 `agents/_archived/`，并将根目录 `agents/` 重命名为行业工具通用的隐藏目录 `.agents/`；
- 删除镜像冗余的 `context/`（内容已吸收回 `guidelines.md` / `AGENTS.md`）与空白 `tools/`、`skills/.gitkeep`；
- 修缮 `.agents/commands/`（`test.md`、`cleanup-tests.md`），统一强制要求通过代理内置 Shell 携带 `--no-daemon --console=plain` 执行 Gradle 任务并结合测试报告产物确认结果，避免后台守护进程持有标准流导致挂起。

### 3. 落地首批 3 项高密度项目级 Skill（`.agents/skills/`）

坚持“少而精、强工程绑定、零私有环境信息”原则，落地以下三份纯英文公开 Skill：
1. **`release`**：覆盖版本号校验（`-dev` 处理）、`CHANGELOG.md` 与 `roadmap/` 对齐、`./gradlew generateReleaseNotes` 本地预览、避免在本地重复跑耗时的全量 `check`/`verifyPlugin`（交由 CI 承担），以及 `.github/workflows/release-github.yml` 安全发版 SOP；
2. **`grammar-kit-codegen`**：覆盖优先调用针对单语言的命名 Gradle 生成任务（如 `generateParadoxLocalisationLexer` / `generateParadoxLocalisationParser`）、禁止直接调用未绑定的 `generateLexer`/`generateParser`、`purgeOldFiles = false` 下的 `src/main/gen/` 孤儿文件清理以及 `*ParsingTest` 快照验证；
3. **`issue-triage`**：固化 `v3.0.7` 与 `v3.1.0` 实战经验——任务起手全量重读 GitHub Issue 页面（含标签、正文附图与评论）、公开交互英文单源基准与语言镜像原则、三维归因标签精确边界（`regression` vs `game-compatibility` vs `ide-compatibility`）、`Issue<N>Test` 回归测试规范与 `documents/notes/issues/` 按需归档标准。

### 4. 有意延后与公私边界

- 本仓库规范与 `.agents/` 仅承载公共工程规则与协作契约，不包含任何个人设备地址、私有代理网络或本地客户端调度细节；
- 其余 Skill 候补（如 `test-and-diagnostics-loop`、`cwt-config-maintenance`）、规则自动维护及外循环侦察能力均留驻 [ai-agent-workflows.md](../proposals/ai-agent-workflows.md) 作为长期演进方向，不在本版本过度设计。

## 关键文件位置

- `AGENTS.md`
- `.agents/commands/test.md`
- `.agents/commands/cleanup-tests.md`
- `.agents/skills/release/SKILL.md`
- `.agents/skills/grammar-kit-codegen/SKILL.md`
- `.agents/skills/issue-triage/SKILL.md`
- `documents/README.md` 与 `documents/README_zh.md`
