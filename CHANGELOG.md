# Changelog

## Unreleased

- [ ] 优化合并索引的构建逻辑，减少耗时 / Optimize the building logic of the merged index to reduce time consumption
- [ ] 分析与优化构建索引时的性能和内存占用 / Analyze and optimize performance and memory during indexing
- [ ] 分析与优化完成项目分析后的性能和内存占用 / Analyze and optimize performance and memory after finishing project analysis

## 3.1.2

## 3.1.1 - 2026-12-18

- [x] 重构 AI 模块并移除 `LangChain4J` 依赖：改用基于 JDK `HttpClient` 与 Kotlin 协程的轻量客户端（显著瘦身插件包体积），采用 `Protocol -> Provider -> Model` 三层提供商体系（支持主流官方、聚合中转站与本地 Ollama 预设、模型拉取与快速选型、思考能力识别与安全最低思考等级控制）、独立可控上下文注入（参数/封装变量级联、游戏概念双路径解析与跨语言防目标语泄露）、静态英文提示词与按需脱敏审计基础设施，并完善设置持久化与分块默认阈值 / Refactor the AI module and remove `LangChain4J` dependencies: switch to a lightweight client built on JDK `HttpClient` and Kotlin coroutines (significantly slimming the plugin package), adopt a three-layer `Protocol -> Provider -> Model` system (with official/aggregator/Ollama presets, model fetching and fast selection, thinking capability detection, and safe lowest-thinking-level control), independent controllable context injection (cascading parameter/scripted-variable resolution, dual-path game concepts, and target-locale leak prevention), static English prompts, and opt-in redacted audit infrastructure, while refining settings persistence and chunking defaults
- [x] 统一并优化 AI 与非 AI 本地化操纵入口（动作与意向）的后台进度展示与状态通知，支持实时文件/条目进度、分块计数及思考阶段提示 / Unify and enhance background progress indicators and status notifications across AI and non-AI localisation manipulation actions and intentions, supporting live file/entry progress, chunk counters, and thinking stage hints
- [x] 优化四门语言（CWT、Paradox Script、Paradox Localisation、Paradox CSV）的词法高亮器实现：改为静态优化映射查表以消除分支匹配与临时数组分配，并移除冗余的 `*HighlighterColorSets` 定义 / Optimize lexical syntax highlighters across all four languages (CWT, Paradox Script, Paradox Localisation, Paradox CSV) to use static optimized map lookups without per-token branching or temporary array allocation, and remove redundant `*HighlighterColorSets` definitions
- [x] 清理与调整部分基础架构及合规细节：下沉通用 JSON 扩展并修复非美化模式下的缩进校验异常，移除未使用的属性键值 PSI 代码注入器与冗余 Markdown 管理器，整理数据/展示模型与文本校验器，并补全代码级衍生文件的上游版权声明与清理历史残留声明行 / Clean up and refine core infrastructure and license compliance: extract shared JSON helpers and fix indent validation in non-pretty mode, remove unused property key/value PSI code injectors and redundant Markdown manager, reorganize data/presentation models and text validators, and add upstream copyright notices to derived files while cleaning obsolete header lines
- [x] 修复自 IDEA 2026.1 起无法从快速文档等 `BrowserUtil` 入口通过 `steam://` 自定义协议链接正确打开 Steam 客户端的问题，并优化自定义链接的协程调度与上下文传递 / Fix the issue since IDEA 2026.1 where `steam://` custom protocol links from quick documentation and other `BrowserUtil` entries failed to open the Steam client, and refine coroutine dispatching and context propagation for custom URLs
- [x] 修复若干词法、语法与语言编辑器缺陷：修正本地化概念命令折叠占位符条件反转、脚本条件块展示文本缺失 `!` 前缀、Paradox Script 误用 CWT 字符串字面量词法器、CWT 与脚本属性键查看实现选区偏移错误、行首语言区域/本地化键判定不可达分支、`cwt.editor.wordSelection` 包名拼写错误，以及本地化/脚本/CSV PSI 工厂与删除器边界问题 / Fix several lexical, syntax, and editor defects: inverted folding placeholder conditions for localisation concept commands, missing `!` prefix in script conditional block presentable text, misused CWT string literal lexer in Paradox Script, wrong implementation selection end offset for CWT/script property keys, unreachable branch in line-start locale/key detection, `cwt.editor.wordSelection` package typo, and edge-case bugs in localisation/script/CSV PSI factories and removers
- [x] 修复与优化若干规则系统及表达式匹配与解析问题：`Scalar` 匹配现兼容内联数学表达式，修复解析带引号的本地化参数传入键（如 `"MAX" = $MAX$`、`"$MAX$" = $MAX$`）构建合并索引时的字符串越界异常，恢复 CWT `subtype[...]` 子类型表达式符号收集，并修复 `CwtLinkConfig` 解析、本地化命令匹配、`inherit` 选项标志、空行规则属性评估、子类型属性匹配顺序与大小写不敏感字符串集合优化器的缺陷 / Fix and enhance config matching and expression resolution: `Scalar` matching now supports inline math expressions, fix `StringIndexOutOfBoundsException` when building the merged index for quoted localisation parameter arguments (such as `"MAX" = $MAX$` and `"$MAX$" = $MAX$`), restore CWT `subtype[...]` symbol collection, and fix bugs in `CwtLinkConfig` resolution, localisation command matching, `inherit` option metadata, empty row attribute evaluation, subtype property matching order, and case-insensitive string-set interning
- [x] 修复若干作用域、参数提示、语言注入、代码补全与引用解析缺陷：修正参数值语言注入引号剥离与本地化富文本注入区间偏移、带引号脚本值管道符及前置插值参数提示偏移、动态与推断作用域解析、内联脚本重解析修改追踪器刷新竞态、多处补全边界与过滤（含条件块替换损坏 PSI、`InsertHandler` 越界及不完整动态链接补全）、概念命令重命名链路及脚本值/事件引用分派问题 / Fix several scope, parameter-info, language injection, completion, and reference resolution defects: fix quote stripping in parameter-value injection and off-by-one range length in localisation rich-text injection, fix pipe and prefix-interpolation offsets in quoted script-value parameter info, fix dynamic/inferred scope resolution and inline-script reparse modification-tracker refresh race, fix completion bounds and filtering (including PSI mutation in conditional blocks, `InsertHandler` EOF bounds, and incomplete dynamic link completion), and fix concept command renaming and script-value/event reference dispatch
- [x] 修复若干代码检查、快速文档、生成、重构与导航层级缺陷：补全内联脚本及 scripted effect/trigger 重构与检查的间接递归及冲突检测、修正本地化上下文 modifier 条件与主键开关误读、跨语言封装变量替换残留 `$...$`、`%%` 标签重复计数、`FromLocale` 生成保留外层引号、`UnmatchedFileInspection` 基类与 CSV 检查抑制器类型、CWT 选项标志文档分派、5 个内联处理器提前中止用法搜索、引入封装变量锚点与 `@` 前缀丢失、`canConvertToSafeForm` 参数遮蔽、调用层级跳过本地化富文本子节点，以及复杂枚举规则符号搜索失败的问题 / Fix several inspection, quick-doc, generation, refactoring, and hierarchy defects: complete indirect recursion and conflict detection across inline-script and scripted effect/trigger refactoring and inspections, fix modifier condition and primary-key misreads in localisation context, cross-language variable replacement leftovers, `%%` tag double-counting, outer quotes in `FromLocale` generation, `UnmatchedFileInspection` superclasses and CSV suppressor target type, CWT option-flag doc dispatch, premature exit in 5 inline processors, scripted-variable anchoring and missing `@` prefix, `canConvertToSafeForm` parameter shadowing, skipped localisation rich-text nodes in callee hierarchy, and complex enum config symbol search
- [x] 修复若干图片处理、图表、工具与流解析缺陷：图片格式转换与并发渲染改为临时文件校验后原子落位以避免并发竞争或失败误删已有目标文件，修复群星科技树图表属性筛选状态保留错误、节点图标路径缺少前导 `/`、Tiger 检查结果混合路径分隔符拆分文件分组、32 位 Windows 注册表 Steam 路径键重复，以及 SSE `retry:` 收到非法值时被清空的问题 / Fix several image, diagram, tool, and stream-parsing defects: validate temp files before atomic moves in image conversion and concurrent rendering to prevent races or deleting existing targets on failure, fix attribute filter retention in Stellaris tech-tree settings, missing leading `/` in node icon paths, split file groups on mixed path separators in Tiger lint results, duplicate 32-bit Windows registry key for Steam path resolution, and clearing SSE `retry:` on invalid values
- [x] 改进测试数据 / Improve test data
- [x] 补充测试用例 / Add test cases

## 3.1.0 - 2026-12-01

- [x] 将插件主仓库许可证从 MIT 迁移至 GNU GPL-3.0，自此版本起生效 / Switch the plugin repository license from MIT to GNU GPL-3.0, effective from this version
- [x] 将最低支持平台版本升级至 IntelliJ IDEA 2026.3 (`263`)，语言基线升级至 Kotlin 2.4.21-RC，编译目标与运行环境提升至 JDK 25 / Bump minimum supported platform baseline to IntelliJ IDEA 2026.3 (`263`), Kotlin to 2.4.21-RC, and compile target/runtime to JDK 25
- [x] 迁移至现代 IntelliJ 263 平台 API，清理过时的 252-262 兼容分支与反射兜底，并修正运行时类型契约与折叠选区行为 / Migrate to modern IntelliJ 263 platform APIs, clean legacy 252-262 compatibility branches and reflection fallbacks, and fix runtime type contracts and folding selection behavior
- [x] 重整维护者文档架构与代理引导体系，废除 `ai-notes/` 双轨制并拆分路线图、提案、评估、测试与基准测试专册 / Reorganize maintainer documentation and agent guidance, deprecating `ai-notes/` and splitting roadmap, proposals, evaluations, testing, and benchmarking guides
- [x] 将代理配置目录标准化为 `.agents/` 并落地首批项目级 Skill（`release`、`grammar-kit-codegen`、`issue-triage`、`config-sync`） / Standardize agent configuration under `.agents/` and add initial project skills (`release`, `grammar-kit-codegen`, `issue-triage`, `config-sync`)
- [x] 修复 Markdown 内联代码与链接引用在 IDEA 2026.3 中的兼容性问题，支持内联代码符号重命名并补充相关测试 / Fix Markdown inline code and link reference compatibility in IDEA 2026.3, support renaming for inline code symbols, and add related tests
- [x] 修复部分定义（如 Stellaris `section_template` 与 `civic`）在子类型下声明的本地化与图片因构造期提前初始化而丢失的 BUG / Fix the bug where subtype-declared localisations and images for some definitions (e.g., Stellaris `section_template` and `civic`) were lost due to eager constructor initialization ([#458](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/458), [#464](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/464))
- [x] 修复若干扩展点缓存在类初始化期间因并发取消或无读锁引发 `ExceptionInInitializerError` 的 BUG，并将 EP 缓存统一迁移至惰性初始化 / Fix `ExceptionInInitializerError` caused by cancellation or missing read access during class initialization of EP caches by migrating EP caches to lazy initialization ([#459](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/459))
- [x] 修复快速文档中普通定义图标被误按内联文本图标高度上限缩小的问题 / Fix the bug where regular definition icons in quick documentation were erroneously downscaled by the text-icon height limit ([#464](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/464))
- [x] 修复模板、标签集合与名字格式别名在规则展开等缺少所属规则的场景下被误判为不匹配的问题：匹配器现改为通过模拟规则继续匹配，避免 `should_be_involved` 等位置误报 *无法解析数据源* / Fix the regression where template, tags, and name-format aliases failed to match during config expansion when no owning config was available: matchers now fall back to a mock config, preventing false *unresolved data source* errors in places such as `should_be_involved` ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430), [#468](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/468))
- [x] 在集成设置页面补全 `eu5-tiger` 与 `hoi4-tiger` 配置入口，并完善快速文档图片缩放的边界处理 / Expose `eu5-tiger` and `hoi4-tiger` configuration entries in integration settings and refine edge cases of quick documentation image scaling
- [x] 修复扩展复杂枚举值图标资源路径缺失、脚本参数实参拼写检查词元错误及若干界面文案与参考文档偏差 / Fix the missing icon path for extended complex enum values, incorrect spellchecker token type for script arguments, and minor UI/reference documentation wording issues

## 3.0.7 - 2026-11-24

- [x] [stellaris] [inspection] 兼容 Stellaris 4.6+ 中 common/name_lists 脚本文件不再使用 UTF-8 BOM 的变更 / Compatible with the change in Stellaris 4.6+ that script files under common/name_lists no longer use UTF-8 BOM ([#456](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/456))

## 3.0.6 - 2026-11-19

- [x] 修复作用域链接（如 `owner = { ... }`）会被误报为“匹配多个存在冲突的规则”的BUG：子句中的规则均为别名引用时，块内容无法参与区分 / Fix the bug where a scope link (e.g., `owner = { ... }`) was reported as a conflicting expression: the block content could not distinguish the clauses when all of their configs are alias references ([#284](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/284))
- [x] 修复别名规则声明处显式使用的 `==` 分隔符在内联后丢失的BUG，从而能够正确地检查比较运算符 / Fix the bug where the `==` separator explicitly used by an alias config was lost when inlining it, so that comparison operators can be checked correctly
- [x] 修复 Victoria 3 本地化命令（如 Concept 数据函数）中使用引号转义修饰符 `|q` 时中断语法解析的BUG / Fix the bug where Victoria 3 localization commands (e.g., Concept data functions) broke syntax parsing when using the quote escape modifier `|q` ([#451](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/451))
- [x] 扩展图片格式转换动作以支持转换为 `PNG`、`JPG`、`GIF`、`DDS` 与 `TGA`，并重构为基于协程的异步执行流程以防止冻结 IDE / Extend the convert-image-format actions to support `PNG`, `JPG`, `GIF`, `DDS`, and `TGA`, and refactor them into a coroutine-based asynchronous flow to avoid freezing the IDE
- [x] 重构并优化事件树与科技树图表的数据加载和展示管线，在后台预加载节点展示模型并隔离图片物化阶段，大幅缓解打开或刷新图表时的 UI 冻结问题 / Refactor and optimize the data loading and presentation pipeline for event-tree and tech-tree diagrams by preloading node models and isolating image materialization in the background, significantly alleviating UI freezes
- [x] 为外部工具下载等场景增加自动重试与实时速率/大小详情提示，并完善多项通用基础设施配置 / Add automatic retry and real-time speed/size details for downloads such as external tools, and improve various infrastructure options
- [x] 优化图片渲染与外部工具流式读取的多级缓存策略：引入按像素权重有界的内存图片缓存与 `JBImageIcon` 复用以避免重复物化，并合并并发解码请求 / Improve the multi-level caching strategy for image rendering and external-tool stream reading: add a pixel-weighted bounded in-memory image cache and `JBImageIcon` reuse to avoid repeated materialization, and coalesce concurrent decode requests
- [x] 图片磁盘缓存改为临时文件校验后原子落位，补充 PNG 完整性轻校验与运行期解码失败自愈，并增强清理器对占位图、工具缓存、孤儿临时文件与空目录的处理 / Write image disk caches to temporary files and move them atomically after validation, add lightweight PNG integrity checks and runtime decode-failure recovery, and enhance the cleaner for placeholders, tool caches, orphan temp files, and empty directories

## 3.0.5 - 2026-11-03

- [x] 在快速文档中直接渲染片段的相关本地化 / Render related localisations directly in quick docs for snippets ([#432](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/432)) 
- [x] 优化命令行执行逻辑和图片处理逻辑，以避免可能的 IDE 冻结 / Optimize the command-line execution logic and image processing logic to avoid possible IDE freezes ([#396](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/396))
- [x] 修复插件在 IDEA 2026.3 EAP 中存在的兼容性问题 / Fix the compatibility issues of the plugin in IDEA 2026.3 EAP
- [x] 修复 CWT 文件和脚本文件的结构视图无法正常显示的回归BUG（自插件版本 3.0.3） / Fix the regression bug where the structural view of CWT files and script files cannot display correctly (since plugin version 3.0.3)
- [x] 修复脚本文件在导航栏中会错误地使用整个文件文本作为展示文本的BUG / Fix the bug where the script file incorrectly uses the entire file text as the display text in the navigation bar
- [x] 修复属性值为单别名时，作为属性键的模板表达式无法被正确解析的BUG（如 `alias[trigger:some_<type>] = single_alias_right[some_clause]`） / Fixed the bug where, when a property value is a single alias, the template expression used as the property key could not be resolved correctly (e.g., `alias[trigger:some_<type>] = single_alias_right[some_clause]`) ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] 使用 kotlinx-serialization 解析 JSON 文件/文本时，应额外兼容 UTF-8 BOM / When using kotlinx-serialization to parse JSON files/text, it should additionally be compatible with UTF-8 BOM ([#438](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/438))
- [x] 完善基准测试 / Improve benchmarks
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 3.0.4 - 2026-10-07

- [x] Leading blank is not trimmed when rendering loc text in inlay hints & Log text is not recognized as loc text when containing commands ([#418](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/418))
- [x] [Vic3] Plugin not correctly detecting used Parameters ([#429](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/429))
- [x] [Vic3] Geographic region short keys and their iterators are broken ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] 初步支持片段匹配，新增数据类型 `DefinitionSnippet` 和 `LocalisationSnippet`，以匹配作为完整的定义引用或本地化引用的一部分的字符串（数据表达式示例：`<sprite>|GFX_$` `localisation|$_desc`） / Initial support for snippet matching, with new data types `DefinitionSnippet` and `LocalisationSnippet`, used to match strings that are part of a complete definition reference or localisation reference (data expression examples: `<sprite>|GFX_$` `localisation|$_desc`) ([#340](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/340), [#413](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/413))
- [x] 完善规则匹配逻辑，新增数据类型 `WildcardAny` 和 `WildcardLiteral`，作为特殊变体，当匹配候选项过多，或者无法进一步确定时使用（数据表达式：`$$any` `$$literal`） / Refine the config matching logic by adding the new data types `WildcardAny` and `WildcardLiteral` as special variants, to be used when there are too many matching candidates or when no further determination can be made (data expressions: `$$any` `$$literal`)
- [x] 整理和完善与规则匹配和数据类型相关的注释和文档 / Organize and improve the comments and documentation related to config matching and data types
- [x] 将 JSON 序列化框架从 jackson 改为 kotlinx-serialization / Change the JSON serialization framework from jackson to kotlinx-serialization
- [x] 不再显式排除 jackson 依赖，以解决插件在 IDEA 2026.3 eap 中存在的兼容性问题 / No longer explicitly exclude the jackson dependency, to resolve the compatibility issue in IDEA 2026.3 EAP
- [x] 将 *优先级规则* 重命名为 *覆盖规则*，同步更改相关的代码、文档和规则文件 / Rename *priority config* to *override config*, update related code, documentation, and config files accordingly
- [x] 确认各个游戏的覆盖策略，完善相关的规则文件（`00_overrides.cwt` 和 `overrides.cwt`） / Confirm override strategies for each game, improve related config files (`00_overrides.cwt` and `overrides.cwt`)
- [x] 优化模板表达式的匹配与解析逻辑，以更好地支持不完整模式 / Optimize the matching and resolution logic of template expressions to better support incomplete-mode. ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 3.0.3 - 2026-09-23

- [x] 修复与内联脚本参数的参数值的规则推断逻辑相关的一个回归BUG / Fix a regression bug related to the config inference logic for parameter values of inline script parameters ([#412](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/412))
- [x] 修复要匹配的表达式带参数时，可能无法正确地匹配常量字符串的问题（例如 `triggered_$PARAM$_modifier` VS `triggered_ship_modifier`） / Fix the issue where parameterized expressions may not correctly match constant strings (e.g., `triggered_$PARAM$_modifier` VS `triggered_ship_modifier`)
- [x] 修复要匹配的表达式带参数时，无法正确地匹配键为常量的别名规则的问题（例如 `remove_$SCOPE_TYPE$_flag` VS `alias[effect:remove_ship_flag] = value[ship_flag]`） / Fix the issue where parameterized expressions cannot correctly match alias configs whose keys are constants (e.g., `remove_$SCOPE_TYPE$_flag` VS `alias[effect:remove_ship_flag] = value[ship_flag]`)
- [x] 仅在需要进一步匹配时，才会内联（并匹配）别名规则，从而优化性能 / Alias configs are inlined (and matched) only when further matching is required, thereby optimizing performance
- [x] 修复来自语言注入的代码高亮可能错误地被直接的代码高亮覆盖的问题 / Fix the issue where code highlighting from language injection may be incorrectly overridden by direct code highlighting
- [x] 修复某些来自 `MissingExpressionInspection` 的误报 / Fix some false positives from `MissingExpressionInspection`
- [x] 修复某些来自 `TooManyExpressionInspection` 的误报 / Fix some false positives from `TooManyExpressionInspection`
- [x] 从脚本成员评估作用域上下文时，跳过表达式（通常是属性键）带参数的情况 / When evaluating the scope context from script members, skip cases where expressions (usually property keys) are parameterized
- [x] 优化表达式带参数时，并集规则（unionConfig）和别名规则（aliasConfig）的匹配与展开的逻辑，从而避免意外的 OOM / Optimize the matching and expansion logic for union configs and alias configs when expressions are parameterized, avoiding unexpected OOM
- [x] 匹配数据类型 `Parameter`（`$parameter`）时，要求必须形如标识符，并且不允许带参数 / When matching the data type `Parameter` (`$parameter`), it is required to be in the form of an identifier and is not allowed to be parameterized
- [x] 将数据类型 `CwtDataTypes.Template` 移出模式感知的数据类型，不再适用于模式匹配（例如，匹配扩展规则的名字时） / Move the data type `CwtDataTypes.Template` out of pattern-aware data types; it is no longer applicable to pattern matching (for example, when matching the names of extension configs).
- [x] 将数据表达式 `wildcard_scalar` 改为 `$literal`（匹配任意作为字面量的表达式） / Change data expression `wildcard_scalar` to `$literal` (matches any literal expressions)
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 3.0.2 - 2026-09-08

- [x] Generated modifiers should not have case-sensitive parts ([#385](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/385))
- [x] Missing error on invalid syntax which can cause cascading errors in-game ([#386](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/386))
- [x] complex_enum的匹配问题 ([#389](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/389))
- [x] Bug: Broken syntax highlighting on event targets ([#390](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/390))
- [x] 修正的名字、名字和描述的本地化键名、图标对应的文件名全部改为忽略大小写 / Make names, loc keys of names and descriptions, file names of icons, for modifier, all case-insensitive
- [x] 将代码检查 `ConflictingResolvedExpressionInspection` 重命名为 `ConflictingExpressionInspection` 并默认禁用，避免误报和误导 / Rename code inspection `ConflictingResolvedExpressionInspection` to `ConflictingExpressionInspection` and disable it by default to avoid false positives and misleading results
- [x] 清理和完善各个 lexer 和 parser / Cleanup and improve lexers and parsers
- [x] 完善脚本文件的 lexer：不区分颜色类型的大小写（如 `RGB { 0 255 255}`） / Improve lexer for script files: ignore case for color types (e.g., `RGB { 0 255 255}`) ([#399](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/399))
- [x] 完善脚本文件的 lexer：完善对高级插值语法的支持（如 `a_$b$_[[c]d]_e`） / Improve lexer for script files: improve support for advanced interpolations (e.g., `a_$b$_[[c]d]_e`
- [x] 完善作用域的匹配和合并逻辑，兼容并集作用域（如 Stellaris 4.4 中新增的 `carrier`） / Improve the match and merge logic for scopes, make compatible with union types (e.g., `carrier` newly added in Stellaris 4.4)
- [x] 完善字面量的加引号/去括号逻辑，进行更严格的检查以避免意外行为 / Improve the quoting/unquoting logic for literals, apply stricter validations to avoid unexpected behaviors
- [x] 完善代码检查 `UnresolvedExpressionInspection`，提高严格程度和准确性 / Improve the code inspection `UnresolvedExpressionInspection`, enhance its strictness and accuracy
- [x] 完善测试用例 / Improve test cases
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 3.0.1 - 2026-08-05

- [x] 定义名应允许为任意字符串字面量（而非仅限合法的标识符） / Definition names should be allowed to be any string literals (not just valid identifiers) ([#369](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/369))
- [x] 对于上下文规则和期望的规则，在检查前展开规则，包括并集（`union[x]`）和别名（`alias_keys_field[x]`） / For context configs and expected configs, expand before checking, including unions (`union[x]`) and aliases (`alias_keys_field[x]`)
- [x] 完善 `ParadoxExecutableFileBasedGameMetadataProvider`，修复回归 BUG / Improve `ParadoxExecutableFileBasedGameMetadataProvider`, fix regression ([#339](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/339))
- [x] 修复对于 `alias[x] = union[y]`，匹配逻辑不符合预期的问题 / Fix a bug where for `alias[x] = union[y]`, the match logic does not work as expected ([#374](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/374))
- [x] 分析与优化构建索引时的性能和内存占用 / Analyze and optimize performance and memory during indexing
- [x] 分析与优化完成项目分析后的性能和内存占用 / Analyze and optimize performance and memory after finishing project analysis
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 3.0.0 - 2026-07-13

- [x] 将插件重命名为 *Paradox Chronicle*，同步更新代码、文档、社区等处的插件名、简介文本和描述文本 / Rename plugin to *Paradox Chronicle*, synchronously update the plugin name, introduction text and description text in code, documentation, community, etc.
- [x] 完善引用约束，在必要时兼容并集类型和别名类型，避免一些语言功能因未兼容而无法适用 / Improve reference constraints, be compatible with union types and alias types when necessary, prevent some language features from being unavailable due to incompatibility
- [x] 完善本地化文件的 lexer：更好的对可选空白和高级插值语法（如 `a_$p$_[b]`）的支持） / Improve lexer for localisation files: better support for optional blank and advanced interpolation syntax (e.g., `a_$p$_[b]`)
- [x] 在脚本文件中的用引号括起的字符串表达式中，提供括号匹配和补全 / Provide brace match and completion for quoted string expressions in script files ([#351](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/351))
- [x] False positives for unresolved text format references in localisation files ([#357](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/357))
- [x] 改为为内联脚本文件提供编辑器通知，而非代码检查，以避免无法适用于非项目文件 / Provide editor notifications instead of code inspections for inline script files instead to avoid not working on non-project files
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## Previous Changelogs

### [Changelog 2.x.x](documents/changelogs/CHANGELOG_2.x.x.md)

### [Changelog 1.x.x](documents/changelogs/CHANGELOG_1.x.x.md)

### [Changelog 0.x.x](documents/changelogs/CHANGELOG_0.x.x.md)