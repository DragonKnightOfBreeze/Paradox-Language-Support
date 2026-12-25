# 写作指南

> 本文档拆自 [开发规范](../guidelines.md)，作为文字载体、注释、提交信息、i18n 文案与双语更新日志的现行写作规范。
>
> 关于代码命名、模块边界、缓存与索引约定，参见 [guidelines.md](../guidelines.md)；关于测试与基准测试的规范，参见 [testing.md](testing.md) 与 [benchmarking.md](benchmarking.md)。

## 总体原则

### 写作基调

- **务实克制**：以简洁、客观、直接的工程师语言描述事实、原因与影响范围，面向问题本身与可验证的代码契约。
- **信息密度优先**：优先用准确术语、文件路径、符号引用与因果关系代替空泛修辞、堆砌形容词或重复套话。
- **客观聚焦当前仓库**：公开仓库中的文档、注释、提交信息与回复仅陈述与当前代码和已确认功能相关的技术事实，保持语言客观克制，避免情感化渲染或脱离项目范围的随意发挥。

### `Native Core, English Facade` 原则

项目采取“内部核心中文高密度推理、外部公开门面英文优先”的语言分层边界：

- **沟通随对象**：GitHub Issue/PR、社区问答与协作沟通随对方语言匹配（默认英文，对方使用中文或讨论中文专属特性时切换为简体中文，不在同一回复中任意混杂双语）。
- **内部笔记与 JVM 主体源码（默认简体中文）**：
  - `documents/notes/` 下的一手维护者笔记（`adr/`、`roadmap/`、`proposals/`、`issues/`、`solutions/`、`analysis/`、`evaluations/`、`reports/`、`guidelines/` 等）默认使用简体中文编写（路径与文件名统一使用小写 `kebab-case` 英文）。
  - Kotlin / Java 主体源码与测试类的 KDoc，以及大多数行内注释默认使用简体中文，除非需与所处文件上下文或衍生自上游英文源码的注释对齐。
- **非 JVM 脚本与自动化配置（默认英文）**：`.agents/skills/`、`.github/`、Python / Shell 工具脚本与 Gradle 构建脚本中的提示和注释（`buildSrc` 面向维护者的中文 KDoc 例外）默认使用英文。
- **公开门面与双语文档（确保英文，核心双语）**：
  - 提交信息（Commit messages）使用英文，**AI 代理默认使用全英文编写提交信息**。
  - 更新日志通过根目录 `CHANGELOG.md`（纯英文）与 `CHANGELOG_zh.md`（纯中文）双文件同步维护。
  - 根目录文档（`README.md` / `README_zh.md`、`CONTRIBUTING.md`、`AGENTS.md`）与 `docs/` 参考文档必须确保英文版完整可用，核心页面同步维护中文版。

### `Markdown It` 原则

在不引入语法歧义或渲染破坏的前提下，统一优先用 Markdown 语法清晰标注技术实体：

- **富文本与 Markdown 载体**（`README*.md`、`CHANGELOG*.md`、`documents/`、`docs/`、KDoc、GitHub Issue/PR 描述与评论、提交说明）：
  - 完整启用 Markdown 语法，对符号名、文件名、路径、配置键、命令与代码片段统一使用反引号（内联代码）标出，按需使用内联链接、列表与代码块。
  - 提交首行（subject）同样遵循内联代码规则，使用反引号标注关键符号、文件名或字面量片段。
- **纯文本与运行时 i18n 文案边界**（`src/main/resources/messages/*.properties` 中的报错文本、代码检查描述、Tooltip、弹窗与进度文案）：
  - **仅限使用内联代码（反引号）**标出英文标识符（名字、类型、代码片段等），**不得使用**链接、标题、加粗等其他 Markdown 语法。
  - 使用反引号而非单引号 `'` 或双引号 `"`，可彻底避免 `java.text.MessageFormat` 对单引号的特殊转义语义（如 `''{0}''` 容易遗漏或误写）以及引号嵌套冲突。
  - **冒号后例外**：当标识符占位符直接出现在冒号 `:` 之后时，不需要使用反引号或任何引号括起。多个标识符之间优先使用英文逗号 `,` 隔开。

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

- **段落禁止句中折行**：绝对不要为了控制每行字符数（如 80 列）而在句子中途换行，段落可以整段不换行，仅在必要或合适时于冒号、分号或句号之后换行（适用于中文、英文及其他任何语言）。
- **列表结尾标点一致**：多行列表等列举中每项结尾应使用一致的结束标记（统一使用句号，或统一省略结尾符号），不要前面几项用分号、最后一项用句号。行内列举不受此限制，必要时可使用分号。
- **术语一致性**：涉及领域词汇、游戏机制与平台概念时，遵循 [术语概览与翻译约定](/documents/design/terminology-overview.md) 与 [领域名词与术语表](/documents/design/terminology.md)（例如英文语境下 CWT 规则统一称为 `config` 而非 `rule`，本地化统一使用英式拼写 `localisation`）。

## 提交信息规范

### 格式与结构

- **默认采用 Conventional Commits**：使用 `<type>[optional (<scope>)]: <description>` 格式编写首行，并结合 `Markdown It`（对符号、文件名、配置键与代码片段使用反引号）。常用 `type` 包括 `feat`、`fix`、`refactor`、`perf`、`test`、`docs`、`build`、`ci`、`chore`、`style` 等。
- **首行简洁无多余冒号**：首行描述使用简洁的英文祈使短语，**描述正文中避免再出现冒号 `:`**，以免与 Conventional Commits 的 `type(scope): ` 分隔符混淆。
- **首行大小写与结尾标点**：Conventional Commits 的描述开头一律使用小写字母（专有名词或反引号标识符开头除外），结尾不加句号；仅无前缀的极简杂务提交（如 `Optimize imports`、`Minor updates`）保持首字母大写且结尾不加句号。
- **单提交单主 `type`**：每次提交应当对应一个清晰独立的逻辑单元。若混合多种性质的改动，优先**拆分为多个独立提交**。确需合并提交时，**仅标注最核心的主 `type`**（不在 `type` 位使用 `feat/fix` 等斜杠拼接）。
- **极简单行例外与防偷懒边界**：对于确实琐碎且无实质语义变化的日常微调（如无语义影响的格式整理、笔误修正或杂项同步），允许使用极简单行摘要（例如 `Minor updates`）。但**严禁以 `Minor updates`、`Update` 等空泛标题敷衍掩盖实质性的代码修改、功能演进或缺陷修复**。

### 正文与尾注（Trailers）

- **简明正文**：对于需要交代因果、背景或边界的提交，在首行后空一行附上简短正文。避免流水账式长篇大论，复杂背景与决策应沉淀至维护者笔记并引用。
- **空行与紧凑排版规则**：
  - 首行与正文之间空一行。
  - 正文与尾注（如 `Ref:`、`Fixes:`）之间空一行。
  - 正文普通段落之间空一行。
  - **列表项之间不空行**（采用紧凑列表，贴合 Markdown 惯例）。
  - **多条尾注项之间绝不空行**（连续排列以符合 Git Trailer 规范，避免工具链将前序尾注误判为正文段落）。
- **`Ref:` 尾注**：仅用于关联高密度工程笔记（如 `documents/notes/adr/...`、`documents/notes/solutions/...`、`documents/notes/issues/...`、`documents/notes/analysis/...`）或外部权威参考链接（如上游文档或 Issue/PR URL），**不包含 `documents/notes/roadmap/`**（路线图属于过程看板而非决策或排障依据）。
- **GitHub 自动关单尾注**：支持 `Fixes: #N`、`Closes: #N`、`Resolves: #N`。本仓库统一推荐带冒号写法 `Fixes: #N` / `Closes: #N`，以与 `Ref:` 保持结构对齐。
  - 跨仓库引用须写全 `owner/repo#N`。
  - 一次关联多个 Issue 时，须为每个 Issue 分别写出关键字（如 `Fixes: #10, Fixes: #12`）。
  - 若某提交仅与 Issue 相关但尚不应触发自动关单，则在首行末尾附上 `(#N)` 或使用 `Ref: #N`。
- **禁止冗余 AI 署名**：不得在提交尾注中保留 `Co-authored-by` 等 AI 工具署名或推广性模板尾注。

**标准示范（纯英文）**：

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

```text
docs(guidelines): split `writing.md` and align `AGENTS.md`

Ref: documents/notes/adr/writing-guidelines-and-bilingual-changelog-v3.1.2.md
```

## 行内注释规范

### 与 KDoc 的分界

- **行内注释**用于解释局部实现的“为什么”（why）、非显而易见的边界条件、并发/锁前提、平台 API 怪癖及 `TODO`/`NOTE`。避免用无意义的“复述代码字面操作”注释。
- **KDoc** 用于描述类、接口、对象、函数与关键属性的公开契约、职责、行为语义、空值/异常约束、扩展点约定与弃用声明。不要用普通行内注释替代应有的 KDoc。

### 多行注释与 `TODO` 缩进规则

- 单行注释使用 `// <内容>`。
- 当行内注释（尤其是多行 `TODO`）跨越多个连续注释行时，**从第二行起必须在 `//` 后额外缩进 1 个空格**（首行 `// ...`，续行 `//  ...`）。
- **直接原因**：IntelliJ IDEA 原生通过续行在 `//` 后比首行额外多缩进 1 格空格来识别多行 `TODO` 块并归入同一个 TODO 条目。若续行未多缩进 1 格，IDEA 会将其截断为普通注释或独立条目。

```kotlin
// TODO 3.1.2+ 评估是否抽离线程本地上下文，避免索引构建期的重复缓存查询
//  当前先保持无状态服务调用，待真实模组剖析结果确认后再决定是否引入
```

### `// NOTE <version>` 规范

- 用于在关键代码处沉淀该版本引入或确认的兼容性约束、平台契约、性能取舍或修复依据，格式为 `// NOTE <version> ...`（必要时可附带小写方括号分类，如 `// NOTE 3.1.0 [compatibility] ...`）。
- **历史沿用**：既有历史版本的 `// NOTE <version>` 在其技术前提未被推翻时应当保留，不因版本推进而随意抹除。
- **独立拆条**：同一位置存在多条相互独立的说明或跨版本叠加约束时，应拆分为各自独立的 `// NOTE <version>` 条目（或清晰分条），避免将互不相关的原因杂糅进同一长段。

```kotlin
// NOTE 3.1.1 `kotlinx-serialization-json` forbids custom `prettyPrintIndent` when `prettyPrint = false`
// NOTE 3.1.1 Keep the default 4-space indent untouched here so non-pretty round-trips stay valid
```

## KDoc 规范（弹性光谱）

- **全中文与 Kotlin 风格**：Kotlin 与 Java 主体代码及测试类的 KDoc 默认全量使用**简体中文**编写，遵循 Kotlin KDoc 规范（而非 Javadoc）。
- **自然语言与符号链接**：优先使用内联链接（如 `[PsiElement]`）将关键符号融入自然语言描述，并在必要时于末尾通过 `@see` 引用关联类型或方法。避免引用大段代码片段，也不必机械地为简单成员属性或参数逐个堆砌 `@property`/`@param`（可将参数说明自然融入描述并以 `[param]` 引用，仅在字段较多的数据模型或复杂公开 API 中按需展开 `@property`/`@param`）。
- **按复杂度自适应的弹性光谱**：

| 级别 | 适用场景 | 结构与内容要求 |
| :--- | :--- | :--- |
| **极简单行** | 职责自明的工具方法、简单扩展、轻量实现类 | 一句话说明核心语义，按需内嵌 `[Symbol]` 或 `@see` |
| **标准多段** | 领域服务方法、管理器门面、常规规则模型、常规测试类 | 首句概述 + 行为边界/空值语义/前置条件说明 + `@see` |
| **深度实现笔记** | 核心基础设施、EP 接口、代码注入器、高复杂度匹配/解析器、回归测试案卷 | 首句概述 + 背景原因/并发或缓存语义/调用链边界/已知限制 + `@see`（回归测试具体模板见 [testing.md](testing.md)） |
| **弃用声明** | 标记 `@Deprecated` 的 API 或迁移过渡成员 | 在 KDoc 中明确说明弃用原因、替代 API（配合 `ReplaceWith`）以及预期兼容/移除策略 |

## 双文件更新日志规范

仓库根目录并行维护纯英文 [`CHANGELOG.md`](/CHANGELOG.md) 与纯中文 [`CHANGELOG_zh.md`](/CHANGELOG_zh.md) 两份更新日志，历史归档（`documents/changelogs/`）保持原样不回溯改写。

- **语言分离与切换徽章**：两份文件顶部均放置与 `README.md` / `README_zh.md` 同款风格的 `#2f89d7` 引用式语言切换徽章。
- **双轨选材口径**：
  - **面向 Mod 开发者**：清晰准确地记录新特性、游戏与 IDE 兼容性适配、可感知的性能优化与缺陷修复。
  - **工程治理与内部演进**：对于测试体系、CI/工作流、构建管线或代码清理等改进，提炼对用户或贡献者有参考价值的简洁概括条目，不堆砌内部私有类名或琐碎实现细节。
- **句式与排版**：
  - **原形祈使短句**：英文条目以原形动词祈使句开头（如 `Fix ...`、`Support ...`、`Improve ...`、`Remove ...`）。
  - **中文动宾短句**：中文条目以简洁动宾短句开头（如 `修复……`、`支持……`、`优化……`、`移除……`）。
  - **任务列表**：条目使用 `- [x] `（已完成）或 `- [ ] `（规划中/待完成，多用于 `## Unreleased`），按 `Markdown It` 规则对符号、文件名、配置键使用反引号。
  - **Issue 链接**：关联 Issue 放在行尾，格式为 `([#N](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/N))`。
  - **扁平结构**：版本标题（`## <version> - YYYY-MM-DD`、`## <version>` 或 `## Unreleased`）下保持单层扁平列表，**不设 `Fix` / `Feature` / `Improvement` 等三级分组标题**。
  - **独立成条**：**不随机合并互不相关的小更新**，也不将不相关改动硬塞入笼统兜底条目。
- **双语发布管线**：构建时分别从 `CHANGELOG.md` 与 `CHANGELOG_zh.md` 提取对应版本段落并拼接为双语发布说明。具体流程参见 [changelog Skill](/.agents/skills/changelog/SKILL.md) 与 [release Skill](/.agents/skills/release/SKILL.md)。
