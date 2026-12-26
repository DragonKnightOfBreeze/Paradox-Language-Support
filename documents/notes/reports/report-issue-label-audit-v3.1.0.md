# GitHub Issue 标签审计报告（v3.1.0）

> - 版本：`v3.1.0`（当前工作树为 `3.1.0-dev`，`pluginVersion=3.1.0-dev`）
> - 日期：`2026-11-29`
> - 状态：`调研快照`
> - 调研范围：GitHub 仓库 `DragonKnightOfBreeze/Paradox-Language-Support` 的全部 248 个 Issue（15 Open、233 Closed，仅 Issue，不含纯 PR），检索时点为 `2026-11-29`。
> - 调研性质：只读调研。本次未修改任何 Issue 的标签、标题、正文或状态，未执行 `gh issue edit` 等写操作，也未修改源码或 `.github/labels.yml`；后续定向修订仅同步更新本报告与 `documents/notes/reports.md` 索引。
> - 结论边界：本报告仅给出标签调整建议，不代表已经执行。Issue 摘要基于标题、正文与评论的文本语义，未对每一个历史 Issue 重新执行源码级根因定位；涉及根因的表述以维护者评论或已关联修复为准。
> - 对照口径：`.github/labels.yml`、`documents/notes/adr/github-workflow-v3.1.0.md`、`documents/notes/proposals/github-workflows.md`、`.agents/skills/issue-triage/SKILL.md`、`documents/notes/guidelines.md`。

## 1. 摘要与统计概览

### 1.1 总量与状态分布

| 指标 | 数量 |
| --- | ---: |
| Issue 总数 | 248 |
| Open | 15 |
| Closed | 233 |

Open 占比约 6.0%，Closed 占比约 94.0%。仓库当前 Issue 体量以历史闭环为主，本次审计的重点不是重新定性历史结论，而是补齐可检索的维度标签并纠正少量明显错标。

### 1.2 建议更新与无需更新统计

| 分类 | 总数 | Open | Closed |
| --- | ---: | ---: | ---: |
| 建议更新标签 | 62 | 12 | 50 |
| 无需更新标签 | 186 | 3 | 183 |
| 合计 | 248 | 15 | 233 |

建议更新率为 25.0%。其中绝大多数是纯新增标签，只有 1 个 Issue 涉及移除旧标签，符合“保持克制、宁缺毋滥”的原则。

### 1.3 高频变更模式汇总

- 游戏维度补缺仍是主要缺口：审计前 5 个 `game:*` 标签使用次数均为 0；按收紧后的归因口径，本次建议为 24 个 Issue 至少补一个游戏标签，其中 `game:vic3` 16 个、`game:eu5` 9 个、`game:ck3` 8 个、`game:stellaris` 3 个、`game:hoi4` 0 个（本轮不新增 `game:hoi4`）。
- 新增模块标签开始落地：`ui` 10 个，`extensions` 2 个，`ai` 0 个。`extensions` 集中在图表/扩展集成问题，`ui` 集中在快速文档与视图呈现问题；`ai` 目前没有任何 Issue 证据，因此不为了打满标签而回填。
- 原因维度纠偏集中在 `false-positives`、`game-compatibility` 与 `regression`：分别新增 6、6、5 个。`ide-compatibility` 新增 2 个，`known-issue` 新增 1 个，`designed-so` 新增 1 个；本轮不再新增 `duplicate`。
- 领域维度补强集中在 `language-infrastructure`（新增 10 个）、`matching-and-resolution`（新增 9 个）、`config-system`（新增 8 个）、`language-features`（新增 4 个）、`caching-and-tracking`（新增 3 个）、`language-constructs`（新增 2 个）、`integrations`（新增 2 个）。
- 种类维度仅新增 `bug` 10 个、`enhancement` 1 个，未做大规模 `bug`/`enhancement` 互改；`config-maintenance` 新增 1 个，不再新增 `question`。
- 唯一涉及移除的 Issue 是 `#438`：该问题已解决，建议移除 `unreproducible`、保留 `enhancement`，并补 `bug` 以体现“缺陷修复 + 通用 JSON BOM 基础设施改进”的双重维度，不绑定 `game:eu5`。

### 1.4 标签使用与非清单异常检查

- 审计前：声明清单共 39 个标签，实际使用 24 个，15 个未使用。
- 按本报告建议执行后：预计使用 30 个，仍有 9 个未使用，分别是 `documentation`、`help-wanted`、`ai`、`invalid`、`wontfix`、`dependencies`、`github_actions`、`java`、`game:hoi4`。
- `game:hoi4` 在本轮收紧归因后不再有强相关 Issue，保持未使用状态；`game:vic3`、`game:eu5`、`game:ck3`、`game:stellaris`、`ui`、`extensions` 均由 0 转为非零。
- 未发现清单外标签：当前 248 个 Issue 使用的 24 个标签全部存在于 `.github/labels.yml`，未发现 `not-planed`、`language-infrastrucure` 等历史拼写错误标签的残留。
- 未发现自动化标签误用：`dependencies`、`github_actions`、`java` 在 Issue 上使用次数为 0，符合“仅用于 Dependabot PR”的边界。
- 未发现需要 `help-wanted` 或 `documentation` 的明确证据；相关诉求更接近 `discuss`、`question` 或具体模块标签。`invalid` 与 `wontfix` 也没有足够证据支持回填，避免把“已解决/不再复现”误写成“无效/不修”。

## 2. 审计口径与判定边界

### 2.1 标签语义口径

- **Kind**：仅使用 `bug`、`enhancement`、`documentation`、`question`、`discuss`、`help-wanted`，不新增 GitHub 默认之外的种类标签。
- **Cause / Trigger**：严格区分 `regression`（插件近期改动导致既有行为回退）、`game-compatibility`（上游游戏或引擎更新/行为差异）、`ide-compatibility`（IDE、平台、Kotlin 运行时升级）与 `false-positives`（误报诊断）。`performance` 只用于性能、卡顿、冻结、索引耗时等主题。
- **Area / Subsystem**：按“最低层语言基础设施 → 语言构造 → 语言功能 → 匹配与解析 → 配置系统 → 具体模块”的层次判断。`config-maintenance` 只用于需要先更新 CWT 规则文件的场景，不用于插件规则引擎缺陷。
- **Game**：只使用 `game:stellaris`、`game:ck3`、`game:hoi4`、`game:vic3`、`game:eu5` 五个主力游戏标签，且仅当问题与特定游戏的引擎行为、运行时行为或游戏特定规则/目录机制强相关时才添加；若游戏或复现包仅作为偶发载体（通用插件缺陷、通用 CWT 匹配/解析缺陷、通用 IDE 兼容），或虽源于某游戏规则需求但已被设计/视为通用兼容方案，则不添加 `game:<id>`。跨游戏通用问题、EU4/CK2/VIC2/IR 等早期或小众游戏不强制添加；不为“正文里偶然提到某游戏”的 Issue 机械回填。
- **Disposition / Status**：`unreproducible` 表示闭环时无法或极难复现；`known-issue` 表示已知但困难或暂不可能修复；`not-planned` 表示明确不计划支持；`designed-so` 表示有意设计或限制；`duplicate` 必须能指向已有主 Issue。

### 2.2 判定边界与克制原则

- 对已闭环且现有标签已能覆盖“种类 + 领域 + 归因”的历史 Issue，本次默认不回填游戏标签或新模块标签，避免制造大规模标签噪声。
- 对 v3.0 之后、仍具复用价值的近期 Issue，优先补齐强相关的 `game:*`、`ui`、`extensions`、`caching-and-tracking` 以及原因标签。
- 放弃回填早期零标签历史 Issue（`#64`、`#75`、`#91`、`#110`、`#125`、`#145`、`#158`、`#160`、`#239`、`#342`），统一按历史封存原则不追溯；本轮不再为这些条目补标签。
- 对存在争议的条目采用保守处理：`#400` 保留 `not-planned` 并补 `bug`，不绑定 `game:hoi4`；`#433` 不标记为 `duplicate`，仅补 `enhancement` 并保留 Open 独立讨论；`#438` 视为已解决的通用 JSON BOM 兼容问题，移除 `unreproducible` 并改为 `bug`、`enhancement`；`#336` 属于 CWT 语言功能层与 UI 的通用视图切换逻辑，不绑定 `config-system`，仅补 `ui`。
- 本次不新增 `priority:*`、`severity:*`、`needs-info` 等清单外标签，也不启用 Stale Bot 或自动关闭策略。

## 3. 现存 Open Issues 全量明细（15）

### #46 Scope context inference for dynamic values (e.g. event targets) from usages

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/46
- 内容摘要：希望从 `save_event_target_as` 等使用位置反推动态值的 scope 上下文，无法唯一推断时回退为 `any`。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`language-constructs`、`matching-and-resolution`（新增 `language-constructs`、`matching-and-resolution`）。
- 更新理由：核心诉求是动态值/事件目标的 scope 推导，属于语言构造与匹配解析层，而不是单纯的通用增强；补标签后可与 `#54`、`#78`、`#79` 等参数/作用域问题形成同类检索。

### #53 Plugin is breaking and throwing exceptions

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/53
- 内容摘要：用户遇到插件异常；后续确认与 CK3 项目及 CWT 配置覆盖不足有关，维护者明确不计划维护 Stellaris 之外的全部 CWT 配置。
- 当前标签：`bug`、`known-issue`
- 建议标签：`bug`、`known-issue`、`game:ck3`、`config-maintenance`（新增 `game:ck3`、`config-maintenance`）。
- 更新理由：讨论最终落到 CK3 与 CWT 配置维护边界，补游戏与配置维护标签比继续保留纯异常标签更利于分流。

### #60 Issue with escaped characters inside multi line strings

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/60
- 内容摘要：多行字符串中的转义字符处理异常；维护者指出 IntelliJ 不支持嵌套语言注入，属于已知限制。
- 当前标签：`bug`、`known-issue`
- 建议标签：`bug`、`known-issue`、`language-infrastructure`（新增 `language-infrastructure`）。
- 更新理由：问题根因位于词法/多行字符串与注入基础设施层，补 `language-infrastructure` 可与普通语言功能误报区分。

### #77 Allow somehow through cwt configs to generate pseudo definitions for scripted effect, game concepts etc.

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/77
- 内容摘要：希望通过 CWT 配置为内联脚本、游戏概念等生成伪定义，减少重复定义并让补全与本地化引用可用。
- 当前标签：`enhancement`、`config-system`
- 建议标签：无需更新。
- 保留原因：现有 `enhancement` 与 `config-system` 已准确覆盖诉求；再补 `matching-and-resolution` 或 `language-constructs` 会与 `#109`、`#149` 等大范围 GUI/定义问题混淆。

### #102 Issues about Victoria 3

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/102
- 内容摘要：Victoria 3 的汇总讨论，包括 BOM 编码差异、`alias[trigger:scope_field]` 与 `value_field` 冲突、`?=` 运算符等。
- 当前标签：`discuss`
- 建议标签：`discuss`、`game:vic3`、`language-infrastructure`（新增 `game:vic3`、`language-infrastructure`）。
- 更新理由：这是明确的 Vic3 基础设施差异讨论，补游戏与底层语言标签后便于与后续拆分出的 `#136`、`#142` 等条目串联。

### #109 [VIC3/CK3] Support for GUI files

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/109
- 内容摘要：希望为 Vic3/CK3 的 `.gui` 文件提供解析、补全、检查，覆盖模板、类型、块覆盖与复杂函数表达式。
- 当前标签：`enhancement`、`config-system`、`language-constructs`、`completeness`
- 建议标签：`enhancement`、`config-system`、`language-constructs`、`completeness`、`game:vic3`、`game:ck3`、`language-infrastructure`（新增 `game:vic3`、`game:ck3`、`language-infrastructure`）。
- 更新理由：GUI 是新的文件类型/语言载体，属于语言基础设施；同时问题明确限定 Vic3/CK3，补两个游戏标签可避免与普通脚本功能请求混淆。

### #137 [VIC3/CK3] Support special localizations

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/137
- 内容摘要：希望支持 Vic3/CK3 本地化命令、格式化标签、文本图标、概念引用与值格式化等特殊本地化语法。
- 当前标签：`enhancement`、`config-system`、`language-constructs`、`completeness`
- 建议标签：`enhancement`、`config-system`、`language-constructs`、`completeness`、`game:vic3`、`game:ck3`（新增 `game:vic3`、`game:ck3`）。
- 更新理由：与 `#109` 明确拆分，主题是两类游戏的本地化语法支持；现有四个标签已覆盖种类与领域，只缺游戏维度。

### #142 [CWT] Conflicting Configs

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/142
- 内容摘要：Victoria 3 变量既可作数值又可作 scope，导致 `scope_field` 与 `value_field` 规则冲突并产生误报。
- 当前标签：`enhancement`、`completeness`
- 建议标签：`enhancement`、`completeness`、`config-system`、`matching-and-resolution`、`false-positives`（新增 `config-system`、`matching-and-resolution`、`false-positives`）。
- 更新理由：本质是 `scope_field` 与 `value_field` 的通用 CWT 规则匹配与优先级冲突误报，且维护者确认检查本身“designed so”但推断可优化；补三个维度后可直接归入误报治理，不绑定 `game:vic3`。

### #149 [CK3] Title parsing

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/149
- 内容摘要：CK3 头衔定义允许任意层级作为根、层级可跳过，现有 CWT 规则难以准确表达这种递归结构。
- 当前标签：`enhancement`、`question`、`config-system`、`language-constructs`、`completeness`
- 建议标签：`enhancement`、`question`、`config-system`、`language-constructs`、`completeness`、`game:ck3`（新增 `game:ck3`）。
- 更新理由：标题与正文均明确限定 CK3，补游戏标签即可；其余五项已经覆盖问题性质、配置系统、语言构造与完整性诉求。

### #157 Request test of completeness

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/157
- 内容摘要：希望提供“完整性测试”，例如校验省份 ID 是否在区域/大陆列表中缺失，EU4 与未来 EU5 可能受益。
- 当前标签：`discuss`、`completeness`
- 建议标签：无需更新。
- 保留原因：诉求是跨游戏、面向未来 EU5 的通用完整性能力；按“早期游戏不强加游戏标签”的边界，不补 `game:eu4` 或 `game:eu5`，现有 `discuss`、`completeness` 已足够。

### #194 [stellaris]需要支持 在内联中设置key作为参数时，能正常索引 引用内联时设置的key

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/194
- 内容摘要：Stellaris 内联脚本把 key 作为参数设置后，引用处无法索引/跳转到该 key，希望补齐引用解析。
- 当前标签：`enhancement`、`language-constructs`、`completeness`
- 建议标签：`enhancement`、`language-constructs`、`completeness`、`language-features`（新增 `language-features`）。
- 更新理由：内联参数 key 的索引与引用属于通用语言能力，补 `language-features` 比继续只挂在 `language-constructs` 更准确；Stellaris 仅是报载体，不绑定 `game:stellaris`。

### #263 [Vic3/EU5] Parser Breaks in CoA

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/263
- 内容摘要：Vic3/EU5 纹章（CoA）配置中 `alias[coa_color:color1] = list "<color_list>"` 被错误套用 `pattern = list` 规则，导致解析中断。
- 当前标签：`enhancement`、`config-system`、`matching-and-resolution`、`completeness`
- 建议标签：`enhancement`、`config-system`、`matching-and-resolution`、`completeness`、`language-infrastructure`（新增 `language-infrastructure`）。
- 更新理由：问题表现为 `= list "..."` 的通用 CWT 解析缺陷，而非 Vic3/EU5 引擎特有行为，不绑定 `game:vic3`/`game:eu5`；补 `language-infrastructure` 可标记底层解析中断。

### #325 [EU4] Plugin is unable to resolve normal modifiers and keywords

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/325
- 内容摘要：EU4 模组中的普通 modifier 与任务关键字无法解析，项目设置与游戏目录均已指向 EU4。
- 当前标签：`config-maintenance`
- 建议标签：无需更新。
- 保留原因：EU4 不在五个主力游戏标签范围内，问题仍指向 CWT 规则覆盖；`config-maintenance` 已是最准确的现状标签，补 `bug` 会把配置维护问题误写成插件缺陷。

### #400 Union中的SingleAliasRight匹配问题

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/400
- 内容摘要：`Union` 中的 `single_alias_right` 未被正确解析，附 HOI4 CWT 复现包。
- 当前标签：`config-system`、`matching-and-resolution`、`not-planned`
- 建议标签：`config-system`、`matching-and-resolution`、`not-planned`、`bug`（新增 `bug`）。
- 更新理由：这是明确的匹配缺陷而非功能请求，补 `bug` 可修正种类语义；HOI4 复现包仅为偶发载体，不绑定 `game:hoi4`，并保留 `not-planned` 的处置结论作为 Open 备忘。

### #433 [CWT / Feature Request] Allow us to map GUI files in CWT

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/433
- 内容摘要：希望能在 CWT 中为 `.gui` 文件映射结构与参数，与 `#109` 的 GUI 支持诉求高度重叠。
- 当前标签：`config-system`、`language-constructs`、`matching-and-resolution`、`completeness`
- 建议标签：`config-system`、`language-constructs`、`matching-and-resolution`、`completeness`、`enhancement`（新增 `enhancement`）。
- 更新理由：本 Issue 是明确的 Feature Request，与 `#109` 的 GUI 支持诉求相关但保留独立讨论；补 `enhancement` 匹配其性质，不标记 `duplicate`，也不关闭 Issue。

## 4. 建议更新标签的 Closed Issues 明细（50）

以下按编号倒序排列。除 `#438` 外，其余均为纯新增标签；“建议标签”中会显式标注新增项。

### #464 部分位置快速文档的图标异常

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/464
- 内容摘要：Stellaris 部分政府/civic 图标在快速文档中缺失或过小，疑似 `icon =` 前缀与 `icon = "gfx/..."` 混用导致解析偏移，属回归。
- 当前标签：`bug`、`language-features`、`regression`
- 建议标签：`bug`、`language-features`、`regression`、`ui`、`game:stellaris`（新增 `ui`、`game:stellaris`）。
- 更新理由：问题直接表现为快速文档图标渲染；同时路径特征明确指向 Stellaris，补 `ui` 与游戏标签可归入“视觉呈现 + 游戏适配”检索。


### #456 [Stellaris] Script files under common/name_lists should not use UTF-8 BOM since 4.6

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/456
- 内容摘要：Stellaris 4.6 将 `common/name_lists` 脚本编码从 UTF-8 BOM 改为无 BOM，插件需同步调整，已由 `#457` 修复并添加回归测试。
- 当前标签：`bug`、`game-compatibility`、`language-features`
- 建议标签：`bug`、`game-compatibility`、`language-features`、`game:stellaris`（新增 `game:stellaris`）。
- 更新理由：这是典型的游戏版本兼容问题，`game-compatibility` 已准确；补 `game:stellaris` 让同版本兼容问题可按游戏聚合。

### #451 [Vic3] New quote escape construct breaks the localization parser

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/451
- 内容摘要：Victoria 3 新增 `|q` 本地化转义写法（如 `Concept` 函数中的 `$...|q$`），旧解析器将其判为错误。
- 当前标签：`bug`、`false-positives`、`language-infrastructure`
- 建议标签：`bug`、`false-positives`、`language-infrastructure`、`game:vic3`、`game-compatibility`（新增 `game:vic3`、`game-compatibility`）。
- 更新理由：新语法由游戏版本引入并直接破坏解析，符合 `game-compatibility`；标题已明确 Vic3。

### #438 [EU5] Mod with .metadata/metadata.json not recognized as a mod (3.0.4)

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/438
- 内容摘要：EU5 模组的 `metadata.json` 带 UTF-8 BOM，`kotlinx-serialization` 无法解析，导致模组未被识别；后续通过通用 JSON BOM 兼容处理解决。
- 当前标签：`enhancement`、`unreproducible`
- 建议标签：`bug`、`enhancement`（移除 `unreproducible`；新增 `bug`）。
- 更新理由：该问题已解决，不再使用 `unreproducible` 或 `known-issue`；同时保留 `enhancement` 并补 `bug`，以体现其跨越缺陷修复与通用 JSON BOM 基础设施改进的双重维度，不绑定 `game:eu5`。

### #432 关于<sprite>|GFX_$等的图片渲染

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/432
- 内容摘要：即使 sprite 匹配成功，快速文档也不渲染对应图片；维护者决定当前只渲染相关本地化文本，不扩展为任意图片渲染。
- 当前标签：`enhancement`、`language-features`
- 建议标签：`enhancement`、`language-features`、`ui`（新增 `ui`）。
- 更新理由：主题是快速文档的视觉渲染，补 `ui` 可与纯语言功能区分；游戏归属不够明确，按克制原则不补 `game:*`。

### #430 [Vic3] Geographic region short keys and their iterators are broken

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430
- 内容摘要：Vic3 地理区域短键及其 `any/every/ordered/random_*_in_<region>` 迭代器无法解析，配置未变但功能回退。
- 当前标签：`language-features`、`matching-and-resolution`、`regression`
- 建议标签：`language-features`、`matching-and-resolution`、`regression`、`game:vic3`、`false-positives`（新增 `game:vic3`、`false-positives`）。
- 更新理由：现有标签已抓住回退与匹配问题；误报表现为合法区域键被判无效，补 `false-positives` 与游戏标签更利于误报治理。

### #429 [Vic3] Plugin not correctly detecting used Parameters

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/429
- 内容摘要：参数化 scripted effect 中所有传入参数都被标为“已设置但未使用”，但必填参数缺失又能正确提示，已修复。
- 当前标签：`language-features`、`matching-and-resolution`
- 建议标签：`language-features`、`matching-and-resolution`、`bug`、`false-positives`（新增 `bug`、`false-positives`）。
- 更新理由：这是明确的参数使用检测误报缺陷而非普通增强，补 `bug` 与 `false-positives`；Vic3 仅为报载体，不绑定 `game:vic3`。

### #418 Leading blank is not trimmed when rendering loc text in inlay hints & Log text is not recognized as loc text when containing commands

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/418
- 内容摘要：内嵌提示未裁剪本地化开头的换行；`<effect>log` 中包含命令的文本未被识别为本地化，属回归。
- 当前标签：`language-features`、`regression`
- 建议标签：`language-features`、`regression`、`ui`（新增 `ui`）。
- 更新理由：问题落在内嵌提示（inlay hint）渲染，补 `ui` 可标记视觉呈现层；游戏归属不明确，不强行补游戏标签。

### #412 [功能回退][群星]内联脚本变量不能跳转

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/412
- 内容摘要：Stellaris 3.0.2 中内联脚本变量无法 `Ctrl+右键` 跳转，3.0.1 正常，已修复。
- 当前标签：`bug`、`regression`
- 建议标签：`bug`、`regression`、`language-features`（新增 `language-features`）。
- 更新理由：问题本质是通用引用/导航能力回退，补 `language-features` 可归入导航类回归；标题中的“群星”仅是偶发载体，不绑定 `game:stellaris`。

### #399 ColorField对于颜色类型大小写的匹配问题

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/399
- 内容摘要：`color_field` 能识别 `rgb { ... }`，但不能识别 `RGB { ... }`，附 HOI4 CWT 复现包。
- 当前标签：`language-infrastructure`
- 建议标签：`language-infrastructure`、`bug`、`config-system`（新增 `bug`、`config-system`）。
- 更新理由：这是底层类型匹配的大小写缺陷，属于 `bug` 与 `config-system`；HOI4 复现包仅为偶发载体，不绑定 `game:hoi4`。

### #390 Bug: Broken syntax highlighting on event targets

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/390
- 内容摘要：事件目标语法高亮整体偏移 `event_target:` 前缀长度，3.0.1 的近期修复引入，已修复。
- 当前标签：`bug`、`false-positives`、`language-features`
- 建议标签：`bug`、`false-positives`、`language-features`、`regression`（新增 `regression`）。
- 更新理由：报告明确“latest few fixes broke”，符合插件自身改动导致的回退；游戏归属不明确，不补 `game:*`。


### #386 Missing error on invalid syntax which can cause cascading errors in-game

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/386
- 内容摘要：块配置中的裸无效 token（如 `bar`）未报错，可能引发游戏端级联解析错误，已改进检查。
- 当前标签：`enhancement`、`language-features`
- 建议标签：`enhancement`、`language-features`、`config-system`（新增 `config-system`）。
- 更新理由：问题取决于“是否存在上下文配置”的判定，属于配置系统与检查逻辑的边界；报告未明确限定游戏，按克制原则不补 `game:*`。

### #385 Generated modifiers should not have case-sensitive parts

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/385
- 内容摘要：生成型 modifier 的插值部分在插件中区分大小写，但游戏内不区分，导致合法名称被拒。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`matching-and-resolution`（新增 `matching-and-resolution`）。
- 更新理由：问题本质是生成型 modifier 的名称大小写匹配规则，补 `matching-and-resolution`；示例游戏仅为偶发载体，不绑定 `game:stellaris`。


### #374 union与alias的解析失效问题

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/374
- 内容摘要：特定 union 中的 alias 无法识别与解析，附 HOI4 CWT 复现包，已修复并添加测试。
- 当前标签：`bug`、`config-system`、`false-positives`
- 建议标签：`bug`、`config-system`、`false-positives`、`matching-and-resolution`（新增 `matching-and-resolution`）。
- 更新理由：问题根因是 union/alias 的通用匹配逻辑，补 `matching-and-resolution`；HOI4 复现包仅为偶发载体，不绑定 `game:hoi4`。


### #343 [VIC3/EU5] Add support for turkish language or respect locales config

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/343
- 内容摘要：Vic3 官方提供土耳其语本地化，但插件未识别；维护者决定为 locale 配置增加 `supports: boolean` 字段。
- 当前标签：`enhancement`、`false-positives`
- 建议标签：`enhancement`、`false-positives`、`config-system`（新增 `config-system`）。
- 更新理由：解决方案落在 CWT locale 配置字段，属于通用配置能力，补 `config-system`；Vic3/EU5 仅为需求来源，不绑定 `game:vic3`/`game:eu5`。


### #338 [Jomini] Date field can be negative

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/338
- 内容摘要：Jomini 游戏允许公元前日期（如 `-43.1.1`），`date_field` 当前不接受负年份。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`game-compatibility`（新增 `game-compatibility`）。
- 更新理由：这是 Jomini 引擎日期行为差异导致的兼容性缺口，补 `game-compatibility` 比单纯 `enhancement` 更准确；游戏覆盖多个 Jomini 作品，按克制原则不补具体游戏。

### #336 规则文件中，仅单行的#### 切换视图异常

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/336
- 内容摘要：CWT 规则中只有单行 `####` 注释时，IDEA 切换呈现视图不可用；多行即可正常。
- 当前标签：`bug`、`language-features`
- 建议标签：`bug`、`language-features`、`ui`（新增 `ui`）。
- 更新理由：CWT 单行 `####` 注释的视图切换异常属于 CWT 语言功能层与 UI 的通用逻辑，补 `ui` 即可，不绑定 `config-system`。

### #333 [Vic3&EU5] DLC paths

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/333
- 内容摘要：Vic3/EU5 的 DLC 内容映射到与 `game` 相同路径，但插件未按 DLC 路径解析，导致事件视频等资源引用失败。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`bug`、`game:vic3`、`game:eu5`（新增 `bug`、`game:vic3`、`game:eu5`）。
- 更新理由：合法资源引用被误判，实质是缺陷而非纯增强；标题明确两类游戏。

### #331 [Stellaris] Compatible with `? =` (safe call assign operator) in `k? = v` since Stellaris 4.4

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/331
- 内容摘要：Stellaris 4.4 引入 `k? = v` 安全调用赋值，需要与 CK3/Vic3/EU5 的 `?=` 区分词法与解析。
- 当前标签：`enhancement`、`language-constructs`
- 建议标签：`enhancement`、`language-constructs`、`game:stellaris`、`game-compatibility`、`language-infrastructure`（新增 `game:stellaris`、`game-compatibility`、`language-infrastructure`）。
- 更新理由：明确由 Stellaris 4.4 上游语法变更驱动，需同时改 lexer/parser，补游戏、兼容与基础设施三个维度。

### #329 percentage_field with decimals

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/329
- 内容摘要：`position = { 19.7% 5.5% }` 使用 `percentage_field` 时因小数被误报错误。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`bug`、`config-system`（新增 `bug`、`config-system`）。
- 更新理由：合法语法被拒属于缺陷；`percentage_field` 是 CWT 数据类型，补 `config-system`。

### #327 Plugin not parsing my mod files

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/327
- 内容摘要：模组中的键/对象完全无法识别，重装与清缓存无效；升级到 `2.1.9-dev` 并重新索引后修复。
- 当前标签：`bug`
- 建议标签：`bug`、`caching-and-tracking`（新增 `caching-and-tracking`）。
- 更新理由：根因是索引/缓存状态而非语言语义，补 `caching-and-tracking` 便于归入缓存类问题。

### #314 [CK3] CSV issues

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/314
- 内容摘要：CK3 `definitions.csv` 存在重复列键 `0;0;0;0;x;x;`，且希望把某一列当作类型定义；维护者保留原版 CSV 现状。
- 当前标签：`config-system`、`enhancement`
- 建议标签：`config-system`、`enhancement`、`bug`、`language-infrastructure`（新增 `bug`、`language-infrastructure`）。
- 更新理由：CSV 解析属于底层语言基础设施；重复列键导致解析异常，补 `bug` 与 `language-infrastructure`；CK3 仅是报载体，不绑定 `game:ck3`。

### #296 [Vic3] Generated Loc Keys for Events are Sorted Incorrectly

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/296
- 内容摘要：为事件生成本地化键时，`t` 键与选项键的排序不符合预期（如 `.1.a` 排在 `.2.t` 前）。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`bug`、`language-features`（新增 `bug`、`language-features`）。
- 更新理由：输出顺序错误属于缺陷；本地化键生成属于语言功能，补 `bug` 与 `language-features`；Vic3 仅为报载体，不绑定 `game:vic3`。

### #291 [Vic3|EU5] Non number comparision (Formula)

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/291
- 内容摘要：Vic3/EU5 允许数值与 formula 块比较，近期比较逻辑改动后合法写法被标为无效。
- 当前标签：`bug`
- 建议标签：`bug`、`game:vic3`、`game:eu5`、`false-positives`、`regression`（新增后四项）。
- 更新理由：合法比较被误报，且由近期改动引入，符合 `false-positives` 与 `regression`；标题明确两类游戏。

### #288 [EU5] Validating Required Fields for INJECT Statements

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/288
- 内容摘要：EU5 `INJECT:city = { ... }` 注入已有对象时仍要求补齐全部必填字段，导致合法注入被误报。
- 当前标签：`bug`
- 建议标签：`bug`、`game:eu5`、`game:vic3`、`config-system`、`matching-and-resolution`（新增 `game:eu5`、`game:vic3`、`config-system`、`matching-and-resolution`）。
- 更新理由：问题涉及注入语义与必填字段匹配，补配置与匹配标签；`INJECT:` 必填字段校验适用于 Vic3 较新版本与 EU5 的定义注入引擎机制，故同时绑定 `game:eu5` 与 `game:vic3`。

### #285 [CK3] Falsely identifies unresolved expressions in traits, modifiers, etc.

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/285
- 内容摘要：CK3 原版 traits、modifiers 等扁平效果中的合法字符串被误报为未解析表达式，根因在 CWT 配置覆盖。
- 当前标签：`config-maintenance`
- 建议标签：`config-maintenance`、`bug`、`false-positives`、`game:ck3`（新增 `bug`、`false-positives`、`game:ck3`）。
- 更新理由：现有 `config-maintenance` 指向正确方向，但还需标记误报与游戏；否则无法与插件匹配缺陷区分。

### #284 [Vic3] Link regression because of script value implementation

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/284
- 内容摘要：Vic3 脚本值实现导致单次定义的 link 被判定为重复定义，2.1.4 引入，属回退。
- 当前标签：`config-system`、`enhancement`
- 建议标签：`config-system`、`enhancement`、`bug`、`regression`（新增 `bug`、`regression`）。
- 更新理由：标题自带 “regression”；问题不是功能请求而是通用缺陷回退，需补 `bug` 与 `regression`，不绑定 `game:vic3`。

### #279 [Vic3] Scripted triggers not being recognized

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/279
- 内容摘要：Vic3 参数化与普通 scripted trigger 均被报 `Cannot resolve data source`，重装与失效缓存无效。
- 当前标签：`bug`、`config-system`
- 建议标签：`bug`、`config-system`、`false-positives`（新增 `false-positives`）。
- 更新理由：合法 scripted trigger 被误报，补 `false-positives`；Vic3 仅为报载体，不绑定 `game:vic3`。

### #277 All concepts are angler 所有的本地化文件中concept都显示渔夫

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/277
- 内容摘要：所有 `['concept_XXX']` 悬浮与跳转都错误指向 `concept_angle`，失效缓存后会在少数概念间变化，属缓存串扰。
- 当前标签：`bug`
- 建议标签：`bug`、`caching-and-tracking`（新增 `caching-and-tracking`）。
- 更新理由：现象随缓存失效变化，明确属于缓存与索引问题，补 `caching-and-tracking`；不绑定具体游戏标签。

### #274 [Vic3/EU5] Detect subtypes for definition injections

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/274
- 内容摘要：`REPLACE_OR_CREATE` 与 `REPLACE` 注入应识别完整类型及子类型，否则上下文无关的 journal entry 会被误判。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`game:vic3`、`game:eu5`、`config-system`、`matching-and-resolution`（新增后四项）。
- 更新理由：定义注入属于配置与匹配系统；标题明确两类游戏。

### #273 [Vic3/EU5] `REPLACE_OR_CREATE` not detected as type

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/273
- 内容摘要：`REPLACE_OR_CREATE` 会创建类型并保证存在，但插件未将其识别为类型；维护者表示暂无简洁支持方案。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`game:vic3`、`game:eu5`、`config-system`、`known-issue`（新增后四项）。
- 更新理由：维护者明确“no ideas to support except refactoring”，属于已知但暂难实现的限制，补 `known-issue` 而非 `not-planned`。

### #271 common/script_values/ 的同一文件下的不同script value 的complex_trigger_modifier 的parameters 存在异常解析的情况（stellaris 文件夹）（缓存问题）

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/271
- 内容摘要：同一文件中后出现的 `complex_trigger_modifier.parameters` 被解析成第一个 script value 的参数，标题已注明缓存问题。
- 当前标签：`bug`
- 建议标签：`bug`、`caching-and-tracking`（新增 `caching-and-tracking`）。
- 更新理由：标题已注明缓存问题，补 `caching-and-tracking` 即可；Stellaris 仅为报载体，不绑定 `game:stellaris`。

### #264 [Vic3/EU5] Script Value and Static Value

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/264
- 内容摘要：Script Value 与 Static Value 在 Vic3/EU5 中可像普通 value link 一样引用，但插件尚不能按链接映射。
- 当前标签：`config-system`、`enhancement`
- 建议标签：`config-system`、`enhancement`、`game:vic3`、`game:eu5`、`matching-and-resolution`（新增后三项）。
- 更新理由：主题是值链接映射与匹配规则；标题明确两类游戏。

### #252 支持 VIC3 和 EU5 中的定义注入特性

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/252
- 内容摘要：希望支持 Vic3/EU5 的 `inject:xxx = { ... }` 定义注入与替换特性，早期已实现基础能力。
- 当前标签：`config-system`、`enhancement`
- 建议标签：`config-system`、`enhancement`、`game:vic3`、`game:eu5`、`matching-and-resolution`（新增后三项）。
- 更新理由：定义注入涉及配置与匹配；标题明确两类游戏。

### #243 生成本地化时，某些缺失的本地化未被包含

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/243
- 内容摘要：`desc = xxx.desc` 与选项 `name = xxx` 等缺失本地化未被“生成全部缺失本地化”包含；维护者确认当前设计如此。
- 当前标签：`bug`
- 建议标签：`bug`、`language-features`、`designed-so`（新增 `language-features`、`designed-so`）。
- 更新理由：维护者明确“确实是目前设计如此”，补 `designed-so`；问题属于本地化生成功能，补 `language-features`，不绑定具体游戏标签。


### #230 [2.0.7] Mod config menu is gone

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/230
- 内容摘要：2.0.7 起模组设置子菜单不再显示模组配置入口，无法查看依赖/版本，属 UI 回退。
- 当前标签：`bug`
- 建议标签：`bug`、`ui`、`regression`（新增 `ui`、`regression`）。
- 更新理由：问题表现为菜单入口消失，属于 UI 回退；版本对比明确为 2.0.7 引入。

### #229 [2.0.7] Broken parameterized effects

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/229
- 内容摘要：2.0.7 中 Vic3/EU5 参数化 scripted effect 的参数被标为“不支持”且使用处被标“未使用”，2.0.6 正常。
- 当前标签：`bug`
- 建议标签：`bug`、`regression`、`language-constructs`（新增 `regression`、`language-constructs`）。
- 更新理由：明确的版本回退；参数化效果属于语言构造，补 `regression` 与 `language-constructs`；Vic3/EU5 仅为报载体，不绑定游戏标签。

### #226 [EU5] Messed up Paradox Files view

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/226
- 内容摘要：EU5 多入口目录导致 Paradox Files 视图把 `main_menu`、`loading_screen`、`ingame` 的同名目录合并，导航困难；维护者确认合并视图是有意设计。
- 当前标签：`enhancement`、`designed-so`
- 建议标签：`enhancement`、`designed-so`、`ui`、`game:eu5`（新增 `ui`、`game:eu5`）。
- 更新理由：主题是文件视图 UI；`designed-so` 已说明合并设计，补 UI 与 EU5 便于后续可选分组开关的检索。

### #220 [EU5] Multi Parameter Link/Trigger

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/220
- 内容摘要：EU5 多参数 link/trigger 已受支持，但分隔符与插件预期不同，需要按 EU5 语法调整匹配。
- 当前标签：`config-system`、`enhancement`
- 建议标签：`config-system`、`enhancement`、`game:eu5`、`matching-and-resolution`（新增 `game:eu5`、`matching-and-resolution`）。
- 更新理由：主题是多参数匹配规则；标题明确 EU5。

### #196 key0 = { { key1 = …… key2 = …… } }写法解析异常，需要修复

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/196
- 内容摘要：嵌套匿名块 `key0 = { { key1 = ... key2 = ... } }` 解析异常，需要修复。
- 当前标签：`bug`
- 建议标签：`bug`、`language-infrastructure`（新增 `language-infrastructure`）。
- 更新理由：问题位于脚本块解析/文法层，补 `language-infrastructure` 可与语言功能缺陷区分；游戏归属不明确，不补游戏标签。

### #187 For 'Tiger' inspection, make detailed highlight severities configurable in inspection panel

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/187
- 内容摘要：希望把单一 Tiger 检查拆成多个细粒度 inspection，以便分别配置 IDE 严重级别。
- 当前标签：`enhancement`
- 建议标签：`enhancement`、`integrations`、`ui`（新增 `integrations`、`ui`）。
- 更新理由：Tiger 是外部工具集成；诉求落在 inspection 设置面板的 UI 粒度，补两个模块标签。

### #164 Plugin breaks Menus and Toolbars editor

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/164
- 内容摘要：打开 IDEA 的 Menus and Toolbars 编辑器并点击 Add 时，因 `String` 无法转换为 `Group` 抛 `ClassCastException`，禁用插件可规避。
- 当前标签：`bug`
- 建议标签：`bug`、`ide-compatibility`（新增 `ide-compatibility`）。
- 更新理由：异常源于平台 UI/动作 API 兼容问题，而非脚本语义；补 `ide-compatibility` 比普通 `bug` 更可检索。


### #143 cwt图片渲染规则待支持

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/143
- 内容摘要：区划配置中 `icon = "icon[gfx/...]"` 指定图标时，背景渲染应由 `GFX_$_bg` 转为 `GFX_[icon]_bg`。
- 当前标签：`config-system`、`enhancement`
- 建议标签：`config-system`、`enhancement`、`ui`（新增 `ui`）。
- 更新理由：诉求是配置驱动的图片渲染，补 `ui` 可与纯配置解析区分。

### #136 [VIC3/CK3] Problems with `?=` operator

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/136
- 内容摘要：`?=` 运算符直接作用于值时解析错误，Vic3/CK3 中应视为合法，已从 `#102` 拆分并修复。
- 当前标签：`bug`
- 建议标签：`bug`、`game:vic3`、`game:ck3`、`game-compatibility`、`language-infrastructure`（新增后四项）。
- 更新理由：`?=` 是 Jomini 系游戏语法差异，需改词法/解析；补两类游戏、兼容与基础设施标签。

### #128 [VIC3/CK3] Add Tiger validator support to Plugin

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/128
- 内容摘要：希望集成 Tiger 校验器，为 Vic3/CK3 模组提供外部验证能力，2.0.0-dev 基本完成。
- 当前标签：`integrations`
- 建议标签：`integrations`、`game:vic3`、`game:ck3`（新增 `game:vic3`、`game:ck3`）。
- 更新理由：现有 `integrations` 已准确；标题明确支持两类游戏，补游戏标签便于按游戏追踪工具集成。


### #104 There is a problem with the new ?= operator when it is directly on a value.

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/104
- 内容摘要：`?=` 直接作用于值时解析错误，Vic3/CK3 均合法；通过修改 flex 文件修复。
- 当前标签：`bug`
- 建议标签：`bug`、`game:vic3`、`game:ck3`、`game-compatibility`、`language-infrastructure`（新增后四项）。
- 更新理由：与 `#136` 同类，属于 Jomini 系运算符词法差异；补游戏、兼容与基础设施标签。


### #86 Date Validation and ?= does not work for Victoria 3

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/86
- 内容摘要：Vic3 日期无法校验、`?=` 无法使用；后续确认 JVM 日期格式应为 `yyyy.M.d`，`?=` 与 `=` 可互换。
- 当前标签：`bug`
- 建议标签：`bug`、`game:vic3`、`language-infrastructure`、`game-compatibility`（新增后三项）。
- 更新理由：日期与运算符都是 Vic3 语法/解析差异，补游戏、基础设施与兼容标签。


### #57 Update Pls.OpenInSteamWebsite action text overrides for 2024.1

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/57
- 内容摘要：IDEA 2024.1 起 “Reveal In / Open In” 动作使用新的 `RevealInPopup` place ID，插件需更新动作文本覆盖。
- 当前标签：`bug`
- 建议标签：`bug`、`ide-compatibility`、`integrations`（新增 `ide-compatibility`、`integrations`）。
- 更新理由：这是明确的平台升级兼容问题，且涉及 Steam 网站跳转集成，补两个维度。

### #36 Diagrams are broken permanently after changing scope/scope type

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/36
- 内容摘要：生成科技图后再修改 scope/scope type，科技图与事件图永久变为空白，刷新数据模型与清缓存均无效。
- 当前标签：`bug`
- 建议标签：`bug`、`extensions`、`ui`（新增 `extensions`、`ui`）。
- 更新理由：图表能力属于 Diagrams 扩展集成，且表现为 UI 渲染空白；补两个模块标签。

### #28 Error on generating Technology Tree Diagram

- 链接：https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/28
- 内容摘要：Windows 下生成科技树图时因路径中出现 `C:` 触发 `InvalidPathException`，已修复。
- 当前标签：`bug`
- 建议标签：`bug`、`extensions`、`ui`（新增 `extensions`、`ui`）。
- 更新理由：与 `#36` 同属 Diagrams 扩展的图表生成问题，补 `extensions` 与 `ui` 可建立图表问题集合。

## 5. 无需更新标签的 Closed Issues 汇总清单（183）

| 编号 | 标题 | 大致内容 | 当前标签 | 保留说明 |
| --- | --- | --- | --- | --- |
| [#459](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/459) | idea堆栈报错 | Stellaris 项目下 IDE 堆栈报错，附 `idea.log`；已在 `v3.1.0-dev` 修复。 | `bug` `ide-compatibility` | 不绑定具体游戏标签，现有 `bug` `ide-compatibility` 已覆盖核心语义 |
| [#458](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/458) | 舰船区段本地化链接丢失 | Stellaris `section_template` 中定义的键值不再显示本地化提示，本地化侧也无法索引到区段文件，属回归。 | `bug` `language-features` `regression` | 不绑定具体游戏标签，现有 `bug` `language-features` `regression` 已覆盖核心语义 |
| [#413](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/413) | [stellairs]群星，cwt规则新格式写法的支持需要——前缀+key匹配对应的&lt;sprite&gt; | [stellairs]群星，cwt规则新格式写法的支持需要——前缀+key匹配对应的&lt;sprite&gt; | `completeness` `config-system` `enhancement` `matching-and-resolution` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#396](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/396) | IDE Freeze | IDE Freeze | `performance` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#389](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/389) | complex_enum的匹配问题 | `complex_enum` 的 `enum_name` 不匹配纯数字键，附 HOI4 CWT 复现包，已修复并添加测试。 | `bug` `config-system` | 不绑定具体游戏标签，现有 `bug` `config-system` 已覆盖核心语义 |
| [#387](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/387) | localisation_links elements with data_source = value[something] lead to conflicts | localisation_links elements with data_source = value[something] lead to conflicts | `bug` `false-positives` `language-constructs` `regression` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#383](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/383) | Complex trigger modifier parameters required type spills into all properties of the object | `complex_trigger_modifier` 的参数必填类型扩散到整个对象，连 `trigger` 属性也被误判，3.0.0 不存在、3.0.1 出现。 | `bug` `false-positives` `regression` | 不绑定具体游戏标签，现有 `bug` `false-positives` `regression` 已覆盖核心语义 |
| [#369](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/369) | Definitions with names containing spaces aren't resolved correctly | 定义名称包含空格时补全与解析不正确，`"spaced out"` 无法解析而 `"huge"` 正常，已修复。 | `bug` `false-positives` | 不绑定具体游戏标签，现有 `bug` `false-positives` 已覆盖核心语义 |
| [#363](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/363) | 跳转到被重载的定义时失效 | 跳转到被重载的定义时失效 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#357](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/357) | False positives for unresolved text format references in localisation files | False positives for unresolved text format references in localisation files | `bug` `false-positives` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#351](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/351) | Is it possible to have horizontal brace matching inside SGUI? | Is it possible to have horizontal brace matching inside SGUI? | `discuss` `language-constructs` `language-features` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#348](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/348) | [Stellaris] script_value reference broken | [Stellaris] script_value reference broken | `bug` `false-positives` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#347](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/347) | Missing localizations false positive | Vic3 科技定义位于子目录时，已存在的本地化被误报缺失，纹理链接也异常，已修复。 | `bug` `false-positives` | 不绑定具体游戏标签，现有 `bug` `false-positives` 已覆盖核心语义 |
| [#345](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/345) | Improve inspections for file charset and file encoding, fix false positives | Improve inspections for file charset and file encoding, fix false positives | `enhancement` `false-positives` `language-features` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#344](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/344) | [Jomini] On action event type validation wrong | [Jomini] On action event type validation wrong | `ep-system` `false-positives` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#342](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/342) | [Feature Request] On action scope inheritance | Vic3 `on_action` 已声明 scope，但子 on_action 不继承父作用域，希望支持逐级继承。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#341](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/341) | Define reference broken for Jomini | Define reference broken for Jomini | `language-constructs` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#340](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/340) | Parameterized localization key reference | EU5 `set_loc_key` 参数会引用一组带前后缀的本地化键，希望插件按参数值生成完整本地化引用并支持补全/跳转。 | `completeness` `config-system` `enhancement` `matching-and-resolution` | 不绑定具体游戏标签，现有 `completeness` `config-system` `enhancement` `matching-and-resolution` 已覆盖核心语义 |
| [#339](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/339) | [Linux] Plugin unable to find EU5 game directory on Linux | [Linux] Plugin unable to find EU5 game directory on Linux | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#335](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/335) | [Jomini] Absolute paths are valid | [Jomini] Absolute paths are valid | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#334](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/334) | [Jomini] Mixed event namespaces | [Jomini] Mixed event namespaces | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#332](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/332) | [Jomini] Asset files support inline math | [Jomini] Asset files support inline math | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#330](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/330) | Improve support for scope field expressions and value field expressions: compatible with nested dynamic value expressions | Improve support for scope field expressions and value field expressions: compatible with nested dynamic value expressions | `bug` `language-constructs` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#326](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/326) | 切换游戏类型问题 | 切换游戏类型问题 | `bug` `caching-and-tracking` `regression` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#324](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/324) | Nested Subtypes in types localisation | Nested Subtypes in types localisation | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#323](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/323) | 添加模组依赖失效问题 | 添加模组依赖失效问题 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#289](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/289) | Refactoring via inlining doesn't substitute parameters | Refactoring via inlining doesn't substitute parameters | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#278](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/278) | Arguments with value `no` are not recognized as required arguments | Arguments with value `no` are not recognized as required arguments | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#272](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/272) | 封装的[[参数]]的提示逻辑错误相关问题 | 封装的[[参数]]的提示逻辑错误相关问题 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#262](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/262) | `replace_scopes` not applied on sub blocks | `replace_scopes` not applied on sub blocks | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#261](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/261) | Case Insensitive Enums | Case Insensitive Enums | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#260](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/260) | type_key_filter导致不解析异常 | type_key_filter导致不解析异常 | `bug` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#259](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/259) | [Vic 3] PLS Hangs while indexing game files | [Vic 3] PLS Hangs while indexing game files | `performance` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#254](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/254) | [Vic3] `from_argument` links accept scope links in different format | [Vic3] `from_argument` links accept scope links in different format | `bug` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#253](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/253) | Priorities not applied correctly | Priorities not applied correctly | `bug` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#251](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/251) | 支持在规则文件中通过特定的选项注释注入规则 | 支持在规则文件中通过特定的选项注释注入规则 | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#244](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/244) | IDE lags and crashes involves to recursive invocation of inline script in a specific situation | IDE lags and crashes involves to recursive invocation of inline script in a specific situation | `bug` `performance` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#242](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/242) | Possible IDE freeze involves `ParadoxAnalyzeManager.getFileInfo` | Possible IDE freeze involves `ParadoxAnalyzeManager.getFileInfo` | `performance` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#241](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/241) | Exception in version 2.0.7 | Exception in version 2.0.7 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#239](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/239) | Error when opening a project | 打开项目时报 “Outdated stub in index”，涉及 Stellaris `00_scripted_effects.txt`，维护者建议失效缓存并重启。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#235](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/235) | [EU5] `date_field` variants | [EU5] `date_field` variants | `config-system` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#232](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/232) | [EU5] Double name localizations | [EU5] Double name localizations | `config-system` `question` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#231](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/231) | [EU5] Mod metadata issue | [EU5] Mod metadata issue | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#224](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/224) | [EU5] Add support for Europa Universalis V | [EU5] Add support for Europa Universalis V | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#221](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/221) | [EU5] How to map locations? | [EU5] How to map locations? | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#195](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/195) | Victoria 3 - Referenced localization is in the wrong language | Victoria 3 - Referenced localization is in the wrong language | `bug` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#193](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/193) | [stellairs]群星，cwt规则新格式写法的支持需要 | [stellairs]群星，cwt规则新格式写法的支持需要 | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#186](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/186) | com.intellij.openapi.diagnostic.RuntimeExceptionWithAttachments: Read access is allowed from inside read-action only (see Application.runReadAction()); | com.intellij.openapi.diagnostic.RuntimeExceptionWithAttachments: Read access is allowed from inside read-action only (see Application.runReadAction()); | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#184](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/184) | 再《群星》中使用插件显示的首选语言好像有点不对劲 | 再《群星》中使用插件显示的首选语言好像有点不对劲 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#176](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/176) | cwt规则编写结构正常 但部分无法正常适用（表现为参数无高亮，找不到定义） | cwt规则编写结构正常 但部分无法正常适用（表现为参数无高亮，找不到定义） | `bug` `config-system` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#165](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/165) | 《群星》在编写事件时好像完全不会补全了 | 《群星》在编写事件时好像完全不会补全了 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#163](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/163) | [CK3] Gene tags / Single scalar with multiple definitions separated by comma | [CK3] Gene tags / Single scalar with multiple definitions separated by comma | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#162](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/162) | [CK3] Partial localisation key / localisation key with suffix | [CK3] Partial localisation key / localisation key with suffix | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#161](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/161) | Using single alias for a type | Using single alias for a type | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#160](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/160) | [CK3] Complex enum `int = enum_name` not possible | CK3 纹章模板使用纯数字键，希望在 `complex_enum` 中支持 `int = enum_name`；维护者建议改用 `scalar` 匹配任意属性键。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#159](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/159) | [CK3] Add file `lines.lines` to Paradox script file name patterns | [CK3] Add file `lines.lines` to Paradox script file name patterns | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#158](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/158) | 【Bug】使用 lea_up 缩写检索 cwt 规则自动补全时部分规则缺失 | 使用 `lea_up` 缩写检索 CWT 规则补全时只返回部分结果，堆栈中的异常已修复。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#156](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/156) | scripted effect/trigger的tag optimize_memory错误提示：没有正确解析规则文件。插件版本：2.0.0-dev | scripted effect/trigger的tag optimize_memory错误提示：没有正确解析规则文件。插件版本：2.0.0-dev | `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#155](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/155) | 自定义cwt规则：dynamic_values嵌入提示##hint = xxx失效 插件版本：2.0.0-dev | 自定义cwt规则：dynamic_values嵌入提示##hint = xxx失效 插件版本：2.0.0-dev | `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#154](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/154) | [2.0] Issues with the Dev Build | [2.0] Issues with the Dev Build | `bug` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#153](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/153) | Local variable, defined inside nested inline_script but passed from the outside as a parameter is not recognized. | Local variable, defined inside nested inline_script but passed from the outside as a parameter is not recognized. | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#151](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/151) | Local variable, defined inside inline_script but passed from the outside as a parameter is not recognized. | Local variable, defined inside inline_script but passed from the outside as a parameter is not recognized. | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#150](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/150) | [CK3] Provinces | [CK3] Provinces | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#148](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/148) | [CK3] `date_field` definition only supports four digits for year & `MM.DD` `date_field` | [CK3] `date_field` definition only supports four digits for year & `MM.DD` `date_field` | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#145](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/145) | Parse and show Type level comments in autocomplete | 希望在引用类型时于补全/悬浮中显示类型级注释，便于查看 scripted trigger/effect 文档。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#144](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/144) | cwt规则的type_key_filter &lt;&gt; xxx失效 | cwt规则的type_key_filter &lt;&gt; xxx失效 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#141](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/141) | [Stellaris] Indexing process should not rely on non-indexed file data | [Stellaris] Indexing process should not rely on non-indexed file data | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#140](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/140) | localisation_links 在本地化的无法跳转bug及&lt;key&gt;支持 | localisation_links 在本地化的无法跳转bug及&lt;key&gt;支持 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#139](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/139) | dds图片加载异常，无法正确预览 | dds图片加载异常，无法正确预览 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#138](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/138) | MOD制作过程中，遇到黄标提示，点击之后提示插件出现问题 | MOD制作过程中，遇到黄标提示，点击之后提示插件出现问题 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#135](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/135) | 带数字点位的区间规则解析异常 | 带数字点位的区间规则解析异常 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#134](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/134) | [Vic3] Mods are not correctly detected | [Vic3] Mods are not correctly detected | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#133](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/133) | Scripted Triggers detection fails sometimes | Scripted Triggers detection fails sometimes | `bug` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#132](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/132) | Icon detection unreliable | Icon detection unreliable | `bug` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#131](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/131) | Only numbers in event names | Only numbers in event names | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#130](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/130) | 更好的对嵌套的块的支持 / Bette support for nested blocks | 更好的对嵌套的块的支持 / Bette support for nested blocks | `bug` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#129](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/129) | 更好的对模版表达式规则的支持 / Better template expression config support | 更好的对模版表达式规则的支持 / Better template expression config support | `bug` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#127](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/127) | Indexing Errors when working with Localizations | Indexing Errors when working with Localizations | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#122](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/122) | Non-Stellaris games raise warning if modifier icon doesn't exist | Non-Stellaris games raise warning if modifier icon doesn't exist | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#121](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/121) | Complex enums only accept `enum_name = scalar`, not `enum_name = bool` or `enum_name = int` | Complex enums only accept `enum_name = scalar`, not `enum_name = bool` or `enum_name = int` | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#126](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/126) | [CK3] Types inside other types do not register correctly | [CK3] Types inside other types do not register correctly | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#125](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/125) | Support links from data with input scope other than `any` | `from_data = yes` 的 link 默认输入 scope 为 `any`，与 CK3 `special_guest:` 仅限 `activity` 冲突；后确认是提问者 `input_scope` 拼写错误。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#123](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/123) | [CK3] Supports `type_key_prefix` in cwt configs, which is currently only used in ck3's `scripted_effects.cwt` | [CK3] Supports `type_key_prefix` in cwt configs, which is currently only used in ck3's `scripted_effects.cwt` | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#124](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/124) | [CK3] `&lt;parameter&gt; = &lt;link&gt;` is not recognized | [CK3] `&lt;parameter&gt; = &lt;link&gt;` is not recognized | `designed-so` | `designed-so` 已说明设计边界，保留 |
| [#115](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/115) | [Vic3] DDS Preview Issues | [Vic3] DDS Preview Issues | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#114](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/114) | 当一个mod依赖两个以上的mod时，父mod不能相互调用，得全部相互添加依赖才能调用 | 当一个mod依赖两个以上的mod时，父mod不能相互调用，得全部相互添加依赖才能调用 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#113](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/113) | 在《群星》中使用时，编写本地化文件时的可以选择颜色的快捷工具框没有了 | 在《群星》中使用时，编写本地化文件时的可以选择颜色的快捷工具框没有了 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#112](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/112) | Support Victoria 3 sound effects | Support Victoria 3 sound effects | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#111](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/111) | Support Victoria 3 metadata.json | Support Victoria 3 metadata.json | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#110](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/110) | 为什么维多利亚3根目录识别不出来（Why can't the directory of Victoria 3 be recognized?） | Vic3 根目录无法识别，维护者建议使用最新 IDEA 与插件版本。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#108](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/108) | Support using inline math block as scripted variable value | Support using inline math block as scripted variable value | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#106](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/106) | Victoria 3 Provinces Problem | Victoria 3 Provinces Problem | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#105](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/105) | ide有很多这样的错误提示 | ide有很多这样的错误提示 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#103](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/103) | Victoria 3 has one more type of color: hsv360 | Victoria 3 has one more type of color: hsv360 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#101](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/101) | Victoria 3 link Comparisons | Victoria 3 link Comparisons | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#100](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/100) | disableLogger is evil | disableLogger is evil | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#99](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/99) | Victoria 3 CWT type filepath has inconsistent results | Victoria 3 CWT type filepath has inconsistent results | `bug` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#98](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/98) | Victoria 3 Strange Localisation parsing errors | Victoria 3 Strange Localisation parsing errors | `bug` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#97](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/97) | Support Vic3 defines | Support Vic3 defines | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#96](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/96) | 本地化工具栏BUG | 本地化工具栏BUG | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#95](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/95) | 封装内  参数&lt;域&gt; 后面写码不会正常解析 | 封装内  参数&lt;域&gt; 后面写码不会正常解析 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#94](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/94) | CWT解析器，文件文本变更时重新解析花费了比预期更多的时间 | CWT解析器，文件文本变更时重新解析花费了比预期更多的时间 | `performance` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#93](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/93) | 允许在内联脚本文件中引用其使用位置的本地封装变量 / Allow to use local scripted variables from usage locations in inline script files  | 允许在内联脚本文件中引用其使用位置的本地封装变量 / Allow to use local scripted variables from usage locations in inline script files  | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#92](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/92) | 颜色问题白色背景下颜色符号看不清 | 颜色问题白色背景下颜色符号看不清 | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#91](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/91) | Unable to set game directory for Vic 3 | Vic3 游戏目录无法设为库；后续确认选择 `Victoria 3` 目录即可正常工作。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#90](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/90) | Plugin inserts / to "Stellaris standard library" and attempts to scan whole hard drive | Plugin inserts / to "Stellaris standard library" and attempts to scan whole hard drive | `performance` `question` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#89](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/89) | Not working for Crusader Kings 2 because it does not have launcher-settings.json | Not working for Crusader Kings 2 because it does not have launcher-settings.json | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#88](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/88) | Stellaris - show a warning if is_triggered_only = yes is missing in an event | Stellaris - show a warning if is_triggered_only = yes is missing in an event | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#87](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/87) | 在某些情况下本地化显示错位 | 在某些情况下本地化显示错位 | `bug` `unreproducible` | `unreproducible` 已记录闭环时的复现状态，保留 |
| [#85](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/85) | Simple CWT Definition not Working | Simple CWT Definition not Working | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#84](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/84) | Victoria 3 filepath mod vs. game assets | Victoria 3 filepath mod vs. game assets | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#83](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/83) | Builtin Victoria 3 CWT files are Victoria 2 files | Builtin Victoria 3 CWT files are Victoria 2 files | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#82](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/82) | IntelliJ Freezes when Indexing | IntelliJ Freezes when Indexing | `performance` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#81](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/81) | Allow referencing an existing cwt configuration. | Allow referencing an existing cwt configuration. | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#80](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/80) | Parameters are not validated when parameter is of type scope, and the value passed is of type system_link | Parameters are not validated when parameter is of type scope, and the value passed is of type system_link | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#79](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/79) | Scope parameter that has defined type in cwt configs does not correctly switch scope if used to change scope. | Scope parameter that has defined type in cwt configs does not correctly switch scope if used to change scope. | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#78](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/78) | push/replace_scope does not work on event targets | push/replace_scope does not work on event targets | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#76](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/76) | Using `single_alias[trigger_clause]` in cwt extended definition parameters does not seem to work, nor using a multiple config type work as expected. | Using `single_alias[trigger_clause]` in cwt extended definition parameters does not seem to work, nor using a multiple config type work as expected. | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#75](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/75) | CTRL+B should allow moving between definition (of scripted effect, trigger, etc) and its extended cwt config if it exists | 希望 `Ctrl+B` 能在 scripted effect/trigger 定义与其扩展 CWT 配置之间跳转；后续确认已有相关能力。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#74](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/74) | Scripted effect not recognized, nor its cwt config. | Scripted effect not recognized, nor its cwt config. | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#73](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/73) | Allow wildcard/template expression for parameter context_key | Allow wildcard/template expression for parameter context_key | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#72](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/72) | Paramaters that are multi line trigger blocks do not type inference correctly. | Paramaters that are multi line trigger blocks do not type inference correctly. | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#71](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/71) | Some effects change root scopes | Some effects change root scopes | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#70](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/70) | Typing inline_script does not show autocomplete | Typing inline_script does not show autocomplete | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#69](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/69) | Allow specifying a trigger/effect blocks scope somehow through cwt configs if it cannot be inferred  | Allow specifying a trigger/effect blocks scope somehow through cwt configs if it cannot be inferred  | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#68](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/68) | Allow, through cwt configs, to somehow make an inline parameter inherit the context/config of its parent/inline, specifically useful for code blocks. | Allow, through cwt configs, to somehow make an inline parameter inherit the context/config of its parent/inline, specifically useful for code blocks. | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#67](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/67) | `no` should be a valid value for an optional parameter in scripted effects, values and triggers. | `no` should be a valid value for an optional parameter in scripted effects, values and triggers. | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#66](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/66) | Parameters in cwt configs do not get auto completed if they cannot be inferred or are not present in the inline/scripted_effect etc | Parameters in cwt configs do not get auto completed if they cannot be inferred or are not present in the inline/scripted_effect etc | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#65](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/65) | Single quotes strings seem to not be accepted by the plugin as valid, while the game does not mind them | Single quotes strings seem to not be accepted by the plugin as valid, while the game does not mind them | `question` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#64](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/64) | Parameters of inlines show as unused if they cannot be inferred correctly even if declared in cwt config. | 内联参数已在 CWT 中声明，但因无法正确推断仍被标为未使用，属于误报。 | 无标签 | 早期零标签历史闭环 Issue，按历史封存原则不追溯回填 |
| [#63](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/63) | 钢铁雄心4 Expression几乎不可读 | 钢铁雄心4 Expression几乎不可读 | `config-maintenance` | `config-maintenance` 已指向配置维护，保留 |
| [#62](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/62) | Deadlock during script localization idexing | Deadlock during script localization idexing | `bug` `duplicate` `performance` | 已标记 `duplicate`，保留 |
| [#61](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/61) | 钢四国家新建国家颜色未知 | 钢四国家新建国家颜色未知 | `config-maintenance` | `config-maintenance` 已指向配置维护，保留 |
| [#59](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/59) | Intellij freezes while editing inline scripts | Intellij freezes while editing inline scripts | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#58](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/58) | Parameters that are used only as conditionals in scripted effects/triggers do not show up in quick doc | Parameters that are used only as conditionals in scripted effects/triggers do not show up in quick doc | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#56](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/56) | Support for Database Concepts | Support for Database Concepts | `config-system` `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#55](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/55) | Supports inline script usage in multiline parameter values | Supports inline script usage in multiline parameter values | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#54](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/54) | Inference for inline_script parameters from usages | Inference for inline_script parameters from usages | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#52](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/52) | Event Files for CK3 are broken, syntax is not understood | Event Files for CK3 are broken, syntax is not understood | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#51](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/51) | 无法解析使用了scripted_variables的参数预设值 | 无法解析使用了scripted_variables的参数预设值 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#50](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/50) | Job modifiers inherit icons in game, but are marked as missing by plugin | Job modifiers inherit icons in game, but are marked as missing by plugin | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#49](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/49) | [1.1.5] Cannot finish indexing when using this plugin for EU4 modding | [1.1.5] Cannot finish indexing when using this plugin for EU4 modding | `performance` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#48](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/48) | [1.1.5] IDE freezes sometimes when loading autocomplete/intellisense for localization | [1.1.5] IDE freezes sometimes when loading autocomplete/intellisense for localization | `performance` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#47](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/47) | [1.1.4] Parameters with defaults passed to script values cause highlight errors. | [1.1.4] Parameters with defaults passed to script values cause highlight errors. | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#45](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/45) | Parameter of type scope in scripted effects breaks highlighting/does not get inferred by what is passed  | Parameter of type scope in scripted effects breaks highlighting/does not get inferred by what is passed  | `designed-so` `enhancement` | `designed-so` 已说明设计边界，保留 |
| [#44](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/44) | Ascension Perks allows tradition swaps, plugin recognizes them but no syntax highlighting | Ascension Perks allows tradition swaps, plugin recognizes them but no syntax highlighting | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#43](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/43) | Renaming a scripted modifier does not change the localizaiton key name | Renaming a scripted modifier does not change the localizaiton key name | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#42](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/42) | council_demand property is missing from cwt tools config | council_demand property is missing from cwt tools config | `config-system` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#41](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/41) | Generate all missing localisation for jobs should generate the locs for autogenerated modifiers too | Generate all missing localisation for jobs should generate the locs for autogenerated modifiers too | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#40](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/40) | Non necessary localization is marked as missing for thing marked with `is_capped_by_modifier = no` | Non necessary localization is marked as missing for thing marked with `is_capped_by_modifier = no` | `config-system` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#39](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/39) | Parameter with default used as scope in script value causes error in highlighting. | Parameter with default used as scope in script value causes error in highlighting. | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#38](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/38) | Using a parameter with a negative sign for a value causes error highlight. | Using a parameter with a negative sign for a value causes error highlight. | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#37](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/37) | Scripted variable should be valid tokens for script values parameters | Scripted variable should be valid tokens for script values parameters | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#35](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/35) | Conflicting scopes for inline scripts disables autocompletion inside. | Conflicting scopes for inline scripts disables autocompletion inside. | `designed-so` `enhancement` | `designed-so` 已说明设计边界，保留 |
| [#34](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/34) | Ctrl+1 does not work in some inspections related to inline scripts. | Ctrl+1 does not work in some inspections related to inline scripts. | `designed-so` `enhancement` | `designed-so` 已说明设计边界，保留 |
| [#33](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/33) | Renaming/refacotring name of inline replaces all instances in files with the file name only, no path. | Renaming/refacotring name of inline replaces all instances in files with the file name only, no path. | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#32](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/32) | Renaming inlines does not refresh/invalidate the cache, resulting them in being highlighted in red. Restarting IDE fixes it. | Renaming inlines does not refresh/invalidate the cache, resulting them in being highlighted in red. Restarting IDE fixes it. | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#31](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/31) | Extreme CPU use when (I think) resolving very large localisation files | Extreme CPU use when (I think) resolving very large localisation files | `performance` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#30](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/30) | Conditional [[param]...] in scripted_triggers/effects/values have highlight issues when incorporated with prefixes/suffices | Conditional [[param]...] in scripted_triggers/effects/values have highlight issues when incorporated with prefixes/suffices | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#29](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/29) | Passing parameter with defaults to script values results in syntax error highlight | Passing parameter with defaults to script values results in syntax error highlight | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#27](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/27) | Inline script syntax highlighting inside parameter values for triggers/modifiers etc. | Inline script syntax highlighting inside parameter values for triggers/modifiers etc. | `enhancement` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#26](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/26) | Inline scripts hightlight issue when used in economic_categories and game_concepts | Inline scripts hightlight issue when used in economic_categories and game_concepts | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#25](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/25) | CK3 Modding: Plugin produces IDE Errors upon code inspection | CK3 Modding: Plugin produces IDE Errors upon code inspection | `bug` `config-system` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#24](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/24) | [群星] 在更改了最大ethic/civic数量后自定义国家仍然会提示ethic和civic过多 | [群星] 在更改了最大ethic/civic数量后自定义国家仍然会提示ethic和civic过多 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#23](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/23) | 还是群星，似乎不会解析interface中的.gfx文件，导致事件等等一系列东西无法读图 | 还是群星，似乎不会解析interface中的.gfx文件，导致事件等等一系列东西无法读图 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#22](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/22) | 新版本事件代码检测BUG | 新版本事件代码检测BUG | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#21](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/21) | 群星，新建目录 | 群星，新建目录 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#19](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/19) | [Bug][0.9.8] 读取dds时，对于同类型的dds，有些成功有些失败。 | [Bug][0.9.8] 读取dds时，对于同类型的dds，有些成功有些失败。 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#18](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/18) | stellaris颜色模板还是没法用 | stellaris颜色模板还是没法用 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#16](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/16) | [Bug] [Master] 代码比对时没有把自身排除 | [Bug] [Master] 代码比对时没有把自身排除 | `not-planned` | 已标记 `not-planned`，保留 |
| [#15](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/15) | 群星文本颜色插件失效（没有弹出选框），同时报错 | 群星文本颜色插件失效（没有弹出选框），同时报错 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#14](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/14) | 奇怪报错，暂不知效果为何 | 奇怪报错，暂不知效果为何 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#13](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/13) | 只能读取动态肖像而不能读取静态肖像 | 只能读取动态肖像而不能读取静态肖像 | `bug` `config-system` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#12](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/12) | 插件报错, 文件无法加载 | 插件报错, 文件无法加载 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#11](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/11) | Stack Overflow Errors with 0.7.13-bugfix1 | Stack Overflow Errors with 0.7.13-bugfix1 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#10](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/10) | Support for HoI4 is almost completely broken | Support for HoI4 is almost completely broken | `config-maintenance` | `config-maintenance` 已指向配置维护，保留 |
| [#9](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/9) | Exception on project load | Exception on project load | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#8](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/8) | Continued Inability to set the CK3 game folder as a library | Continued Inability to set the CK3 game folder as a library | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#7](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/7) | Cannot choose path for library using CK3 | Cannot choose path for library using CK3 | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#6](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/6) | Bugs in translation | Bugs in translation | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#4](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/4) | Cyan color support in localisation | Cyan color support in localisation | `bug` `config-system` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#3](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/3) | .${gameType} file is ignored | .${gameType} file is ignored | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |
| [#2](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/2) | NullPointerException when opening project | NullPointerException when opening project | `bug` | 现有标签已覆盖主要语义，历史闭环无需回填 |

## 6. 可直接执行的收敛清单

本章把最终建议收敛为可直接用于 `gh issue edit` 的批次，区分“立即执行集”与“保留不改动/仅作历史记录项”。完整逐条字段仍以第 3、4 章为准，本章只列动作。

### 6.1 立即执行集（A）：Open Issues（12 个）

- `#46`：补 `language-constructs`、`matching-and-resolution`。
- `#53`：补 `game:ck3`、`config-maintenance`。
- `#60`：补 `language-infrastructure`。
- `#102`：补 `game:vic3`、`language-infrastructure`。
- `#109`：补 `game:vic3`、`game:ck3`、`language-infrastructure`。
- `#137`：补 `game:vic3`、`game:ck3`。
- `#142`：补 `config-system`、`matching-and-resolution`、`false-positives`（不绑定 `game:vic3`）。
- `#149`：补 `game:ck3`。
- `#194`：补 `language-features`（不绑定 `game:stellaris`）。
- `#263`：补 `language-infrastructure`（不绑定 `game:vic3`/`game:eu5`）。
- `#400`：补 `bug`（保留 `not-planned`，不绑定 `game:hoi4`）。
- `#433`：补 `enhancement`（不使用 `duplicate`，保留 Open 独立讨论）。

### 6.2 立即执行集（B）：近期高价值 / 语义纠偏的 Closed Issues（50 个）

按编号倒序，未列出的 Closed Issue 均保留不改动。

- `#464`：补 `ui`、`game:stellaris`。
- `#456`：补 `game:stellaris`。
- `#451`：补 `game:vic3`、`game-compatibility`。
- `#438`：移除 `unreproducible`，补 `bug`（保留 `enhancement`）。
- `#432`：补 `ui`。
- `#430`：补 `game:vic3`、`false-positives`。
- `#429`：补 `bug`、`false-positives`。
- `#418`：补 `ui`。
- `#412`：补 `language-features`。
- `#399`：补 `bug`、`config-system`。
- `#390`：补 `regression`。
- `#386`：补 `config-system`。
- `#385`：补 `matching-and-resolution`。
- `#374`：补 `matching-and-resolution`。
- `#343`：补 `config-system`。
- `#338`：补 `game-compatibility`。
- `#336`：补 `ui`（不绑定 `config-system`）。
- `#333`：补 `bug`、`game:vic3`、`game:eu5`。
- `#331`：补 `game:stellaris`、`game-compatibility`、`language-infrastructure`。
- `#329`：补 `bug`、`config-system`。
- `#327`：补 `caching-and-tracking`。
- `#314`：补 `bug`、`language-infrastructure`（不绑定 `game:ck3`）。
- `#296`：补 `bug`、`language-features`。
- `#291`：补 `game:vic3`、`game:eu5`、`false-positives`、`regression`。
- `#288`：补 `game:eu5`、`game:vic3`、`config-system`、`matching-and-resolution`。
- `#285`：补 `bug`、`false-positives`、`game:ck3`。
- `#284`：补 `bug`、`regression`。
- `#279`：补 `false-positives`。
- `#277`：补 `caching-and-tracking`。
- `#274`：补 `game:vic3`、`game:eu5`、`config-system`、`matching-and-resolution`。
- `#273`：补 `game:vic3`、`game:eu5`、`config-system`、`known-issue`。
- `#271`：补 `caching-and-tracking`。
- `#264`：补 `game:vic3`、`game:eu5`、`matching-and-resolution`。
- `#252`：补 `game:vic3`、`game:eu5`、`matching-and-resolution`。
- `#243`：补 `language-features`、`designed-so`。
- `#230`：补 `ui`、`regression`。
- `#229`：补 `regression`、`language-constructs`。
- `#226`：补 `ui`、`game:eu5`。
- `#220`：补 `game:eu5`、`matching-and-resolution`。
- `#196`：补 `language-infrastructure`。
- `#187`：补 `integrations`、`ui`。
- `#164`：补 `ide-compatibility`。
- `#143`：补 `ui`。
- `#136`：补 `game:vic3`、`game:ck3`、`game-compatibility`、`language-infrastructure`。
- `#128`：补 `game:vic3`、`game:ck3`。
- `#104`：补 `game:vic3`、`game:ck3`、`game-compatibility`、`language-infrastructure`。
- `#86`：补 `game:vic3`、`language-infrastructure`、`game-compatibility`。
- `#57`：补 `ide-compatibility`、`integrations`。
- `#36`：补 `extensions`、`ui`。
- `#28`：补 `extensions`、`ui`。

### 6.3 保留不改动 / 仅作历史记录项（186 个）

- Open（3 个）：`#77`、`#157`、`#325`，现有标签已覆盖核心语义，无需更新。
- Closed（183 个）：
  - 早期零标签历史闭环 Issue（10 个）：`#64`、`#75`、`#91`、`#110`、`#125`、`#145`、`#158`、`#160`、`#239`、`#342`，放弃回填，按历史封存原则不追溯。
  - 本轮移除 `game:*` 后无需其他调整（7 个）：`#347`、`#369`、`#383`、`#389`、`#458`、`#459`、`#340`，不绑定具体游戏标签，现有标签已覆盖核心语义。
  - 其余 166 个历史闭环 Issue：见第 5 章，不机械回填。

### 6.4 执行后核验清单

- 使用 `gh issue view <N> --json labels` 抽查 10% 的更新条目，确认没有误删既有标签。
- 统计 `gh label list` 的实际使用情况，确认 `game:vic3`、`game:eu5`、`game:ck3`、`game:stellaris`、`ui`、`extensions` 已从 0 变为非零，`game:hoi4` 与 `ai` 仍为 0 且有明确说明。
- 复查 `#438` 是否已移除 `unreproducible`；复查 `#433` 未加 `duplicate` 但已补 `enhancement` 且保持 Open。
- 本报告与 `documents/notes/reports.md` 索引已在本次定向修订中同步更新；Issue 标签的线上执行仍不在本次修订范围内。

