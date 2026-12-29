# 写作规范体系重构与双语更新日志管线改造（v3.1.2）

> - 模块：工程治理与工作流 > AI 代理与发布工作流
> - 版本：`v3.1.2`
> - 日期：`2026-12-23`
> - 状态：已实施
> - 标签：`guidelines` / `writing` / `changelog` / `skills` / `buildSrc`

## 背景与问题

随着协作模式向多代理协同与常规双语发布演进，原有文档与构建约定暴露出三类摩擦：

1. **写作规范与代码规范混置**：注释、提交、i18n 文案、文档排版与更新日志规则分散在 `documents/notes/guidelines.md` 中，缺少按“文字载体 vs 代码架构”划分的独立规范，且原约定排斥 Conventional Commits、`Issue<N>Test` 与 `features.XxxTest` KDoc 语言不统一、`.properties` 运行时文案使用反引号的 `MessageFormat` 边界及 IDEA 多行 `TODO` 缩进原因也未成文。
2. **单文件斜线混排更新日志难以阅读与维护**：根目录 `CHANGELOG.md` 长期采用单行 `中文 / English` 混排与旧 `[tag] [topic]` 模板，同时 `ChangelogSupport` 依赖 `HIDDEN` 关键字做隐式整行过滤，容易误伤正常文本（如游戏规则或子类型中的 `hidden` 关键字）。
3. **缺少从提交与笔记生成双语更新日志的固化流程**：更新日志起草与版本定稿散落在零散指引中，尚未形成独立的项目级 Skill。

## 决策与实施

### 切分 `guidelines/writing.md` 并对齐协作入口

- 从 `documents/notes/guidelines.md` 拆出独立活规范 [writing.md](../guidelines/writing.md)（与 `testing.md`、`benchmarking.md` 并列），`guidelines.md` 聚焦代码架构、模块依赖、命名、导入、缓存、索引与语法文件格式。
- 明确 `Native Core, English Facade`（笔记、JVM KDoc 与多数行内注释默认简体中文，非 JVM 脚本、代理提交与公开门面默认英文，核心文档双语同步）与 `Markdown It`（富文本完整启用 Markdown，`.properties` 运行时文案仅限反引号以规避 `MessageFormat` 单引号转义，冒号后例外）。
- 确立英文 Conventional Commits 默认规范（严格限制 `Minor updates` 防偷懒边界、单主 `type`、首行无多余冒号、`Ref:` 仅关联高密度笔记或外链而不含 `roadmap/`、不混用 `See:`、推荐 `Fixes: #N` / `Closes: #N` 自动关单尾注、禁止 AI 冗余署名）。
- 统一 `Issue<N>Test` 回归测试 KDoc 为全中文（对齐 `features.XxxTest`，历史 `Issue<N>Test` 回归测试 KDoc 已在 `v3.1.2` 批量规范化为简体中文），并在 [issue-triage/SKILL.md](../../../.agents/skills/issue-triage/SKILL.md) 中补充按需将 KDoc 正文译为提问者语言附入公开回复的 SOP。
- 精简重构 `AGENTS.md` 中的写作章节作为高密度快速开始与英文示范入口。

### 双文件更新日志管线与 `changelog` Skill

- **构建期工具改造**：重构 [ChangelogSupport.kt](../../../buildSrc/src/main/kotlin/icu/windea/pls/gradle/markdown/ChangelogSupport.kt) 与 `build.gradle.kts`，同时读取 `CHANGELOG.md`（英文）与 `CHANGELOG_zh.md`（中文），在同版本下按“英文在前、中文在后”配合加粗引导行 `**Update notes:**` 与 `**更新说明：**`（不使用 `###` 三级标题）拼接输出。彻底移除 `HIDDEN` 过滤逻辑。使 `changeNotes`（`keepTaskList = false`）与 `generateReleaseNotes`（`keepTaskList = true`）保持一致的双语结构。
- **双文件拆分与样式对齐**：将根目录未归档与近期版本（`## Unreleased`、`## 3.1.2` 及 `3.1.1`–`3.0.0`）拆净为纯英文 `CHANGELOG.md` 与纯中文 `CHANGELOG_zh.md`，顶部添加 `#2f89d7` 引用式语言切换徽章，采用原形祈使短句与扁平任务列表（不设三级分组标题），`documents/changelogs/` 历史归档保持不动。
- **独立 `changelog` Skill 与 `release` 衔接**：新增 `.agents/skills/changelog/SKILL.md` 固化基于上一个 release tag 至 `HEAD` 提交记录、笔记与路线图起草/定稿双语更新日志的流程，并同步清理 `.agents/skills/release/SKILL.md` 中的旧斜线混排与 `HIDDEN` 说明。

### 路线图门面重组与暂定路线摘要

- 移除 [roadmap.md](../roadmap.md) 中与 [proposals.md](../proposals.md) 重叠且难以持续同步的 `## 按主题` 章节，以及未被任何文档或脚本引用的 3 处 `{#...}` 标题锚点。
- 将 `## 按版本` 重命名为 `## 版本路线`，拆分为 `### 后续规划`（4 列，去掉无意义的周期列，在前）与 `### 版本记录`（5 列，保留倒序历史版本，在后），并同步更新 `## 概述` 备注以明确 `ideas.md`、`proposals.md`、`CHANGELOG.md` 与 `roadmap.md` 的职责分工。
- 在 `documents/notes/roadmap/` 下新增 9 份后续暂定版本与未定编号独立专题的轻量摘要文件（`v3.1.3.md`、`v3.2.x.md` 至 `v3.6.x.md`、`v3.x-complex-expressions.md`、`v3.x-macro-expansion-and-evaluation.md`、`v3.x-prefix-tag-match.md`），仅保留真实存在的元数据字段（省略空占位的工作分支与起止日期），正文只记录目标、预期范围与边界，技术方案细节统一指回对应 `proposals/` 文档以避免双重维护。

### 维护者笔记格式收口与门面文档精简

- 在 [writing.md](../guidelines/writing.md) 新增「维护者笔记格式与类型」小节，确立统一基线（`> - 键：值` 紧致元数据块、ISO 日期 `YYYY-MM-DD`、按需正序 `## 修订记录`、维护者笔记禁用 `{#...}` 标题锚点、`docs/` 参考站除外），并给出极简骨架示例、8 类子目录笔记对照表（区分 `roadmap/` 进行中/已发布与暂定规划极薄摘要壳）及门面索引页免责边界。
- 删除 [adr.md](../adr.md)、[solutions.md](../solutions.md)、[analysis.md](../analysis.md)、[reports.md](../reports.md)、[evaluations.md](../evaluations.md) 5 份门面中重复且日期格式不一的 `## 格式说明` 章节，统一在各自 `## 概述` 末尾补充指向 `guidelines/writing.md` 的轻量链接；[proposals.md](../proposals.md) 保留信用隔离与流转规则并补齐该链接，[issues.md](../issues.md) 与 [roadmap.md](../roadmap.md) 同步补齐轻量链接（`ideas.md` 与 `cheatsheet.md` 保持精简）。
- 移除 [ideas.md](../ideas.md) 中的 4 处 `{#...}` 标题锚点；在 [documents/README.md](../../README.md) 与 [documents/README_zh.md](../../README_zh.md) 的语言与命名策略节补齐指向 `notes/guidelines/writing.md` 的提示；历史归档文件与 `analysis/` 下的既有锚点保持原样不动。
- 复核并完成细部对齐：将 [writing.md](../guidelines/writing.md) 标题收束为 `## 维护者笔记规范` 与 `## KDoc 规范`，迁出 `## 文档排版` 中重复的元数据块与修订记录规则，去掉冗余括注与防御性措辞并明确元数据版本号与日期使用反引号；同步更新 `AGENTS.md`、`documents/README*.md`（含移除过时的 `topic routing` 描述）、`guidelines.md`、`CONTRIBUTING.md`（补列 `ordering.md`）与 `issue-triage/SKILL.md`；统一 8 份门面文档 `## 概述` 末段导向链接，清理 `proposals.md` 旧口径表述与三级标题、`reports.md` 独立引用块、`analysis.md` 分号混用、`adr.md` 空 `#### 通用` 标题及 `issues.md` 的 `GitHub` 拼写与反引号空格。
- 精简本 ADR 文件名为 `writing-guidelines-v3.1.2.md` 并同步全仓引用；在 [adr.md](../adr.md)、[proposals.md](../proposals.md)、[documents/README.md](../../README.md)、[documents/README_zh.md](../../README_zh.md) 与 [writing.md](../guidelines/writing.md) 中补充提案（可长期保留承担导航）与 ADR（活跃周期内兼具任务列表并同步更新、结案后封存）的周期区分。
- 拆分 [naming.md](../guidelines/naming.md) 承接文件与符号、特定用途命名（含 `Basic` 与 `Base` 语义区分）、命名选型及跨载体命名速览；精简 [guidelines.md](../guidelines.md) 独立 `## 命名` 正文、补充 `ai` 与 `inject` 模块并统一末尾导航格式；在 [ordering.md](../guidelines/ordering.md) 补充 `ep` 与 `inject` 模块，并同步 `writing.md`、`AGENTS.md`、`CONTRIBUTING.md` 与 `documents/README*.md` 入口引用。

## 后续评估和改进

### 行尾、尾随空格与仓库配置对齐

经核查，受管文本文件在 Git 索引中除 `gradlew.bat` 外均为 `i/lf`，工作区 `CRLF`/`LF` 混存主要源于 `.editorconfig`（全局要求 `LF`、`[*.md]` 豁免尾随空格与末行换行）、Git 系统级 `core.autocrlf = true` 与 `.gitattributes` 原 `eof=lf` 拼写错误三层配置互不对齐。已在 `.gitattributes` 顺手修正 `.opencode/** text eol=lf` 与 `src/*/resources/** text eol=lf`（提交 `868e006b5c`），未修改 `.editorconfig` 或执行批量行尾转换与尾随空格清理。完整统计与分布见 [report-eol-and-whitespace-config-v3.1.2.md](../reports/report-eol-and-whitespace-config-v3.1.2.md)。

## 关键文件位置

- `documents/notes/guidelines/writing.md`、`documents/notes/guidelines/naming.md`、`documents/notes/guidelines/ordering.md` 与 `documents/notes/guidelines.md`
- `documents/notes/guidelines/testing.md` 与 `AGENTS.md`
- `documents/notes/roadmap.md` 与 `documents/notes/roadmap/`（含 `v3.1.2.md` 及新增的 9 份暂定路线摘要文件）
- `documents/notes/adr.md`、`solutions.md`、`analysis.md`、`reports.md`、`evaluations.md`、`proposals.md`、`issues.md`、`ideas.md`
- `documents/notes/reports/report-eol-and-whitespace-config-v3.1.2.md` 与 `.gitattributes`
- `documents/README.md`、`documents/README_zh.md`、`AGENTS.md`、`CONTRIBUTING.md` 与 `.agents/skills/issue-triage/SKILL.md`
- `buildSrc/src/main/kotlin/icu/windea/pls/gradle/markdown/ChangelogSupport.kt`
- `buildSrc/src/test/kotlin/icu/windea/pls/gradle/markdown/ChangelogSupportTest.kt`
- `build.gradle.kts`、`CHANGELOG.md` 与 `CHANGELOG_zh.md`
- `.agents/skills/changelog/SKILL.md`、`.agents/skills/release/SKILL.md` 与 `.agents/skills/issue-triage/SKILL.md`

## 验证记录

- 运行 `./gradlew -p buildSrc test --rerun-tasks --no-daemon --console=plain`，`ChangelogSupportTest` 全部 6 个用例编译并通过。
- 运行 `./gradlew generateReleaseNotes "-PreleaseVersion=3.1.1" --no-daemon --console=plain` 与 `"-PreleaseVersion=3.1.2"`，确认 `3.1.1` 生成包含 `**Update notes:**`（英文）与 `**更新说明：**`（中文）的双语 Release Notes，且 `3.1.2`（空占位段落）干净输出标题与路线图链接。
- 运行 `python scripts/check/check_markdown_links.py`，核验重组后的 `roadmap.md`、新增 9 份暂定路线文件、`roadmap/v3.1.2.md` 与本 ADR 均无新增断链。
- 维护者笔记格式收口与门面精简后再次运行 `python scripts/check/check_markdown_links.py`，确认仅余既有的 7 处 `v3.1.1` 归档报告断链，零新增断链；并核验 `documents/notes/*.md` 根目录文档已无 `## 格式说明` 与 `{#...}` 标题锚点。
- 复核对齐修改完成后再次运行 `python scripts/check/check_markdown_links.py`，确认仅余既有的 7 处 `v3.1.1` 归档报告断链，零新增断链，并核验全部修改文件保持原有编码与行尾。
- 完成 ADR 重命名、EOL 调研报告归档与生命周期说明对齐后，确认全仓已无旧 ADR 文件名残留引用，且 `.gitattributes` 修正经 `git check-attr` 验证生效。
- 拆分 `naming.md` 并同步 `guidelines.md`、`ordering.md` 及全仓入口后，运行 `python scripts/check/check_markdown_links.py`，确认仅余既有的 7 处 `v3.1.1` 归档报告断链，零新增断链。

## 修订记录

- `2026-12-23`：初始实施并记录 `guidelines/writing.md` 拆分、双语更新日志管线与 `changelog` Skill 改造。
- `2026-12-28`：补充 `documents/notes/roadmap.md` 重组与 9 份后续暂定路线摘要文件的实施记录。
- `2026-12-28`：补充 `guidelines/writing.md` 维护者笔记格式与类型规范、门面文档精简、`ideas.md` 标题锚点清理及 `documents/README*.md` 提示更新的实施记录。
- `2026-12-29`：完成 `writing.md` 去冗收束、全仓入口描述同步（含 `ordering.md` 与 `roadmap.md` 概述对齐）及 8 份门面文档细部对齐。
- `2026-12-29`：精简 ADR 文件名为 `writing-guidelines-v3.1.2.md`，归档行尾与尾随空格配置现状报告（含 `.gitattributes` `eof=lf` 修复说明），并明确提案与 ADR 活跃周期区分。
- `2026-12-29`：拆出 `guidelines/naming.md`，统一 `guidelines.md` 模块说明与末尾导航，补充 `ordering.md` 模块列表并同步全仓入口引用。
