# 完善 GitHub 发布、标签与 Issue 模板工作流（v3.1.0）

> - 模块：工程治理与工作流 > GitHub 工作流
> - 版本：v3.1.0
> - 日期：2026-11-29
> - 状态：已实施
> - 标签：`github-workflows` / `release` / `ci` / `labels` / `issue-templates`
> - 关联提案：[github-workflows.md](../proposals/github-workflows.md)

## 背景与问题

随着 Paradox Chronicle 进入 `v3.0.6`–`v3.1.0` 周期，原有的 GitHub 仓库治理方式暴露出三类工程摩擦：
1. **发布流水线耦合**：早期 GitHub Release 与 JetBrains Marketplace 发布耦合在一起，开发期预发布快照（Pre-release）与正式发布草稿缺乏独立、安全的手动触发通道；
2. **标签体系随手累积**：线上长期积累了 31 个标签，出现拼写错误（`not-planed`、`language-infrastrucure`）、语义说明含混（如 `regression` 描述未能区分外部兼容漂移）、以及缺少 `ui` / `extensions` / `ai` 与游戏维度标签等问题；
3. **Issue 提报信息缺失**：自由格式的 Issue 往往缺少游戏名称、插件与 IDE 版本、复现路径、CWT 规则来源与 `idea.log` / `threadDumps` 上下文，增加了重复追问与分流成本。

## 决策与实施

### 1. 解耦双发布流水线与现有 CI 矩阵（`v3.0.6` 起落地）

- **解耦 GitHub Release 与 Marketplace 发布**：
  - `.github/workflows/release-github.yml` 负责通过 `workflow_dispatch` 手动触发 GitHub Release 构建与打包，支持 `prerelease` 模式（安全强移预发布 Tag）与正式版 `Draft` 模式，并内置防覆盖守卫（禁止覆写已发布的正式版本或将预发布 Tag 直接转用为正式版）；
  - `.github/workflows/release.yml` 仅在非预发布、非草稿的 `released` 事件触发后执行 `publishPlugin` 上架 JetBrains Marketplace、补传资产并关闭对应 Milestone；
  - 配套 `buildSrc` 中的 `ChangelogSupport` 与 `./gradlew generateReleaseNotes`，自动按版本号（预发布自动剥离 `-dev` 后缀）抽取 `CHANGELOG.md`（对 Marketplace 过滤未勾选项与 `HIDDEN` 行）及 `documents/notes/roadmap/` 片段。
- **保留克制的 CI 与自动化基础盘**：维持 `.github/workflows/build.yml`（构建、测试与 Plugin Verifier）、`.github/workflows/deploy-docs.yml`（VuePress 2 文档站部署）、`.github/workflows/auto-assign.yml`（新 Issue/PR 自动分配）与 `.github/dependabot.yml`（Gradle 与 Actions 每日依赖更新）。

### 2. 声明式标签清单与线上同步（`.github/labels.yml`）

- **仓库内声明化**：新增 `.github/labels.yml`，按 **Kind**、**Cause / Trigger**、**Area / Subsystem**、**Game**、**Disposition / Status** 与 **Automation (Dependabot)** 六个语义分组集中记录全量标签定义；
- **历史标签修复（原地保留 Issue 关联）**：
  - 将 `not-planed` 重命名为 `not-planned`、`language-infrastrucure` 重命名为 `language-infrastructure` 并清理描述中的多余空格；
  - 统一并锐化 `false-positives`、`regression`、`designed-so`、`not-planned` 等描述，使其与 `issue-triage` 的三维归因语义保持一致；
  - 保留 Dependabot 依赖的 `dependencies`、`github_actions`、`java`；
- **克制增补实用标签**：
  - 补充 **3 个模块标签**：`ui`、`extensions`、`ai`；
  - 补充 **5 个主力活跃游戏标签**（采用 `game:<id>` 格式）：`game:stellaris`、`game:ck3`、`game:hoi4`、`game:vic3`、`game:eu5`；
- **同步策略**：通过 `gh label` 手工按需对账同步，暂不绑定自动删改线上标签的 CI 工作流。

### 3. 结构化 YAML Issue Forms（`.github/ISSUE_TEMPLATE/`）

- **`config.yml`**：保留 `blank_issues_enabled: true` 为自由提问/讨论保留入口，并提供 `Documentation`（`https://windea.icu/Paradox-Language-Support`）与 `Discord Community`（`https://discord.gg/vBpbET2bXT`）分流链接；
- **3 套精简表单**：
  - `bug_report.yml`（默认标签 `bug`）：收集游戏类型、疑似触发源（用于辅助区分插件回归与游戏/IDE 升级）、精确插件与 IDE 版本、最小复现片段与路径、预期/实际行为及日志/线程转储；
  - `config_issue.yml`（默认标签 `config-system`）：前置引导用户区分“缺失/过时 CWT 规则（后续可归入 `config-maintenance`）”与“插件规则引擎匹配缺陷”，并确认使用内置还是自定义规则仓；
  - `feature_request.yml`（默认标签 `enhancement`）：收集适用范围、痛点场景与期望行为；
- **单源英文与纯顶部中文指引**：表单字段、选项与占位提示统一使用简洁英文以保持单源清晰；每个表单顶部通过 `markdown` 引用块（`> ...`）以纯中文说明“支持直接使用中文填写，若阅读下方英文有困难可借助浏览器翻译、翻译工具或 AI 助手辅助理解”。

### 4. 有意延后与不实施项

- 暂不增设 `.github/PULL_REQUEST_TEMPLATE.md`（当前外部 PR 极少，由 `CONTRIBUTING.md` 承担规范即可）、不启用 GitHub 优先级标签、不引入 Stale Bot；上述方向均收拢于 [github-workflows.md](../proposals/github-workflows.md)。

## 关键文件位置

- `.github/labels.yml`
- `.github/ISSUE_TEMPLATE/config.yml`
- `.github/ISSUE_TEMPLATE/bug_report.yml`
- `.github/ISSUE_TEMPLATE/config_issue.yml`
- `.github/ISSUE_TEMPLATE/feature_request.yml`
- `.github/workflows/release-github.yml`
- `.github/workflows/release.yml`
- `.github/workflows/build.yml`
- `.github/workflows/auto-assign.yml`
