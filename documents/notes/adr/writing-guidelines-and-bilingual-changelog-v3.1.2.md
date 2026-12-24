# 写作规范体系重构与双语更新日志管线改造（v3.1.2）

> - 模块：工程治理与工作流 > AI 代理与发布工作流
> - 版本：v3.1.2
> - 日期：2026-12-23
> - 状态：已实施
> - 标签：`guidelines` / `writing` / `changelog` / `skills` / `buildSrc`

## 背景与问题

随着协作模式向多代理协同与常规双语发布演进，原有文档与构建约定暴露出三类摩擦：

1. **写作规范与代码规范混置**：注释、提交、i18n 文案、文档排版与更新日志规则分散在 `documents/notes/guidelines.md` 中，缺少按“文字载体 vs 代码架构”划分的独立规范，且原约定排斥 Conventional Commits、`Issue<N>Test` 与 `features.XxxTest` KDoc 语言不统一、`.properties` 运行时文案使用反引号的 `MessageFormat` 边界及 IDEA 多行 `TODO` 缩进原因也未成文。
2. **单文件斜线混排更新日志难以阅读与维护**：根目录 `CHANGELOG.md` 长期采用单行 `中文 / English` 混排与旧 `[tag] [topic]` 模板，同时 `ChangelogSupport` 依赖 `HIDDEN` 关键字做隐式整行过滤，容易误伤正常文本（如游戏规则或子类型中的 `hidden` 关键字）。
3. **缺少从提交与笔记生成双语更新日志的固化流程**：更新日志起草与版本定稿散落在零散指引中，尚未形成独立的项目级 Skill。

## 决策与实施

### 1. 切分 `guidelines/writing.md` 并对齐协作入口

- 从 `documents/notes/guidelines.md` 拆出独立活规范 [writing.md](../guidelines/writing.md)（与 `testing.md`、`benchmarking.md` 并列），`guidelines.md` 聚焦代码架构、模块依赖、命名、导入、缓存、索引与语法文件格式。
- 明确 `Native Core, English Facade`（笔记、JVM KDoc 与多数行内注释默认简体中文，非 JVM 脚本、代理提交与公开门面默认英文，核心文档双语同步）与 `Markdown It`（富文本完整启用 Markdown，`.properties` 运行时文案仅限反引号以规避 `MessageFormat` 单引号转义，冒号后例外）。
- 确立英文 Conventional Commits 默认规范（严格限制 `Minor updates` 防偷懒边界、单主 `type`、首行无多余冒号、`Ref:` 仅关联高密度笔记或外链而不含 `roadmap/`、不混用 `See:`、推荐 `Fixes: #N` / `Closes: #N` 自动关单尾注、禁止 AI 冗余署名）。
- 统一 `Issue<N>Test` 回归测试 KDoc 为全中文（对齐 `features.XxxTest`，历史 `Issue<N>Test` 回归测试 KDoc 已在 `v3.1.2` 批量规范化为简体中文），并在 [issue-triage/SKILL.md](../../../.agents/skills/issue-triage/SKILL.md) 中补充按需将 KDoc 正文译为提问者语言附入公开回复的 SOP。
- 精简重构 `AGENTS.md` 中的写作章节作为高密度快速开始与英文示范入口。

### 2. 双文件更新日志管线与 `changelog` Skill

- **构建期工具改造**：重构 [ChangelogSupport.kt](../../../buildSrc/src/main/kotlin/icu/windea/pls/gradle/markdown/ChangelogSupport.kt) 与 `build.gradle.kts`，同时读取 `CHANGELOG.md`（英文）与 `CHANGELOG_zh.md`（中文），在同版本下按“英文在前、中文在后”配合加粗引导行 `**Update notes:**` 与 `**更新说明：**`（不使用 `###` 三级标题）拼接输出。彻底移除 `HIDDEN` 过滤逻辑。使 `changeNotes`（`keepTaskList = false`）与 `generateReleaseNotes`（`keepTaskList = true`）保持一致的双语结构。
- **双文件拆分与样式对齐**：将根目录未归档与近期版本（`## Unreleased`、`## 3.1.2` 及 `3.1.1`–`3.0.0`）拆净为纯英文 `CHANGELOG.md` 与纯中文 `CHANGELOG_zh.md`，顶部添加 `#2f89d7` 引用式语言切换徽章，采用原形祈使短句与扁平任务列表（不设三级分组标题），`documents/changelogs/` 历史归档保持不动。
- **独立 `changelog` Skill 与 `release` 衔接**：新增 `.agents/skills/changelog/SKILL.md` 固化基于上一个 release tag 至 `HEAD` 提交记录、笔记与路线图起草/定稿双语更新日志的流程，并同步清理 `.agents/skills/release/SKILL.md` 中的旧斜线混排与 `HIDDEN` 说明。

## 关键文件位置

- `documents/notes/guidelines/writing.md` 与 `documents/notes/guidelines.md`
- `documents/notes/guidelines/testing.md` 与 `AGENTS.md`
- `buildSrc/src/main/kotlin/icu/windea/pls/gradle/markdown/ChangelogSupport.kt`
- `buildSrc/src/test/kotlin/icu/windea/pls/gradle/markdown/ChangelogSupportTest.kt`
- `build.gradle.kts`、`CHANGELOG.md` 与 `CHANGELOG_zh.md`
- `.agents/skills/changelog/SKILL.md`、`.agents/skills/release/SKILL.md` 与 `.agents/skills/issue-triage/SKILL.md`

## 验证记录

- 运行 `./gradlew -p buildSrc test --rerun-tasks --no-daemon --console=plain`，`ChangelogSupportTest` 全部 6 个用例编译并通过。
- 运行 `./gradlew generateReleaseNotes "-PreleaseVersion=3.1.1" --no-daemon --console=plain` 与 `"-PreleaseVersion=3.1.2"`，确认 `3.1.1` 生成包含 `**Update notes:**`（英文）与 `**更新说明：**`（中文）的双语 Release Notes，且 `3.1.2`（空占位段落）干净输出标题与路线图链接。
