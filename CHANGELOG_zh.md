# 更新日志

[![中文更新日志][badge:changelog-zh]](CHANGELOG_zh.md)
[![English Changelog][badge:changelog-en]](CHANGELOG.md)

## Unreleased

- [ ] 优化合并索引的构建逻辑，减少耗时
- [ ] 分析与优化构建索引时的性能和内存占用
- [ ] 分析与优化完成项目分析后的性能和内存占用

## 3.1.2 - 2026-12-29

- [x] 完善工作流（AI 代理，GitHub，写作）
- [x] 改进测试数据（语义和语言功能）
- [x] 补充测试用例（语义和语言功能）
- [x] 将写作、命名与排序规范切分为 `documents/notes/guidelines/` 下的独立文档，明确默认使用约定式提交（Conventional Commits），并对齐贡献者与代理指引
- [x] 将更新日志拆分为纯英文 `CHANGELOG.md` 与纯中文 `CHANGELOG_zh.md`，配套双语发布说明构建管线与独立的 `changelog` Skill
- [x] 精简 `.agents/skills/` 下的项目 Skill 文档并将深层参考内容下沉至 `references/` 目录，同时重组维护者笔记、路线图与 `.assets/` 资源目录
- [x] 优化 `release-github.yml`（正式发布复用已通过的 `build.yml` 检查），为发布说明补充版本化路线图链接，并将 `scripts/` 重构为 `audit/`、`check/` 与 `util/` 三类并新增统一检查入口 `run_checks.py`
- [x] 修复 `.gitattributes` 中针对 `.opencode/**` 与 `src/*/resources/**` 的无效属性 `eof=lf` 及目录匹配模式
- [x] 支持修正与本地化图标内嵌提示提供器的预览渲染与带缓存 DDS 图标加载，并对齐 `paradox.script.localisationReference` 的预览资源与 i18n 键
- [x] 重构内嵌提示预览识别机制，改由 `ParadoxHintsProvider.preparePreview` 通过 `UserData` 标记预览文件以替代堆栈帧探测，并公开提供器钩子以支持直接预览收集
- [x] 修复若干内嵌提示缺陷：修正 `InlayHintsCustomSettingsProvider.isDifferentFrom` 单字段变更检测、将 `ParadoxDefinitionHintTextHintsProvider` 接入 `ParadoxHintsService.getHintLocalisation`、在定值引用结果提示中保留取消传播，并修复定值数组格式化截断问题
- [x] 修复 `ParadoxScriptDataResolver.resolveBlock` 忽略构造参数（`forward`、`conditional`、`inline`）以及 `ParadoxTypeService.findTypeDeclarations` 处理属性键时提前返回导致漏查复杂枚举值的问题
- [x] 修复 `ParadoxPsiService.inlineInlineScript` 在空文件或替换后仅剩空白文本时抛异常，以及 `ReplaceScriptedVariableReferenceWithResolvedValueIntention` 去引号破坏带空格字符串的问题
- [x] 修复 `DeleteStringByElementTypeFix` 在 `UnsupportedParameterInspection` 中误删结尾 `$`、扩展 `EscapeCommandFix` 支持 `ParadoxLocalisationConceptCommand`，并修正本地化 `IncorrectScopeSwitchInspection` 报错作用域为切换前作用域 ID
- [x] 修复 `ParadoxMeshLocatorMergedIndexSupport` 与 `ParadoxOnActionInEventMergedIndexSupport` 中的复制粘贴缺陷，并修正 `ChronicleIndexKeys.DefinitionForLocalisationIconResolvable` 索引 ID 拼写（将 `ChronicleIndexVersions.Definition` 自 `104` 递增至 `105`）
- [x] 修复 `ParadoxSearchScope` 中设置读取对调、在 `ParadoxQueryImpl.find` 前重置默认回退值、将 `ParadoxSearchSelector` 默认回退值改为原子更新，并使 `ParadoxScriptedVariableImplementationsSearcher` 包含源元素自身与同文件后续局部封装变量
- [x] 重组测试夹具并扩充 `lang` 语义模块、`index`/`search` 与 `inlayHints/` 预览偏移锚点的回归测试覆盖

## 3.1.1 - 2026-12-18

- [x] 重构 AI 模块并移除 `LangChain4J` 依赖：改用基于 JDK `HttpClient` 与 Kotlin 协程的轻量客户端（显著瘦身插件包体积），采用 `Protocol -> Provider -> Model` 三层提供商体系（支持主流官方、聚合中转站与本地 Ollama 预设、模型拉取与快速选型、思考能力识别与安全最低思考等级控制）、独立可控上下文注入（参数/封装变量级联、游戏概念双路径解析与跨语言防目标语泄露）、静态英文提示词与按需脱敏审计基础设施，并完善设置持久化与分块默认阈值
- [x] 统一并优化 AI 与非 AI 本地化操纵入口（动作与意向）的后台进度展示与状态通知，支持实时文件/条目进度、分块计数及思考阶段提示
- [x] 优化四门语言（CWT、Paradox Script、Paradox Localisation、Paradox CSV）的词法高亮器实现：改为静态优化映射查表以消除分支匹配与临时数组分配，并移除冗余的 `*HighlighterColorSets` 定义
- [x] 清理与调整部分基础架构及合规细节：下沉通用 JSON 扩展并修复非美化模式下的缩进校验异常，移除未使用的属性键值 PSI 代码注入器与冗余 Markdown 管理器，整理数据/展示模型与文本校验器，并补全代码级衍生文件的上游版权声明与清理历史残留声明行
- [x] 修复自 IDEA 2026.1 起无法从快速文档等 `BrowserUtil` 入口通过 `steam://` 自定义协议链接正确打开 Steam 客户端的问题，并优化自定义链接的协程调度与上下文传递
- [x] 修复若干词法、语法与语言编辑器缺陷：修正本地化概念命令折叠占位符条件反转、脚本条件化块展示文本缺失 `!` 前缀、Paradox Script 误用 CWT 字符串字面量词法器、CWT 与脚本属性键查看实现选区偏移错误、行首语言区域/本地化键判定不可达分支、`cwt.editor.wordSelection` 包名拼写错误，以及本地化/脚本/CSV PSI 工厂与删除器边界问题
- [x] 修复与优化若干规则系统及表达式匹配与解析问题：`Scalar` 匹配现兼容内联数学表达式，修复解析带引号的本地化参数传入键（如 `"MAX" = $MAX$`、`"$MAX$" = $MAX$`）构建合并索引时的字符串越界异常，恢复 CWT `subtype[...]` 子类型表达式符号收集，并修复 `CwtLinkConfig` 解析、本地化命令匹配、`inherit` 选项标志、空行规则属性评估、子类型属性匹配顺序与大小写不敏感字符串集合优化器的缺陷
- [x] 修复若干作用域、参数提示、语言注入、代码补全与引用解析缺陷：修正参数值语言注入引号剥离与本地化富文本注入区间偏移、带引号脚本值管道符及前置插值参数提示偏移、动态与推断作用域解析、内联脚本重解析修改追踪器刷新竞态、多处补全边界与过滤（含条件化块替换损坏 PSI、`InsertHandler` 越界及不完整动态链接补全）、概念命令重命名链路及脚本值/事件引用分派问题
- [x] 修复若干代码检查、快速文档、生成、重构与导航层级缺陷：补全内联脚本及 scripted effect/trigger 重构与检查的间接递归及冲突检测、修正本地化上下文 modifier 条件与主键开关误读、跨语言封装变量替换残留 `$...$`、`%%` 标签重复计数、`FromLocale` 生成保留外层引号、`UnmatchedFileInspection` 基类与 CSV 检查抑制器类型、CWT 选项标志文档分派、5 个内联处理器提前中止用法搜索、引入封装变量锚点与 `@` 前缀丢失、`canConvertToSafeForm` 参数遮蔽、调用层级跳过本地化富文本子节点，以及复杂枚举规则符号搜索失败的问题
- [x] 修复若干图片处理、图表、工具与流解析缺陷：图片格式转换与并发渲染改为临时文件校验后原子落位以避免并发竞争或失败误删已有目标文件，修复群星科技树图表属性筛选状态保留错误、节点图标路径缺少前导 `/`、Tiger 检查结果混合路径分隔符拆分文件分组、32 位 Windows 注册表 Steam 路径键重复，以及 SSE `retry:` 收到非法值时被清空的问题
- [x] 改进测试数据
- [x] 补充测试用例

## 3.1.0 - 2026-12-01

- [x] 将插件主仓库许可证从 MIT 迁移至 GNU GPL-3.0，自此版本起生效
- [x] 将最低支持平台版本升级至 IntelliJ IDEA 2026.3 (`263`)，语言基线升级至 Kotlin 2.4.21-RC，编译目标与运行环境提升至 JDK 25
- [x] 迁移至现代 IntelliJ 263 平台 API，清理过时的 252-262 兼容分支与反射兜底，并修正运行时类型契约与折叠选区行为
- [x] 重整维护者文档架构与代理引导体系，废除 `ai-notes/` 双轨制并拆分路线图、提案、评估、测试与基准测试专册
- [x] 将代理配置目录标准化为 `.agents/` 并落地首批项目级 Skill（`release`、`grammar-kit-codegen`、`issue-triage`、`config-sync`）
- [x] 修复 Markdown 内联代码与链接引用在 IDEA 2026.3 中的兼容性问题，支持内联代码符号重命名并补充相关测试
- [x] 修复部分定义（如 Stellaris `section_template` 与 `civic`）在子类型下声明的本地化与图片因构造期提前初始化而丢失的 BUG ([#458](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/458), [#464](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/464))
- [x] 修复若干扩展点缓存在类初始化期间因并发取消或无读锁引发 `ExceptionInInitializerError` 的 BUG，并将 EP 缓存统一迁移至惰性初始化 ([#459](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/459))
- [x] 修复快速文档中普通定义图标被误按内联文本图标高度上限缩小的问题 ([#464](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/464))
- [x] 修复模板、标签集合与名字格式别名在规则展开等缺少所属规则的场景下被误判为不匹配的问题：匹配器现改为通过模拟规则继续匹配，避免 `should_be_involved` 等位置误报 *无法解析数据源* ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430), [#468](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/468))
- [x] 在集成设置页面补全 `eu5-tiger` 与 `hoi4-tiger` 配置入口，并完善快速文档图片缩放的边界处理
- [x] 修复扩展复杂枚举值图标资源路径缺失、脚本参数实参拼写检查词元错误及若干界面文案与参考文档偏差

## 3.0.7 - 2026-11-24

- [x] 兼容 Stellaris 4.6+ 中 `common/name_lists` 脚本文件不再使用 UTF-8 BOM 的变更 ([#456](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/456))

## 3.0.6 - 2026-11-19

- [x] 修复作用域链接（如 `owner = { ... }`）会被误报为“匹配多个存在冲突的规则”的 BUG：子句中的规则均为别名引用时，块内容无法参与区分 ([#284](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/284))
- [x] 修复别名规则声明处显式使用的 `==` 分隔符在内联后丢失的 BUG，从而能够正确地检查比较运算符
- [x] 修复 Victoria 3 本地化命令（如 Concept 数据函数）中使用引号转义修饰符 `|q` 时中断语法解析的 BUG ([#451](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/451))
- [x] 扩展图片格式转换动作以支持转换为 `PNG`、`JPG`、`GIF`、`DDS` 与 `TGA`，并重构为基于协程的异步执行流程以防止冻结 IDE
- [x] 重构并优化事件树与科技树图表的数据加载和展示管线，在后台预加载节点展示模型并隔离图片物化阶段，大幅缓解打开或刷新图表时的 UI 冻结问题
- [x] 为外部工具下载等场景增加自动重试与实时速率/大小详情提示，并完善多项通用基础设施配置
- [x] 优化图片渲染与外部工具流式读取的多级缓存策略：引入按像素权重有界的内存图片缓存与 `JBImageIcon` 复用以避免重复物化，并合并并发解码请求
- [x] 图片磁盘缓存改为临时文件校验后原子落位，补充 PNG 完整性轻校验与运行期解码失败自愈，并增强清理器对占位图、工具缓存、孤儿临时文件与空目录的处理

## 3.0.5 - 2026-11-03

- [x] 在快速文档中直接渲染片段的相关本地化 ([#432](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/432))
- [x] 优化命令行执行逻辑和图片处理逻辑，以避免可能的 IDE 冻结 ([#396](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/396))
- [x] 修复插件在 IDEA 2026.3 EAP 中存在的兼容性问题
- [x] 修复 CWT 文件和脚本文件的结构视图无法正常显示的回归 BUG（自插件版本 3.0.3）
- [x] 修复脚本文件在导航栏中会错误地使用整个文件文本作为展示文本的 BUG
- [x] 修复属性值为单别名时，作为属性键的模板表达式无法被正确解析的 BUG（如 `alias[trigger:some_<type>] = single_alias_right[some_clause]`） ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] 使用 `kotlinx-serialization` 解析 JSON 文件/文本时兼容 UTF-8 BOM ([#438](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/438))
- [x] 完善基准测试
- [x] 其他优化与 BUG 修复

## 3.0.4 - 2026-10-07

- [x] 修复内嵌提示渲染本地化文本时未裁剪前导空白以及包含命令的本地化文本未被识别的问题 ([#418](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/418))
- [x] 修复 Victoria 3 中未能正确检测已使用参数的问题 ([#429](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/429))
- [x] 修复 Victoria 3 地理区域短键及其迭代器无法正常工作的问题 ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] 初步支持片段匹配，新增数据类型 `DefinitionSnippet` 和 `LocalisationSnippet`，以匹配作为完整定义引用或本地化引用一部分的字符串（数据表达式示例：`<sprite>|GFX_$`、`localisation|$_desc`） ([#340](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/340), [#413](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/413))
- [x] 完善规则匹配逻辑，新增数据类型 `WildcardAny` 和 `WildcardLiteral`，作为特殊变体，当匹配候选项过多或无法进一步确定时使用（数据表达式：`$$any`、`$$literal`）
- [x] 整理和完善与规则匹配和数据类型相关的注释和文档
- [x] 将 JSON 序列化框架从 `jackson` 改为 `kotlinx-serialization`
- [x] 不再显式排除 `jackson` 依赖，以解决插件在 IDEA 2026.3 EAP 中存在的兼容性问题
- [x] 将 *优先级规则* 重命名为 *覆盖规则*，同步更改相关的代码、文档和规则文件
- [x] 确认各个游戏的覆盖策略，完善相关的规则文件（`00_overrides.cwt` 和 `overrides.cwt`）
- [x] 优化模板表达式的匹配与解析逻辑，以更好地支持不完整模式 ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] 其他优化与 BUG 修复

## 3.0.3 - 2026-09-23

- [x] 修复与内联脚本参数的参数值的规则推断逻辑相关的一个回归 BUG ([#412](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/412))
- [x] 修复要匹配的表达式带参数时可能无法正确匹配常量字符串的问题（例如 `triggered_$PARAM$_modifier` 与 `triggered_ship_modifier`）
- [x] 修复要匹配的表达式带参数时无法正确匹配键为常量的别名规则的问题（例如 `remove_$SCOPE_TYPE$_flag` 与 `alias[effect:remove_ship_flag] = value[ship_flag]`）
- [x] 仅在需要进一步匹配时才内联（并匹配）别名规则，从而优化性能
- [x] 修复来自语言注入的代码高亮可能错误地被直接的代码高亮覆盖的问题
- [x] 修复某些来自 `MissingExpressionInspection` 的误报
- [x] 修复某些来自 `TooManyExpressionInspection` 的误报
- [x] 从脚本成员评估作用域上下文时，跳过表达式（通常是属性键）带参数的情况
- [x] 优化表达式带参数时并集规则（`unionConfig`）和别名规则（`aliasConfig`）的匹配与展开逻辑，从而避免意外的 OOM
- [x] 匹配数据类型 `Parameter`（`$parameter`）时，要求必须形如标识符且不允许带参数
- [x] 将数据类型 `CwtDataTypes.Template` 移出模式感知的数据类型，不再适用于模式匹配（例如匹配扩展规则的名字时）
- [x] 将数据表达式 `wildcard_scalar` 改为 `$literal`（匹配任意作为字面量的表达式）
- [x] 其他优化与 BUG 修复

## 3.0.2 - 2026-09-08

- [x] 忽略生成修正名称及其插值部分的大小写差异 ([#385](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/385))
- [x] 修复可能导致游戏内级联错误的无效语法未报错问题 ([#386](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/386))
- [x] 修复 `complex_enum` 的匹配问题 ([#389](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/389))
- [x] 修复事件目标（event target）语法高亮异常的问题 ([#390](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/390))
- [x] 将修正的名字、名字和描述的本地化键名及图标对应的文件名全部改为忽略大小写
- [x] 将代码检查 `ConflictingResolvedExpressionInspection` 重命名为 `ConflictingExpressionInspection` 并默认禁用，避免误报和误导
- [x] 清理和完善各个 lexer 和 parser
- [x] 完善脚本文件的 lexer：不区分颜色类型的大小写（如 `RGB { 0 255 255}`） ([#399](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/399))
- [x] 完善脚本文件的 lexer：完善对高级插值语法的支持（如 `a_$b$_[[c]d]_e`）
- [x] 完善作用域的匹配和合并逻辑，兼容并集作用域（如 Stellaris 4.4 中新增的 `carrier`）
- [x] 完善字面量的加引号/去括号逻辑，进行更严格的检查以避免意外行为
- [x] 完善代码检查 `UnresolvedExpressionInspection`，提高严格程度和准确性
- [x] 完善测试用例
- [x] 其他优化与 BUG 修复

## 3.0.1 - 2026-08-05

- [x] 允许定义名为任意字符串字面量（而非仅限合法的标识符） ([#369](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/369))
- [x] 对于上下文规则和期望的规则，在检查前展开并集（`union[x]`）和别名（`alias_keys_field[x]`）
- [x] 完善 `ParadoxExecutableFileBasedGameMetadataProvider`，修复回归 BUG ([#339](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/339))
- [x] 修复对于 `alias[x] = union[y]` 的匹配逻辑不符合预期的问题 ([#374](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/374))
- [x] 分析与优化构建索引时的性能和内存占用
- [x] 分析与优化完成项目分析后的性能和内存占用
- [x] 其他优化与 BUG 修复

## 3.0.0 - 2026-07-13

- [x] 将插件重命名为 *Paradox Chronicle*，同步更新代码、文档、社区等处的插件名、简介文本和描述文本
- [x] 完善引用约束，在必要时兼容并集类型和别名类型，避免部分语言功能因未兼容而无法适用
- [x] 完善本地化文件的 lexer：改善对可选空白和高级插值语法（如 `a_$p$_[b]`）的支持
- [x] 为脚本文件中用引号括起的字符串表达式提供括号匹配和补全 ([#351](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/351))
- [x] 修复本地化文件中文本格式引用未解析的误报 ([#357](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/357))
- [x] 改为为内联脚本文件提供编辑器通知而非代码检查，以避免无法适用于非项目文件
- [x] 其他优化与 BUG 修复

## 历史更新日志

### [更新日志 2.x.x](documents/changelogs/CHANGELOG_2.x.x.md)

### [更新日志 1.x.x](documents/changelogs/CHANGELOG_1.x.x.md)

### [更新日志 0.x.x](documents/changelogs/CHANGELOG_0.x.x.md)

[badge:changelog-zh]: https://img.shields.io/badge/中文更新日志-2f89d7.svg
[badge:changelog-en]: https://img.shields.io/badge/English%20Changelog-2f89d7.svg
