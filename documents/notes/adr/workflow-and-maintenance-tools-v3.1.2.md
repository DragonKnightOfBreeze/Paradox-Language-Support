# GitHub 发布工作流优化、维护工具集重构与规范细化（v3.1.2）

> - 模块：工程治理与工作流 > GitHub 工作流与维护工具
> - 版本：v3.1.2
> - 日期：2026-12-24
> - 状态：已实施
> - 标签：`ci` / `release` / `scripts` / `notes` / `guidelines`

## 背景与问题

1. **发布工作流重复执行 CI 检查**：`release-github.yml` 在默认 `run_checks=true` 时会在发布阶段重新执行 `check`、`verifyPlugin` 与 `buildPlugin`，与 PR 阶段已经跑过的 `build.yml` 高度重叠，拉长正式发布耗时。
2. **Release Notes 缺少版本化路线图入口**：`ChangelogSupport.buildGitHubReleaseNotes` 仅输出总览 `documents/notes/roadmap.md` 链接，未直接引导至对应版本的 `documents/notes/roadmap/v<version>.md`。
3. **维护脚本平铺且缺少统一检查门面**：审计脚本、工具脚本与校验脚本混放于 `scripts/` 与 `scripts/util/`，且缺少空目录检测与聚合入口 `scripts/run_checks.py`。
4. **维护者文档附件分散**：堆栈与线程转储分散在 `documents/notes/assets/` 与 `documents/notes/adr/.assets/` 中，命名规则不统一。
5. **代码规范文档结构收束**：`documents/notes/guidelines.md` 中的“排序”章节篇幅独立且变更频率低，适合拆分以保持主文档精炼。

## 决策与实施

### 1. 发布工作流与 Release Notes 优化

- **`release-github.yml` 分流策略**：
  - 增加 `actions: read` 权限。
  - 正式发布（`!inputs.prerelease`）前置校验目标 commit 的 `build.yml` 是否已有 `status=completed` 且 `conclusion=success` 的运行记录，通过后跳过 `check` 与 `verifyPlugin`，直接执行 `./gradlew buildPlugin`。
  - 预发布（`inputs.prerelease == true`）在 `run_checks=true` 时仅执行 `./gradlew check -Dchronicle.test.include.local.env=false`，跳过 `verifyPlugin` 与 Plugin Verifier IDE 缓存步骤。
- **版本化 Roadmap 链接**：`ChangelogSupport.buildGitHubReleaseNotes` 新增 `hasVersionRoadmap` 参数，当 `build.gradle.kts` 检测到 `documents/notes/roadmap/v<version>.md`（去除 `-dev` 等预发布后缀）存在时，优先链接对应版本路线图并附总览 `roadmap.md` 链接，否则回退为总览链接。
- **发布 Skill 闭环**：在 `.agents/skills/release/SKILL.md` 与 `references/workflows.md` 中补齐正式发布前确认 `Build` CI 状态、派发 `release-github.yml` 后前台或后台等待完成以及核对制品/说明的完整流程。

### 2. 工具脚本分层与统一检查门面

- **目录分类**：将 7 个统计/热点/模组洞察脚本移入 `scripts/audit/`（同步调整 `repo_root` 为上溯两级），将原 `validate_markdown_links.py` 移入 `scripts/check/` 并重命名为 `check_markdown_links.py`，保留 `cleanup_changelog.py`、`fetch_override_strategies.py`、`fix_missing_imports.py`、`generate_inspection_short_names.py` 于 `scripts/util/`。
- **纯检查脚本**：`scripts/check/` 仅保留纯检查脚本 `check_markdown_links.py` 与 `check_empty_dirs.py`（忽略 `.gitignore` 与构建/虚拟环境目录检测空目录）；此前试行的 `check_writing_guidelines.py` 已移除。
- **入口门面**：更新 `scripts/run_reports.py` 指向 `scripts/audit/`，新增 `scripts/run_checks.py` 仅顺序执行 `scripts/check/` 下的 2 项纯检查脚本（`check_markdown_links.py` 与 `check_empty_dirs.py`）。

### 3. 文档资源归拢、规范拆分与 `DESCRIPTION.md` 取舍

- **隐藏资源目录**：将 `documents/notes/assets/` 与 `documents/notes/adr/.assets/` 下全部 21 个 `.txt` 文件（含 2 个未引用留档堆栈）统一迁移并规范化重命名至 `documents/notes/.assets/stack-traces/` 与 `documents/notes/.assets/thread-dumps/`，删除原空目录并同步更新 19 份引用文档。
- **拆分 `ordering.md`**：将 `guidelines.md` 中的 `## 排序` 章节拆至 [ordering.md](../guidelines/ordering.md)，主文档保留单行导向链接。
- **保留 `DESCRIPTION.md` 单文件**：由于 `DESCRIPTION.md` 首尾包含赞赏与社区链接等共用区域，不拆分为中英文双文件。

## 关键文件位置

- `.github/workflows/release-github.yml`
- `build.gradle.kts`、`buildSrc/src/main/kotlin/icu/windea/pls/gradle/markdown/ChangelogSupport.kt`、`ChangelogSupportTest.kt`
- `.agents/skills/release/SKILL.md`、`.agents/skills/release/references/workflows.md`
- `scripts/run_reports.py`、`scripts/run_checks.py`、`scripts/audit/*.py`、`scripts/check/*.py`
- `documents/notes/.assets/stack-traces/`、`documents/notes/.assets/thread-dumps/`
- `documents/notes/guidelines.md`、`documents/notes/guidelines/ordering.md`
- `documents/notes/ideas.md`、`documents/notes/roadmap/v3.1.2.md`、`documents/notes/adr/writing-guidelines-and-bilingual-changelog-v3.1.2.md`
