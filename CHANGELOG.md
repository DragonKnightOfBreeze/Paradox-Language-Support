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

## 2.2.0 - 2026-07-05

- [x] Missing localizations false positive ([#347](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/347))
- [x] [Stellaris] script_value reference broken [#348](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/348)
- [x] 修复本地化悬浮工具栏无法正常显示的BUG / Fix a bug where the localisation floating toolbar cannot be displayed properly
- [x] 对于 *模式感知的数据类型*，除了 *常量/模板/ANT路径模式/正则* 之外，额外支持 *GLOB模式* / For *pattern-aware data types*, in addition to *constants/templates/ANT path patterns/regular expressions*, additionally support *GLOB patterns* ([doc](https://windea.icu/Paradox-Language-Support/ref-config-format.md#data-types-pattern-aware))
- [x] 支持 *并集规则*，不同于枚举规则，其可选项可以是各种数据类型的数据表达式 / Supports *union configs*, which are different from enum configs in that their available values can be data expressions of various data types ([doc](https://windea.icu/Paradox-Language-Support/ref-config-format.md#config-union))
- [x] 调整行规则的格式，以兼容按列索引（而非列名）的匹配 / Adjust the format of row configs to be compatible with matching by column index (rather than column name) ([#314](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/314))
- [x] 调整行规则的格式，以兼容在匹配和解析时，按需忽略最后一行或最后一列 / Adjust the format of row configs to be compatible with optionally ignoring last row or last column during matching and resolution ([#314](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/314))
- [x] 调整构建索引时的逻辑，以兼容 CSV 文件中的复杂枚举值声明和动态值引用 / Adjust the logic when building indexes to be compatible with complex enum value declarations and dynamic value references in CSV files ([#314](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/314))
- [x] 调整 CSV 文件相关的代码检查的逻辑 / Adjust the logic for code inspections related to CSV files ([#314](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/314))
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.1.10 - 2026-06-24

- [x] 同步规则文件（部分适配 Stellaris 4.4 以及 VIC3/EU5/HOI4 的最新版本） / Synchronize config files (Partially adapted to Stellaris 4.4 and the latest version of VIC3/EU5/HOI4)
- [x] [Stellaris] 兼容 Stellaris 4.4 开始出现的 `? =`（包含空白的安全赋值运算符）/ Compatible with `? =` (safe assign operator including blank) that started appearing in Stellaris 4.4 ([#331](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/331))
- [x] [Stellaris] 在文法级别区分 Stellaris 4.4 中的 `? =` (`SAFE_CALL_ASSIGN`) 与 CK3/VIC3/EU5 中的 `?=` (`SAFE_ASSIGN`) & 优化格式化逻辑 / Differentiate between `?=` (`SAFE_CALL_ASSIGN`) in Stellaris 4.4 and `?=` (`SAFE_ASSIGN`) in CK3/VIC3/EU5 at grammar level & optimize formatting logic ([#331](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/331))
- [x] [Stellaris] 完善代码检查 `ParadoxScriptIncorrectSyntax`：验证 `? =` `?=` 是否受游戏类型支持，且是否在文法级别合法 / Improve code inspection `ParadoxScriptIncorrectSyntax`: verify whether `? =` `?=` is supported by the game type and is valid at grammar level ([#331](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/331))
- [x] 如果当前光标位于一个复杂表达式中，按照复杂表达式的结构来展开光标（Extend Selection） / If the current cursor is in a complex expression, expand the cursor according to the structure of the complex expression (Extend Selection)
- [x] 提供动作，以进行定义/定义注入之间的差异比较 / Provide actions to compare differences between definitions and definition injections
- [x] 完善对作用域字段表达式和值字段表达式的支持：兼容其中嵌套的动态值表达式 / Improve support for scope field expressions and value field expressions: compatible with nested dynamic value expressions ([#330](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/330))
- [x] [CK3/VIC3/EU5] 完善对定值引用表达式的支持 / Improve support for define reference expressions ([#341](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/341))
- [x] [CK3/VIC3/EU5] 完善对数组定值引用表达式的支持 / Improve support for array define reference expressions ([#341](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/341))
- [x] [CK3/VIC3/EU5] 完善对标签集合表达式的支持 / Improve support for tags expressions ([#163](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/163))
- [x] 提供内嵌提示，以显示（数组）定值引用的评估结果 / Provide inlay hints to show evaluation results of (array) define references
- [x] 提供意向，以将（数组）定值引用替换为评估结果 / Provide intentions to replace (array) define references with evaluation results
- [x] 在推断游戏类型时，同时提供描述信息，并在模组设置对话框中显示 / Provide description info when inferring game type, and display it in the mod settings dialog
- [x] 提供意向和代码检查，以在作用域调用语句的安全形式（`owner ?= ...` 或 `owner? = ...`）与普通形式（`owner = ...`）之间进行转换 / Provide intentions and inspections to convert scope call statements between safe form (`owner ?= ...` or `owner? = ...`) and normal form (`owner = ...`)
- [x] 提供意向和代码检查，以在作用域调用语句的链式形式（`root.owner = ...`）与嵌套形式（`root = { owner = ... }`）之间进行转换 / Provide intentions and inspections to convert scope call statements between chained form (`root.owner = ...`) and nested form (`root = { owner = ... }`)
- [x] 将作用域调用语句的相关代码检查的默认严重度级别统一定为 `INFORMATION`（无高亮，仅快速修复） / Set the default severity level of all code inspections related to scope call statements to `INFORMATION` (no highlighting, fix available)
- [x] 支持将数字（而不仅仅是字符串）解析为复杂枚举值 / Support to resolve numbers (rather than only strings) into complex enum values
- [x] 修复了一个可能导致错误的语义匹配结果，从而引发误报的并发处理问题 / Fix a concurrency processing issue that could result in incorrect semantic match results, which may cause false positives
- [x] 修复 Islands Dark 主题的自定义配色方案未被正确应用的回归BUG / Fix a regression bug where the custom color scheme of the Islands Dark theme was not applied correctly
- [x] [VIC3/EU5] Add support for Turkish language or respect locales config ([#343](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/343))
- [x] [Jomini] On action event type validation wrong ([#344](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/344))
- [x] Improve inspections for file charset and file encoding, fix false positives ([#345](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/345))
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.1.9 - 2026-05-21

- [x] 修复游戏类型发生变更时，分析数据可能未被正确刷新的问题 / Fixed an issue that analysis data may not be refreshed when game type is changed ([#326](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/326))
- [x] 支持在类型展示规则中使用嵌套的 `subtype[x] = {...}` / Supported nested `subtype[x] = {...}` in type presentation configs ([#324](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/324))
- [x] 支持在 CSV 文件中使用动态值（匹配与解析） / Supported to use dynamic values in CSV files (match and resolution)
- [x] 增强对数据类型 `ShaderEffect` （数据表达式：`$shader_effect`）的支持，视为动态引用 / Enhanced support for data type `ShaderEffect` (data expression: `$shader_effect`), treats as dynamic references
- [x] 增强对数据类型 `MeshLocator` （数据表达式：`$mesh_locator`）的支持，视为动态引用 / Enhanced support for data type `MeshLocator` (data expression: `$mesh_locator`), treats as dynamic references
- [x] 完善规则文件，适用 `$shader_effect` 和 `$mesh_locator` / Optimized config files, applying `$shader_effect` and `$mesh_locator`
- [x] 重新设计浏览、复制与打开各种特殊路径与地址的动作 / Redesigned actions to browse, copy and open various special paths and urls
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.1.8 - 2026-05-10

- [x] 修复模组描述符文件的图标与显示文本与预期不符的回归BUG / Fixed a regression bug where the icon and presentable text of the mod descriptor file were not as expected
- [x] 优化生成的修正的解析逻辑，兼容存在多个非精确匹配的候选项的情况 / Optimized resolution logic for generated modifiers, compatible with situations where there are multiple non-exact matching candidates
- [x] 在语法层面兼容内联数学表达式中的封装变量引用的前导的 `@` (如 `@[ @v + 1]`)，通过注解器检查 / Made compatible with leading `@` of scripted variable references in inline math expressions (e.g., `@[ @v + 1]`) on syntax level, checked by the annotator
- [x] 补充意向，以复制当前语言环境下的本地化列表到剪贴板 / Added intentions to copy localization list of current locale to the clipboard
- [x] 如果 CWT 文档注释至少存在4个前导的 `#`，则将注释文本视为 Markdown 文本 / If a CWT documentation comment has at least 4 leading `#`, the comment text is treated as Markdown text
- [x] 为规则选项提供文档注释，基于 schema 规则文件 / Provided doc comments for config options, from the schema config file
- [x] 优化配色方案 / Optimized color scheme
- [x] 优化本地化的生成逻辑，提供额外的配置项 / Optimized localisation generation logic, providing extra settings ([#296](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/296))
- [x] 优化 rootInfo 和 rootMetadata 的解析逻辑 / Optimized resolution logic for rootInfo and rootMetadata
- [x] 为定值的命名空间和变量提供特殊的图标、代码高亮和快速文档 / Provided special icons, code highlight and quick docs for define namespaces and variables
- [x] 为定值的命名空间和变量提供代码补全 / Provided code completion for define namespaces and variables
- [x] 为定值变量提供导航动作、装订线图标和实现查询 / Provided navigation action, gutter icons and implementations search for define variables
- [x] 为定值变量提供相关代码检查（重载、不正确的重载） / Provided related code inspections for define variables (override, incorrect override)
- [x] 引入定值规则，从而为定值的命名空间和变量提供快速文档文本和规则上下文 / Introduced define configs, to provide quick doc text and config context for define namespace and variables
- [x] 添加并更新 Stellaris 的定值的规则文件 / Added and updated define config files for Stellaris
- [x] 修复在某些情况下无法添加模组依赖的问题 / Fixed an issue that cannot add mod dependencies in some situations ([#323](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/323)) 
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.1.7 - 2026-03-28

- [x] 同步规则文件 / Synchronize config files
- [x] Refactoring via inlining doesn't substitute parameters ([#289](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/289))
- [x] 修复：修复自 IDEA 2026.1 开始，无法预期地从 Steam 超链接跳转到客户端或启动游戏的问题 / FIX: Fixed an issue where starting from IDEA 2026.1, cannot jump to the client or launch the game from Steam hyperlinks as expected
- [x] 修复：修复自 IDEA 2026.1 开始，无法预期地在快速文档中渲染无需切分的 DDS/TGA 图片的问题 / FIX: Fixed an issue where starting from IDEA 2026.1, cannot render DDS / TGA images without splitting in quick doc as expected
- [x] 优化：为 `launcher-settings.json` 和 `metadata.json` 提供内置的 JSON Schema / OP: Provide built-in JSON Schema for `lanucher-settings.json` and `metadata.json`
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.1.6 - 2026-03-21

- [x] [EU5] Validating Required Fields for INJECT Statements ([#288](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/288))
- [x] 新功能：新增意向 `ChangeDefinitionInjectionModeIntention` / NEW: New intention `ChangeDefinitionInjectionModeIntention`
- [x] 优化：优化索引时的性能，将耗时降低到旧版本的 (Stellaris/VIC3/EU5 65%/47%/25%) / OP: Optimize performance during indexing, reducing the time taken to (Stellaris/VIC3/EU5 65%/47%/25%) of the old version
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes
- [x] 性能分析与优化 / Performance analysis and optimization
- [x] 完善参考文档 / Improve reference documentation

## 2.1.5 - 2026-03-12

- [x] 同步规则文件 / Synchronize config files
- [x] [Vic3] Scripted triggers not being recognized ([#279](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/279))
- [x] [Vic3] Link regression because of script value implementation ([#284](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/284))
- [x] 修复：修复无法正确地重载同路径的规则文件的回归 BUG / FIX: Fixed a bug that cannot correctly override same-path config files
- [x] 修复：修复和优化创建目录时的补全，兼容多种入口形式 / FIX: Fix and optimize create directory completion, compatible with various entry forms
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.1.4 - 2026-03-04

- [x] [Vic3/EU5] Script Value and Static Value ([#264](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/264))
- [x] Arguments with value no are not recognized as required arguments ([#278](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/278))
- [x] 修复：修复游戏概念未被正确解析的回归 BUG / FIX: Fixed a regression bug that game concepts were not correctly resolved
- [x] 优化：优化配色方案（尤其是默认主题 Islands Dark 的） / Optimize color scheme (Especially for the default theme Islands Dark)
- [x] 优化：优化脚本文件的 `IncorrectSyntaxInspection`（更严格的对比较运算符的检查） / OP: Optimize `IncorrectSyntaxInspection` for script files (More strict check for comparison operators)
- [x] 优化：允许通过扩展规则为内联脚本文件提供快速文档文本 / OP: Make it possible to provide quick doc text for inline script files via extended configs
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.1.3 - 2026-02-20

- [x] 修复：修复解析生成的修正时来源没有排除匿名定义的问题 / FIX: Fixed a bug that the source of the modifier was not excluded when parsing generated modifiers
- [x] 修复：修复条件块中的参数在调用时是否必须传入的判断逻辑的相关问题 / FIX: Fixed a bug that the parameters in the condition block were not correctly identified ([#272](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/272))
- [x] 优化：格式化 CWT 文件时，`!=` `<>` 周围始终保留空格，避免格式化前后的语法不等效 / OP: Optimize the formatting of CWT files, always keep spaces around `!=` and `<>`, to avoid syntax inequality before and after formatting
- [x] 优化：与重命名有关的相关优化与BUG修复 / OP: Optimizations and bug fixes related to renaming
- [x] 优化：补充更多缺失的 `AutomaticRenamer`（关联重命名） / OP: Add more missing `AutomaticRenamer` (association-rename)
- [x] 优化：为定义注入检测子类型 / OP: Detect subtypes for definition injection ([#274](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/274))
- [x] 优化：将模式为 `REPLACE_OR_CREATE` 的定义注入识别为定义声明 / OP: Detect definition injections with mode `REPLACE_OR_CREATE` as definition declarations ([#273](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/273))
- [x] 新功能：新增 `PutMembersOnOneLineIntention` 和 `PutMembersOnSeparateLinesIntention` / NEW: add `PutMembersOnOneLineIntention` and `PutMembersOnSeparateLinesIntention`
- [x] 新功能：新增 `ReplaceInlineMathWithEvaluatedValueIntention` / NEW: add `ReplaceInlineMathWithEvaluatedValueIntention`
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes
- [x] 性能分析与优化 / Performance analysis and optimization

## 2.1.2 - 2026-01-24

- [x] 同步规则文件 / Synchronize config files
- [x] 修复：修复 Steam 路径缓存未被正确预加载的回归 BUG / FIX: Fixed a regression bug that the Steam path cache was not preloaded correctly
- [x] 修复：修复无法正确识别文件定义的成员的回归 BUG / FIX: Fixed a regression bug that members defined in a file could not be correctly recognized
- [x] 修复：修复无法正确识别 `sprite` 的相关图片的回归 BUG / FIX: Fixed a regression bug that could not correctly identify images related to `sprite`
- [x] 修复：修复涉及索引的表达式可能无法被正确匹配与解析的回归 BUG / FIX: Fixed a regression bug that expressions involving indexes may not be correctly matched and parsed
- [x] 修复：避免渲染（数据库对象表达式中）存在递归的本地化文本时的 SOF / FIX: Avoided a SOF that occurred when rendering localisation text in database object expressions
- [x] 修复：重命名文件后，文件信息（如定义的快速文档中的）不会正确更新 / FIX: Fixed a bug that file information (e.g., in quick doc) was not updated correctly after renaming a file
- [x] 修复：修复对于对应多个 PSI 引用的表达式（如 `religion:catholic`），光标位置的用法高亮可能不正确的问题 / FIX: Fixed a bug that the usage highlight at cursor position may be incorrect for expressions that were resolved to multiple PSI references (e.g., `religion:catholic`)
- [x] 修复：修复未正确识别动态的规则上下文的回归 BUG / FIX: Fixed a regression bug that dynamic config contexts were not correctly identified ([#271](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/271))
- [x] 优化：优化插件的设置页面（排序子页面，规范化提示和注释，区分出扩展的设置页面） / OP: Optimize the plugin settings page (sort subpages, normalize tips and comments, separate extensions settings pages)
- [x] 优化：优化内嵌提示的渲染效果 / OP: Optimize the rendering of inlay hints
- [x] 优化：对于基于规则数据的功能，尽可能地预先检查规则数据是否已加载完毕（目前包括：代码检查，引用解析） / OP: For config-data-based features, Pre-check if the config data has been fully initialized when possible (Currently include: code inspections, reference resolving)
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes
- [x] 性能分析与优化 / Performance analysis and optimization

## 2.1.1 - 2026-01-18

- [x] 同步规则文件 / Synchronize config files
- [x] [Vic 3] PLS Hangs while indexing game files ([#259](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/259))
- [x] Case Insensitive Enums ([#261](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/261))
- [x] 优化：继续完善对链式的复杂表达式的支持 / OP: Continue to optimize support for linked complex expressions
- [x] 优化：优化从 PSI 解析规则数据时的性能，将耗时降低到旧版本的 30% / OP: Optimize the performance when parsing config data from PSI, reducing the time taken to 30% of the old version
- [x] 优化：优化索引时的性能，将耗时降低到旧版本的 12% / OP: Optimize performance during indexing, reducing the time taken to 12% of the old version
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.1.0 - 2026-01-07

- [x] 更新 IDEA 版本到 2025.2 / Update IDEA version to 2025.2
- [x] 同步规则文件 / Synchronize config files
- [x] Exception in version 2.0.7 ([#241](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/241))
- [x] Possible IDE freeze involves `ParadoxAnalyzeManager.getFileInfo` ([#242](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/242))
- [x] 生成本地化时，某些缺失的本地化未被包含 ([#243](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/243))
- [x] 优化：可配置 - 如果远程仓库地址已配置，覆盖相关的内置规则分组 / OP: Configurable - Override related builtin config group if remote repository urls are configured
- [x] 优化：为内联脚本表达式提供特殊的快速文档 / OP: Provide special quick doc for inline script expressions
- [x] 优化：补充更多装订线图标和内嵌提示，补充部分内嵌提示的预览（在对应的配置页面中） / OP: Add more gutter icons and inlay hints, add several inlay hint previews (in related settings page)
- [x] 优化：以 `####` （或者更多的 `#`）开始的 CWT 文档注释会被直接渲染为 HTML / OP: CWT documentation comments start with `####` (or more `#`) will be rendered directly as HTML
- [x] 新功能：支持通过意向动作，根据传参信息求值内联数学表达式 / NEW: Support to evaluate inline math expressions with argument information via intention actions
- [x] 新功能：为静态的内联数学表达式提供内嵌提示，显示评估后的值 / NEW: Provide inlay hints for static inline math expressions, showing the evaluation result
- [x] 新功能：支持在规则文件中通过特定的选项注释注入规则（如 `## inject = some/file.cwt@some/property`） / NEW: Support to inject configs in config files via specific option comments (e.g., `## inject = some/file.cwt@some/property`) ([#251](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/251))
- [x] 新功能：支持 VIC3 和 EU5 中的定义注入特性（如 `inject:xxx = {...}` ） / NEW: Support the definition injection feature in VIC3 and EU5 (e.g., `inject:xxx = {...}`) ([#252](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/252))
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.0.7 - 2025-11-18

- [x] 优化：在 Stellaris 中，如果一个事件继承自另一个事件，那么此事件也会继承部分子类型 / OP: In Stellaris, if an event inherits from another event, then this event will also inherit specific subtypes
- [x] 优化：优化对游戏和模组的入口目录的识别，并修复相关BUG / OP: Optimize detection for game and mod entry directories, with related bug fixes
- [x] 新功能：支持在 Steam 中启动游戏（通过编辑器上下文工具栏，或者工具菜单） / NEW: Support to launch game in Steam (via editor context toolbar, or tool menu)
- [x] 优化：继续优化索引与解析时的性能和内存占用 / OP: Continue to optimize performance and memory usage during indexing and resolving
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.0.6 - 2025-11-08

- [x] 完善 Stellaris 的规则文件以匹配最新游戏版本 4.1 / Optimize config files for Stellaris to the lastest game version 4.1
- [x] 同步其他游戏的规则文件 / Synchronize config files of other games
- [x] `key0 = { { key1 = …… key2 = …… } }` 写法解析异常，需要修复 ([#196](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/196))
- [x] [EU5] Multi Parameter Link/Trigger ([#220](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/220))
- [x] 优化：优化复杂表达式的实现，对于 `relations(x)` 格式的节点，允许单引号括起的传参、多个传参 / OP: Optimize the implementation of complex expressions, for nodes in the `relations(x)` format, literal arguments (enclosed in single quotes) and multiple arguments are allowed
- [x] 优化：对于脚本文件中用引号括起的字符串，如有必要，尝试通过语言注入将其识别为本地化文本 / OP: For quoted strings in script files, if necessary, try to recognize it as localisation text via language injection
- [x] 优化：可以在插件设置页面中配置是否启用自动语言注入 / OP: Can configure whether to enable auto language injection in plugin settings page
- [x] 优化：支持在快速文档和类型信息中显示使用的覆盖策略 / OP: Support to show used override strategy in quick doc and type info
- [x] 优化：优化与重载/覆盖相关的代码检查 / OP: Optimize override related inspections
- [x] 优化：支持渲染规则文件中的文档注释（从而兼容阅读器模式和 Translation 插件） / OP: Support to render documentation comments in config files (thus compatible with reader mode and Translation plugin)
- [x] 优化：继续优化索引与解析时的性能和内存占用 / OP: Continue to optimize performance and memory usage during indexing and resolving
- [x] 新功能：支持 Stellaris 中的命名格式表达式 / NEW: Support the name format expressions in Stellaris ([#193](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/193))
- [x] 新功能：提供工具动作，用于从日志或脚本文件生成规则文件的维护提示 / NEW: Provide tool actions to generate maintenance hints for config files from log or script files
- [x] 新功能：提供快速修复，将无法解析的表达式替换为合法且相似的字面量 / NEW: Provide quick fix to replace unresolved expressions with valid similar literals
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.0.5 - 2025-09-24

- [x] [#186](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/186)
- [x] 可以按 *严重度 x 置信度* 详细配置 Tiger 代码检查的报错级别 / Can configure detailed highlight severity levels by *Severity x Confidence* ([#187](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/187))
- [x] 优化：可在设置页面中通过 OpenAI API、Anthropic API 或本地模型提供 AI 服务 / OP: AI Service can be provided via OpenAI API, Anthropic API or local LLM in settings page
- [x] 优化：优化模组依赖的导入导出功能 / OP: Optimize the import & export feature for mod dependencies
- [x] 优化：在某些情况下禁用脚本文件中的语言注入，避免意外的报错 / OP: Disable language injection in script files in some situations to avoid unexpected error reports
- [x] 优化：规则的数据类型 `Int` 和 `Float` 支持开区间写法（如 `float(0..inf]`） / OP: config data type `Int` and `Float` can accept open range format (e.g., `float(0..inf]`)
- [x] 优化：支持需要在匹配时先加上一组后缀的数据类型（如`"<sprite>|locked,unlocked"` `"localisation|_enemy"`） ([#162](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/162), [#193](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/193))
- [x] 修复：一些地方（如调用 Tiger 时）应使用最终的游戏类型与游戏目录 / FIX: Some locations (like when calling Tiger) should use the final game type and game directory.
- [x] 修复：修复一些地方可能无法正确获取游戏类型，导致无法正确匹配与解析的问题 / FIX: Fixed an issue where some places may not be able to correctly obtain the game type, resulting in the inability to match and parse correctly
- [x] 新功能：提供基于本地化文本片段的随处搜索 / NEW: Provide localisation text snippet based Search Everywhere
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.0.4 - 2025-09-09

- [x] [#184](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/184)

## 2.0.3 - 2025-09-08

- [x] 修复：修复与切换类型有关的一处 BUG / FIX: Fix an issue related to swapped types
- [x] 修复：修复规则数据可能在重启项目后被清空的问题 / FIX: Fix an issue that config data may be cleared after project reopening

## 2.0.2 - 2025-09-04

- [x] [#165](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/165)
- [x] 优化：优化自动识别切换类型的声明规则的逻辑 / OP: Optimize the logic for automatically detecting declaration configs for swapped types
- [x] 优化：如果本地化参数可以被解析为本地化，则启用特殊高亮 / OP: If a localization parameter can be resolved to a localization, enable special highlighting
- [x] 优化：优化编制与查询索引时的性能 / OP: Optimize the performance of building and querying indices
- [x] 优化：可以配置可在随处搜索中搜索的符号的类型 / OP: Can configure the types of symbols that can be searched in Search Everywhere
- [x] 优化：随处搜索也支持搜索规则文件中的符号（类型、复杂枚举等） / OP: Search Everywhere also supports searching symbols in config files (types, complex enums, etc.)
- [x] 优化：更好的用于翻译/润色本地化的AI提示 / OP: Better AI prompts for translating and polishing localizations 
- [x] 修复：修复未在必要时渲染切分后的图片的问题 / FIX: Fix an issue that images are not rendered with expected slicing if necessary
- [x] 修复：修复某些场合未忽略字符串大小写的问题 / FIX: Fix an issue that string case is not ignored in some situations
- [x] 修复：修复与图表（Diagrams）相关的一些问题并优化性能 / FIX: Fix some issues related to diagrams, together with performance optimization
- [x] 新功能：适配上移/下移声明的功能，适用于CWT文件和脚本文件中的成员（封装变量、属性、值），以及本地化文件中的属性（即本地化条目）（入口：主菜单，点击`Code > Move Statement Up/Down`） / NEW: Support moving statements up/down, for members (scripted variables, properties, values) in cwt files and script files, and properties (aka localisation items) in localisation files. (Entry: Main menu, click `Code > Move Statement Up/Down`)
- [x] 新功能：提供本地化操作任务，用于从另一语言环境的本地化翻译为当前语言环境 / NEW: Provide the localisation manipulation task to translate localisations from another locale to current locale
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.0.1 - 2025-08-11

- [x] [CK3] Add file `lines.lines` to Paradox script file name patterns ([#159](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/159))
- [x] Using single alias for a type ([#161](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/161))
- [x] Plugin breaks Menus and Toolbars editor ([#164](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/164))
- [x] 完善与Markdown的集成，涉及链接、内联代码、代码块等，详见[参考文档](https://windea.icu/Paradox-Language-Support/zh/extensions.html#md) / Complete integration with Markdown, including links, inline codes, code blocks, etc. See [reference document](https://windea.icu/Paradox-Language-Support/en/extensions.html#md) for details
- [x] 修复：修复与概念相关的一些问题 / FIX: Fix some issues related to concepts
- [x] 新功能：提供对规则文件中的类型、枚举、别名等的引用解析和查找用法的支持 / NEW: Provide support for reference parsing and finding usages of types, enums, aliases, etc. in config files
- [x] 新功能：支持Paradox CSV语言，提供各种必要的语言功能 / NEW: Support Paradox CSV language, and provide various necessary language features
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes

## 2.0.0 - 2025-07-10

- [x] 集成Tiger检查工具 / Integrate Tiger linting tools ([#128](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/128))
- [x] 更改`date_field`的默认日期模式为`y.M.d`，且允许声明日期模式（`date_field[y.M.d]`） / Change the default date format of `date_field` to `y.M.d`, and allow declaring date formats (`date_field[y.M.d]`) ([#148](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/148))
- [x] Local variable, defined inside inline_script but passed from the outside as a parameter is not recognized. ([#151](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/151))
- [x] 可以配置是否在注入的文件（如，参数值）中、内联脚本文件中忽略各种无法解析的引用的代码检查 / Can configure whether to ignore unresolved references inspections in injected files (e.g., parameter values) and inline script files ([#153](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/153))
- [x] [2.0] Issues with the Dev Build ([#154](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/154))
- [x] 修复：修复插件可能无法正确解析json，从而无法识别游戏目录的问题 / FIX: Fix a bug that plugin may not be able to correctly parse json, causing the game directory to be incorrectly recognized
- [x] 修复：修复对复杂表达式进行代码补全时可能出现的NPE / FIX: Fix a NPE that may occur when performing code completion on a complex expression 
- [x] 优化：将插件的内部设置重构为`registryKey`，允许用户调整 / OP: Refactor the internal settings of the plugin to `registryKey`, allowing users to configure them
- [x] 优化：通过快速文档为本地化参数和命令的传入参数提供其中使用的格式标签的说明 / OP: Provide information about format tags used in arguments of localisation parameters and commands by quick documentation
- [x] 优化：为封装变量、复杂枚举值和动态值提供快速文档与内嵌提示，来自同名的本地化 / OP: Also provide quick documentation and inlay hints for scripted variables, complex enum values and dynamic values, from the same name localisation
- [x] 优化：可以配置是否在内嵌提示中显示定义的子类型 / Can configure whether to show subtypes of definitions in inlay hints
- [x] 优化：可以配置处理图片时使用的工具（默认且内置：Texconv，可选：Image Magick） / OP: Can configure the tool used to process images (Default and built-in: Texconv, Available: Image Magick)
- [x] 优化：可以配置翻译本地化文本时使用的工具（目前仅限Translation Plugin） / OP: Can configure the tool used to translate localisation text (Currently limited to Translation Plugin)
- [x] 优化：可以配置要启用的检查工具（目前仅限Tiger） / OP: Can configure which linting tools to enable (Currently limited to Tiger)
- [x] 优化：更好的对图片的支持，优化实现，支持预览与渲染DDS、TGA图片，提供不同图片格式（PNG、DDS、TGA）之间的相互转换的操作 / OP: Better support for images, optimize the implementation, support to preview and render DDS, TGA images, and provide actions to convert image formats (PNG, DDS, TGA)
- [x] 新功能：集成AI，提供对应的设置页面 / NEW: Integrate AI, provide corresponding settings page
- [x] 新功能：提供AI驱动的本地化翻译功能（意向） / NEW: Provide AI-driven localisation translation features (intentions)
- [x] 新功能：提供AI驱动的本地化润色功能（意向） / NEW: Provide AI-driven localisation polishing features (intentions)
- [x] 新功能：提供动作，用于批量操作本地化（翻译、润色等） / NEW: Provide actions for batch manipulation of localisations (translating, polishing, etc.)
- [x] 其他优化与BUG修复 / Other optimizations and bug fixes
- 注意：建议在执行各类本地化操作之前，先将更改提交到VCS / NOTE: It is recommended to commit changes to VCS before performing various localisation manipulations

## Previous Changelogs

### [Changelog 1.X.X](documents/changelogs/CHANGELOG_1.X.X.md)

### [Changelog 0.X.X](documents/changelogs/CHANGELOG_0.X.X.md)