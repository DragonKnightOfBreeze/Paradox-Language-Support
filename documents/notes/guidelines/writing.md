# 写作指南

> 本文档拆自 [开发规范](../guidelines.md)，作为文字载体、注释、提交信息、i18n 文案与双语更新日志的现行写作规范。
>
> 关于代码命名、模块边界、缓存与索引约定，参见 [guidelines.md](../guidelines.md)；关于测试与基准测试的规范，参见 [testing.md](testing.md) 与 [benchmarking.md](benchmarking.md)。

## 总体原则

### 写作基调

- 务实克制：以简洁、客观、直接的工程师语言描述事实、原因与影响范围，面向问题本身与可验证的代码契约。
- 信息密度优先：优先用准确术语、文件路径、符号引用与因果关系代替空泛修辞、堆砌形容词或重复套话。
- 客观聚焦当前仓库：公开仓库中的文档、注释、提交信息与回复仅陈述与当前代码和已确认功能相关的技术事实，保持语言客观克制，避免情感化渲染或脱离项目范围的随意发挥。

### `Native Core, English Facade` 原则

项目采取“内部核心中文高密度推理、外部公开门面英文优先”的语言分层边界：

- 沟通随对象：
  - GitHub Issue/PR、社区问答与协作沟通随对方语言匹配（默认英文，对方使用中文或讨论中文专属特性时切换为简体中文，不在同一回复中任意混杂双语）。
- 内部笔记与 JVM 主体源码（默认简体中文）：
  - `documents/notes/` 下的一手维护者笔记（`roadmap/`、`proposals/`、`adr/` 等）默认使用简体中文编写（路径与文件名统一使用小写 `kebab-case` 英文）。
  - Kotlin / Java 主体源码与测试类的 KDoc，以及大多数行内注释默认使用简体中文，除非需与所处文件上下文或衍生自上游英文源码的注释对齐。
- 非 JVM 脚本与自动化配置（默认英文）：
  - `.agents/skills/`、`.github/`、Python / Shell 工具脚本与 Gradle 构建脚本中的提示和注释（`buildSrc` 面向维护者的中文 KDoc 例外）默认使用英文。
- 公开门面与双语文档（确保英文，核心双语）：
  - 提交信息（Commit messages）默认使用英文。
  - 更新日志通过根目录 `CHANGELOG.md`（纯英文）与 `CHANGELOG_zh.md`（纯中文）双文件同步维护。
  - 根目录文档（`README.md` / `README_zh.md`、`CONTRIBUTING.md`、`AGENTS.md`）与 `docs/` 参考文档必须确保英文版完整可用，核心页面同步维护中文版。

### `Markdown It` 原则

在不引入语法歧义或渲染破坏的前提下，统一优先用 Markdown 语法清晰标注技术实体：

- 富文本与 Markdown 载体（提交信息、文档、KDoc、普通注释等）：
  - 完整启用 Markdown 语法，对符号名、文件名、路径、命令与代码片段统一使用反引号（内联代码）标出。
  - 按需使用斜体、加粗、链接、列表等格式。
- 纯文本与运行时 i18n 文案边界（报错文本、代码检查描述、提示文案等）：
  - 仅限使用内联代码（反引号）标出标识符（名字、类型、代码片段等），不使用链接、标题、加粗等其他 Markdown 语法。
  - 使用反引号而非单引号 `'` 或双引号 `"`，可彻底避免 `java.text.MessageFormat` 对单引号的特殊转义语义（如 `''{0}''` 容易遗漏或误写）以及引号嵌套冲突。
  - 当标识符占位符直接出现在冒号 `:` 之后时，不需要使用反引号或任何引号括起。多个标识符之间优先使用英文逗号 `,` 隔开。

**正反示例（纯英文 i18n 与提交/文档示范）**：

```properties
# Correct: backticks for inline identifiers, avoiding MessageFormat single-quote escaping
script.unresolvedScriptedVariable.desc=Cannot resolve scripted variable `{0}`
script.unusedDynamicValue.desc=Dynamic value `{0}` is set but not used (type: {1})
script.nonTriggeredEvent.fix.1.name=Add `is_triggered_only = yes` into declaration

# Correct: no backticks or quotes needed right after a colon
script.missingParameter.desc.1=No value passed for required parameter: {0}

# Incorrect: single quotes require fragile MessageFormat escaping, or double quotes clutter literals
script.unresolvedScriptedVariable.desc=Cannot resolve scripted variable ''{0}''
script.unresolvedScriptedVariable.desc=Cannot resolve scripted variable "{0}"

# Incorrect: redundant backticks right after a colon
script.missingParameter.desc.1=No value passed for required parameter: `{0}`
```

## 文档排版

- 段落禁止句中折行：绝对不要为了控制每行字符数（如 80 列）而在句子中途换行，段落可以整段不换行，仅在必要或合适时于冒号、分号或句号之后换行（适用于中文、英文及其他任何语言）。
- 列表结尾标点一致：多行列表等列举中每项结尾应使用一致的结束标记（统一使用句号，或统一省略结尾符号），不要前面几项用分号、最后一项用句号。行内列举不受此限制，必要时可使用分号。
- 标题不加冗余序号：默认不在 `##`、`###` 标题中使用序号（确有强步骤或阶段语义时例外）。
- 不滥用水平分隔线：不在章节之间随意使用 `---` 分隔线，依靠标题层级组织结构（文件顶部 YAML frontmatter 围栏除外）。
- 克制使用有序列表与加粗：仅在存在真实顺序语义时使用有序列表；普通列表项首词已有反引号或短词标签结构时不加粗，将加粗留给真正的关键约束或警示。
- 元数据块整洁充分：文档顶部元数据块保持紧致且信息充分（如 `> - 键：值` 列表），避免散落或过度装饰。
- 修订记录正序追加：包含「修订记录」小节的文档统一按日期正序（旧到新）追加。
- 术语一致性：涉及领域词汇、游戏机制与平台概念时，遵循 [术语概览与翻译约定](/documents/design/terminology-overview.md) 与 [领域名词与术语表](/documents/design/terminology.md)（例如英文语境下 CWT 规则统一称为 `config` 而非 `rule`，本地化统一使用英式拼写 `localisation`）。

## 维护者笔记格式与类型

以下约定适用于 `documents/notes/` 下的维护者笔记。历史归档文件不因规范调整而回溯重写，新增或大幅更新笔记时按本节执行。

### 统一基线

- 顶部紧致元数据块使用 `> - 键：值` 列表格式，按笔记类型填写必要字段，不留空占位项。
- 日期统一使用 ISO 格式 `YYYY-MM-DD`（必要时可为持续演进中的草案附加 `+`，如 `2026-12-28+`）。
- `## 修订记录` 按需使用（多轮演进的活文档或发生后续补充的 ADR 推荐保留），统一置于文末并按日期正序（旧到新）追加。
- 维护者笔记不使用 `{#...}` 标题锚点（面向 VuePress 站点的 `docs/` 参考文档除外），跨文档引用优先直接链接到目标文件或依靠标题定位。
- 门面索引页（`adr.md`、`proposals.md`、`roadmap.md`、`evaluations.md`、`reports.md`、`analysis.md`、`solutions.md`、`issues.md`）本身不加顶部键值元数据块与 `## 修订记录`，也不重复粘贴格式模板，统一指向本指南。

**极简格式骨架**：

```markdown
# 标题

> - 模块：所属模块或主题
> - 版本：`v3.1.2`
> - 日期：`2026-12-28`
> - 状态：已实施
> - 标签：`tag-a` / `tag-b`

正文内容……

## 修订记录

- `2026-12-28`：创建并记录核心结论。
```

### 各类子目录笔记

| 目录 | 定位与生命周期 | 推荐元数据字段 | 典型状态值 |
| :--- | :--- | :--- | :--- |
| `adr/` | 已决并实施的架构决策档案（封存，推翻时另立新 ADR 并标 `Supersedes`） | 模块、版本、日期、状态、标签 | 已实施、部分实施、记录中、已变更 |
| `proposals/` | 未定稿提案与跨版本活蓝图（持续修订，落地后晋升或孵化 `adr/`） | 模块、版本、日期、状态、标签、已孵化 ADR / 相关问题（按需） | 孵化中、演进中、计划中、`TODO` |
| `evaluations/` | 复杂度、内存设计与索引收益等阶段性评估（历史卷宗） | 版本、日期、状态、数据来源、评估范围 | 已归档 |
| `reports/` | 经整理与解读的调研、审计及覆盖度文字报告（历史卷宗） | 版本、日期、状态、目标定位 / 调研范围（按需） | 调研快照、已归档 |
| `analysis/` | 性能/内存剖析、故障现场转储与底层机制分析（除长期剖析外多为历史卷宗） | 版本、日期、状态、相关文件（按需） | 已归档、告一段落 |
| `solutions/` | 构建、环境、依赖与平台陷阱的避坑手册（历史卷宗或可复用参考） | 模块、版本、日期、状态、标签 | 已归档、已解决 |
| `issues/` | `P1`~`Pnn` 与 GitHub Issue 现场诊断案卷（历史卷宗） | 模块、版本、日期、状态、相关问题（按需） | 进行中、已解决、已归档 |
| `roadmap/` | 单版本执行路线与后续暂定规划摘要（活文档） | 进行中/已发布：目标版本、工作分支、开始日期、结束日期、状态。暂定规划极薄摘要壳：目标版本、状态、关联决策/提案（按需，省略空工作分支与起止日期） | 计划中、进行中、已完成 |

## 提交信息规范

### 格式与结构

- 默认采用 Conventional Commits：使用 `<type>[optional (<scope>)]: <description>` 格式编写首行，并结合 `Markdown It`（对符号、文件名、配置键与代码片段使用反引号）。常用 `type` 包括 `feat`、`fix`、`refactor`、`perf`、`test`、`docs`、`build`、`ci`、`chore`、`style` 等。
- 首行简洁无多余冒号：首行描述使用简洁的英文祈使短语，描述正文中避免再出现冒号 `:`，以免与 Conventional Commits 的 `type(scope): ` 分隔符混淆。
- 首行大小写与结尾标点：Conventional Commits 的描述开头一律使用小写字母（专有名词或反引号标识符开头除外），结尾不加句号；仅无前缀的极简杂务提交（如 `Optimize imports`、`Minor updates`）保持首字母大写且结尾不加句号。
- 单提交单主 `type`：每次提交应当对应一个清晰独立的逻辑单元。如果混合多种性质的改动，优先**拆分为多个独立提交**。确需合并提交时，**仅标注最核心的主 `type`**（不在 `type` 位使用 `feat/fix` 等斜杠拼接）。
- 极简单行例外与防偷懒边界：对于确实琐碎且无实质语义变化的日常微调（如无语义影响的格式整理、笔误修正或杂项同步），允许使用极简单行摘要（例如 `Minor updates`）。**不以 `Minor updates`、`Update` 等空泛标题敷衍掩盖实质性的代码修改、功能演进或缺陷修复**。

### 正文与尾注（Trailers）

- 简明正文：
  - 对于需要交代因果、背景或边界的提交，在首行后空一行附上简短正文。避免流水账式长篇大论，复杂背景与决策应沉淀至维护者笔记并引用。
- 空行与紧凑排版规则：
  - 首行与正文之间空一行。
  - 正文与尾注（如 `Ref:`、`Fixes:`）之间空一行。
  - 正文普通段落之间空一行。
  - 列表项之间不空行（采用紧凑列表，贴合 Markdown 惯例）。
  - 尾注项之间不空行（连续排列以符合 Git Trailer 规范，避免工具链将前序尾注误判为正文段落）。
- GitHub 自动关单尾注：
  - 支持 `Fixes: #N`、`Closes: #N`、`Resolves: #N`。本仓库统一推荐带冒号写法 `Fixes: #N` / `Closes: #N`，以与 `Ref:` 保持结构对齐。
  - 跨仓库引用须写全 `owner/repo#N`。
  - 一次关联多个 Issue 时，须为每个 Issue 分别写出关键字（如 `Fixes: #10, Fixes: #12`）。
  - 如果某提交仅与 Issue 相关但尚不应触发自动关单，则在首行末尾附上 `(#N)` 或使用 `Ref: #N`。
- `Ref:` 尾注：
  - 用于关联高密度工程笔记（如 `adr/`、`solutions/`、`issues/`、`analysis/`）或外部参考链接（如上游文档或 Issue/PR URL）。
  - 作为看板或门面的笔记（如 `roadmap/`）通常不被包括在内。
- 避免使用冗余尾注：
  - 不要在尾注中保留 `Co-authored-by:` 等 AI 工具署名或推广性模板尾注。

**标准示范（纯英文）**：

```text
docs(guidelines): split `writing.md` and align `AGENTS.md`

Ref: documents/notes/adr/writing-guidelines-and-bilingual-changelog-v3.1.2.md
```

```text
fix(resolve): avoid `StringIndexOutOfBoundsException` for quoted `localisationArgument` keys (#476)

Clamp `rangeInElement` against surrounding quotes in `ParadoxExpressionService.getExpressionRangeInExpression` before slicing `element.value`.

Fixes: #476
Ref: documents/notes/issues/issue-476-quoted-localisation-argument.md
```

```text
test(lang): add tests for `type`, `data`, `overrides`, and expression inspections

Cover core service contracts and ADR-tracked inspection scenarios:
- Add `ParadoxTypeServiceTest` and `ParadoxScriptDataResolverTest`.
- Add ADR-tracked cases in expression inspection tests.
- Fix `ParadoxScriptDataResolver.resolveBlock` ignoring constructor options.

Ref: documents/notes/adr/missing-expression-inspection-fix.md
Ref: documents/notes/adr/too-many-expression-inspection-fix.md
Ref: documents/notes/adr/unresolved-expression-inspection-fix.md
```

## 行内注释规范

### 与 KDoc 的分界

- 行内注释用于解释局部实现的“为什么”（why）、非显而易见的边界条件、并发/锁前提、平台 API 怪癖及 `TODO`/`NOTE`。避免用无意义的“复述代码字面操作”注释。
- KDoc 用于描述类、接口、对象、函数与关键属性的公开契约、职责、行为语义、空值/异常约束、扩展点约定与弃用声明。不要用普通行内注释替代应有的 KDoc。

### 多行注释与 `TODO` 缩进规则

- 单行注释使用 `// <内容>`。
- 当行内注释（尤其是多行 `TODO/NOTE/FIXME`）跨越多个连续注释行时，**从第二行起必须在 `//` 后额外缩进 1 个空格**（首行 `// ...`，续行 `//  ...`）。
- 直接原因：IntelliJ IDEA 原生通过续行在 `//` 后比首行额外多缩进 1 格空格来将多个单行注释归入同一个 TODO 条目。如果续行未多缩进 1 格，IDEA 会将其截断为普通注释或独立条目。

```kotlin
// TODO 3.1.2+ 评估是否抽离线程本地上下文，避免索引构建期的重复缓存查询
//  当前先保持无状态服务调用，待真实模组剖析结果确认后再决定是否引入
```

### `// NOTE <version>` 规范

- 用于在关键代码处沉淀该版本引入或确认的兼容性约束、平台契约、性能取舍或修复依据，格式为 `// NOTE <version> ...`（必要时可附带小写方括号分类，如 `// NOTE 3.1.0 [compatibility] ...`）。
- 历史沿用：既有历史版本的 `// NOTE <version>` 在其技术前提未被推翻时应当保留，不因版本推进而随意抹除。
- 独立拆条：同一位置存在多条相互独立的说明或跨版本叠加约束时，应拆分为各自独立的 `// NOTE <version>` 条目（或清晰分条），避免将互不相关的原因杂糅进同一长段。

```kotlin
// NOTE 3.1.1 `kotlinx-serialization-json` forbids custom `prettyPrintIndent` when `prettyPrint = false`
// NOTE 3.1.1 Keep the default 4-space indent untouched here so non-pretty round-trips stay valid
```

## KDoc 规范（弹性光谱）

- 全中文与 Kotlin 风格：Kotlin 与 Java 主体代码及测试类的 KDoc 默认全量使用简体中文编写，遵循 Kotlin KDoc 规范（而非 Javadoc）。
- 自然语言与符号链接：优先使用内联链接（如 `[PsiElement]`）将关键符号融入自然语言描述，并在必要时于末尾通过 `@see` 引用关联类型或方法。避免引用大段代码片段，也不必机械地为简单成员属性或参数逐个堆砌 `@property`/`@param`（可将参数说明自然融入描述并以 `[param]` 引用，仅在字段较多的数据模型或复杂公开 API 中按需展开 `@property`/`@param`）。
- 按复杂度自适应的弹性光谱：

| 级别 | 适用场景 | 结构与内容要求 |
| :--- | :--- | :--- |
| **极简单行** | 职责自明的工具方法、简单扩展、轻量实现类 | 一句话说明核心语义，按需内嵌 `[Symbol]` 或 `@see` |
| **标准多段** | 领域服务方法、管理器门面、常规规则模型、常规测试类 | 首句概述 + 行为边界/空值语义/前置条件说明 + `@see` |
| **深度实现笔记** | 核心基础设施、EP 接口、代码注入器、高复杂度匹配/解析器、回归测试案卷 | 首句概述 + 背景原因/并发或缓存语义/调用链边界/已知限制 + `@see`（回归测试具体模板见 [testing.md](testing.md)） |
| **弃用声明** | 标记 `@Deprecated` 的 API 或迁移过渡成员 | 在 KDoc 中明确说明弃用原因、替代 API（配合 `ReplaceWith`）以及预期兼容/移除策略 |

## 双文件更新日志规范

仓库根目录并行维护纯英文 [`CHANGELOG.md`](/CHANGELOG.md) 与纯中文 [`CHANGELOG_zh.md`](/CHANGELOG_zh.md) 两份更新日志，历史归档（`documents/changelogs/`）保持原样不回溯改写。

- 语言分离与切换徽章：两份文件顶部均放置与 `README.md` / `README_zh.md` 同款风格的 `#2f89d7` 引用式语言切换徽章。
- 双轨选材口径：
  - 面向 Mod 开发者：清晰准确地记录新特性、游戏与 IDE 兼容性适配、可感知的性能优化与缺陷修复。
  - 工程治理与内部演进：对于测试体系、CI/工作流、构建管线或代码清理等改进，提炼对用户或贡献者有参考价值的简洁概括条目，不堆砌内部私有类名或琐碎实现细节。
- 句式与排版：
  - 原形祈使短句：英文条目以原形动词祈使句开头（如 `Fix ...`、`Support ...`、`Improve ...`、`Remove ...`）。
  - 中文动宾短句：中文条目以简洁动宾短句开头（如 `修复……`、`支持……`、`优化……`、`移除……`）。
  - 任务列表：条目使用 `- [x] `（已完成）或 `- [ ] `（规划中/待完成，多用于 `## Unreleased`），按 `Markdown It` 规则对符号、文件名、配置键使用反引号。
  - Issue 链接：关联 Issue 放在行尾，格式为 `([#N](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/N))`。
  - 扁平结构：版本标题（`## <version> - YYYY-MM-DD`、`## <version>` 或 `## Unreleased`）下保持单层扁平列表，**不设 `Fix` / `Feature` / `Improvement` 等三级分组标题**。
  - 独立成条：**不随机合并互不相关的小更新**，也不将不相关改动硬塞入笼统兜底条目。
- 双语发布管线：构建时分别从 `CHANGELOG.md` 与 `CHANGELOG_zh.md` 提取对应版本段落并拼接为双语发布说明。具体流程参见 [changelog Skill](/.agents/skills/changelog/SKILL.md) 与 [release Skill](/.agents/skills/release/SKILL.md)。
