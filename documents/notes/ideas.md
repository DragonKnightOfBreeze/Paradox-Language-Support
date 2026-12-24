# 想法记录

## 概述 {#summary}

此文档用于记录随时产生的、主要以待办事项的形式出现的想法。

备注：
- 此文档并不会包括所有形式的想法。
- 此文档并不会包括所有已记录的待办事项。
- 此文档并不会包括非公开的想法。
- 此文档中的内容主要按日期分类，且按需标注优先级、标签和预期的版本号。

## 长期 {#long-term}

### 持续迁移

- [ ] P4 将生产代码（乃至测试代码）中的 `System.getProperty("chronicle.xxx")` 作为具体的能力项，统一提取到 `ChronicleCapabilities`
  - 考虑在 `AGENTS.md` 和 `guidelines.md` 中补充相关说明
- [ ] P4 将诸如 `globToRegex` `antToRegex` 等形式的代码，统一替换为对 `GlobMatcher` `AntMatcher` 等的调用
  - 考虑在 `AGENTS.md` 和 `guidelines.md` 中补充相关说明

### 持续完善

- [ ] P2 继续分析与优化构建索引时的性能和内存占用
- [ ] P2 继续分析与优化完成项目分析后的性能和内存占用
- [ ] P3 完善测试用例，覆盖更多边界情况
- [ ] P3 补充关于偏好（语气、风格、模式等）的文档（`AGENTS.md` `guidelines.md`）

### 文档与参考

- [ ] P3 新增与补充关于复杂表达式的参考文档
- [ ] P3 新增与补充关于常见术语（IDE/领域）的参考文档
- [ ] P4 新增参考文档：功能速查表 - 可从 XML 配置文件提取，可借助 AI
- [x] P3 3.1.0 新增参考笔记：PSI 接口架构 - 记录各种语言的 PSI 接口的继承关系，以及相关的架构决策要点
- [ ] P3 清理、补充与完善 complexExpression 的文档注释

### 进阶与愿景

- [ ] P3/CONSIDER 重构或重新编写代码，以更好地生成与合并规则，便于维护
  - 如果要考虑严谨性、可扩展性和可维护性的话，事情会变得非常复杂。
  - 不能简单地只设计一个 generator 组件，考虑分成 dataExtractor/dataMerger/generator 等组件，并且拥有额外的工具类和上层组件。
  - 后续改进时，可以考虑引入AI。
- [ ] DELAY 让 AI 有能力自行维护规则文件，并且尽可能自动化
- [ ] DELAY 进阶的可视化功能（用于渲染各种展示和 GUI，基于 WebView/Composite UI）
- [ ] DELAY 进阶的 AI 集成功能（特定的工作流，而非 AI 代理）
- [ ] DELAY 提供规范化的 MCP（需要考虑与 官方或第三方的 MCP 插件的集成和兼容）

## 候选 {#candidates}

### 语言功能支持

- [ ] P4/CONSIDER 适用于 CWT 语言、脚本语言的结构化搜索
- [ ] P4 通过新引入的 EP，提供更多标准/特殊/定制化的层级视图：
  - EP 接口：`icu.windea.pls.ep.hierarchy.ParadoxDefinitionCallHierarchyViewProvider`
  - 两种主要类别：过滤型（仅显示定义节点，过滤要显示的定义类型）与关系型（通常仅显示定义节点，可以更改子节点的获取方式）

### 语言构造支持

- [ ] P2/MS 支持内联定义（即通过内联脚本声明的定义，其名字可以取决于传入的参数值） [#194](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/194)
- [ ] P2/MS 支持匹配带前缀标签的脚本表达式（"前缀标签"指目标脚本表达式之前紧邻的作为前缀的字符串，例如 `k = list v` 中的 `list`） ([#263](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/263))

### 语法层、分析层、语义层

- [ ] P3 事件链解析应能跨越 scripted_effect
- [ ] P4 为了支持更准确的作用域推断，可能需要在构建合并索引时收集更多数据

### 规则系统

- [ ] P3 开放内部规则：允许自定义除了 schema 之外的所有现有内部规则类型，考虑新增规则类型 liveTemplateSettings
  - 这些特殊规则的变化基本上不会导致刷新与重新解析，以后可以考虑优化相关代码。
  - 考虑借助 AI 补充更多默认提供的设置规则。
- [x] P3 3.0.1 对于作为上下文的规则以及匹配的规则，有时需要展开并集（`union[x]`）和别名（`alias_keys_field[x]`）

### 图片处理

- [ ] P2 图片支持：考虑内置解析代码，移除对外部库的依赖，移除相关的代码注入器
- [ ] P4 图片支持：提供更加规范化的API，用于实现切分图片、按层级堆叠图片等功能

### 工具与集成

- [ ] P4/MAYBE 提供特殊的工具动作，以对当前文件设置或清空注入的文件信息
- [ ] P4 开发用功能（可以考虑提供内部动作）：从本地已安装的所有游戏目录，检测所有图片文件，包括详细列表、数量统计、以及用到的 DDS 格式的统计
- [ ] P4 开发用功能（可以考虑提供内部动作）：从本地已安装的所有游戏目录，检测所有脚本文件和本地化文件，包括详细列表、数量统计、行数统计（行数、非空行、非空行非注释行）
- [ ] P3 开发用功能（可以考虑提取内部动作）：可配置式地直接调用渲染器，检查渲染后的结果
- [ ] P4 脚本文件、本地化文件、CSV 文件的序列化器与反序列化器：从 PSI 转化为一种更加 JSON 友好的格式，并且支持多种配置项，以兼容不同的格式偏好
- [ ] P4/MAYBE 提供实用工具动作的 EP 接口，以及一组预定义的实用工具动作：
  - EP 接口：`icu.windea.pls.ep.tool.ExtraUtilityProvider`
  - 设置类：`icu.windea.pls.lang.tool.ExtraUtilitySettings`
  - 服务类：`icu.windea.pls.lang.tool.ExtraUtilityService`
  - 预设：打包模组（可配置）/ 审计游戏和模组文件（按查询作用域）/ 调用渲染器（不确定）
- [ ] P4 重构和扩展基于Diagrams插件/调用层级的图表功能
  - 优化相关的设置页面，提供更好的、更易扩展的配置方式。
  - 考虑在已有EP的基础上再次提取插件特定的EP。
  - 借助AI，收集想法，考虑提供更多种类的图表。
- [ ] P4/DELAY 除了科技树与事件树以外的更多图表类型
  - 主要面向 Stellaris 以外的游戏，可以考虑AI协助。

## 按日期 {#by-date}

### 2026-03-10

- [ ] P2 图片支持：考虑内置解析代码，移除对外部库的依赖，移除相关的代码注入器
- [ ] P3 开放内部规则：允许自定义除了 schema 之外的所有现有内部规则类型，考虑新增规则类型 liveTemplateSettings
  - 这些特殊规则的变化基本上不会导致刷新与重新解析，以后可以考虑优化相关代码。
  - 考虑借助 AI 补充更多默认提供的设置规则。
- [x] P4 代码注入器中出错时的优雅降级
  - 如果在执行注入的代码时出错，采用更理想的方案：忽略，且仅在第一次报错时打印警告日志。
- [ ] P4 开发用功能（可以考虑提供内部动作）：从本地已安装的所有游戏目录，检测所有图片文件：包括详细列表、数量统计、以及用到的DDS格式的统计。
- [ ] P4 开发用功能（可以考虑提供内部动作）：从本地已安装的所有游戏目录，检测所有脚本文件和本地化文件：包括详细列表、数量统计、行数统计（行数、非空行、非空行非注释行）。

### 2026-03-11

- [x] P2 开发用功能：完善用于统计代码状态和规则状态的py脚本。也检测注释行数。
- [x] P2 完善目录补全 - 需要兼容不同游戏的各种 entry（入口名），根目录和入口目录中的行为可能是不同的。也涉及对项目本地的规则目录和各个规则分组目录的补全。
- [ ] P3 开发用功能（可以考虑提取内部动作）：可配置式地直接调用渲染器，检查渲染后的结果。
- [x] P4 `ChangeDefinitionInjectionModeIntentiom` - 交给AI完成
- [x] P4 `Change...Intention` 的集成测试 - 交给AI完成

### 2026-03-12

- [ ] P4 图片支持：提供更加规范化的API，用于实现切分图片、按层级堆叠图片等功能

### 2026-03-14

- [ ] DELAY 让AI有能力自行维护规则文件，并且尽可能自动化
- [ ] DELAY 需要使用 WebView 渲染的高级可视化功能
- [ ] P4/DELAY 除了科技树与事件树以外的更多图表类型 - 主要面向 Stellaris 以外的游戏，可以考虑AI协助
- [x] P2 开发用功能：一些有趣的用于审计并报告特定文件的状态（项目代码文件/规则文件/游戏文件的行数信息）的py脚本

### 2026-03-15

- [x] P1 提取复杂表达式的综合属性评估器。目前允许传入任意节点。
- [x] P1 主要使用合并索引的声明规则综合属性评估器，用于在文件级别（乃至脚本成员级别）直接快速返回。
- [x] P1 通过提取和检查综合属性，以及其他一些启发式的策略，优化插件在索引时的性能（主要是构建合并索引时的性能）。
- [ ] DELAY 评估方案C（在脚本成员级别检查继承属性）是否有必要应用以及效果。
- [x] P1 应用方案D（在定义级别再次检查综合属性），评估效果。
- [ ] P4 评估是否可以通过 flag-mask 模式进一步压缩缓存数据的内存占用。

### 2026-03-17

- [x] P2 对定义索引进行更加激进的优化，减少 PSI 遍历次数。
- [x] P4 合并索引同样要兼容定义注入的声明，尽管这影响不大。
- [ ] P4 为了支持更准确的作用域推断，可能需要在构建合并索引时收集更多数据。

### 2026-03-18

- [ ] P3 清理、补充与完善 complexExpression 的文档注释。
- [x] P3 清理、补充与完善 config 的文档注释。
- [x] P3 清理、补充与完善 configExpression 的文档注释。
- [x] P3 补充与完善 dataType 的文档注释。

### 2026-03-20

- [x] P2 修复内联重构的bug，并补充测试（`buildList` 有时候还挺坑的……）

### 2026-03-24

- [ ] P4/CONSIDER 适用于 CWT 语言、脚本语言（考虑：本地化语言）的结构化搜索。
  - 看起来JB官方都没有提供JSON和YAML的结构化搜索，我真的需要提供这个吗？
- [x] P4 在规则分组数据加载完毕后，通过 fastutil 集合的 trim 等方法整理其占用内存空间。

### 2026-03-26

- [x] P2 在 IDEA 新版本（2026.1），无法通过 `BrowserUtil` 从 Steam URL 协议的链接预期地跳转到 Steam 客户端，或者启动游戏。
- [x] P2 IDEA 2026.1 的兼容性修复和优化。
- [x] P3 为 `launcher-settings.json` 和 `metadata.json` 提供内置的 json schema

### 2026-03-31

- [x] P2 在 `build.gradle.kts` 中正确配置 pluginVerification，避免CI中的相关任务静默失败。

### 2026-04-03

- [x] P2 再次重构渲染器组件
  - Renderer - 入口
  - RenderSettings - 数据类，需要传递给Renderer和RenderContext
  - RenderContext - 非纯粹的模型类，访问者模式+模版模式
  - 相关类/接口放到同一代码文件中

### 2026-04-06

- [x] P3 本地化文件中的快速复制文本的意向
  - 复制当前语言环境下的所有本地化（条目）到剪贴板（带语言环境前缀）
  - 复制当前语言环境下的所有本地化（条目）到剪贴板（不带语言环境前缀）
- [x] P3 对于通过“生成本地化动作”创建并打开的临时本地化文件：
  - 直接提供编辑器通知，以及在右侧提供对应的动作，以便快速复制文本
  - 可以配置是否按字母顺序排序本地化（条目），以及小节之间是否加空行
- [ ] P4 脚本文件、本地化文件、CSV文件的序列化器与反序列化器。从PSI转化为一种更加JSON友好的格式。并且支持多种配置项，以兼容不同的格式偏好。

### 2026-04-13

- [x] P2 消除或重构initializer组件 & `PlsDataPathService`

### 2026-04-17

- [x] P2 模组描述符文件（在项目视图以及其他地方中）的图标与显示文本不符合预期的回归BUG

### 2026-04-20

- [x] P3 `CwtDefineConfig` - 为定值提供专门的规则以及基于此的语言功能。
- [x] P3 接上，在解析类型规则和声明规则时，强制（目前可以硬编码）排除定值和内联脚本相关的。
  - 引入 `configFilterProvider`

### 2026-04-21

- [x] P4/DELAY ~~验证和评估内联数学表达式的语法是否需要按运算符顺序展开节点，并同步调整评估器的代码。~~ - 目前是用堆栈维护评估器状态的。
- [x] P2 color scheme - 优化/整理配色选项和预览文本
- [x] P3 检查设置页面，优化文字表述，修正错误
- [x] P3 为规则选项提供文档注释，基于schema规则文件。
- [x] P3 在schema规则文件中补充文档注释。
- [x] P3 清理和优化各个代码检查的检查项描述和报错描述。
- [ ] P3/DELAY 3.2.0+ （参考Rust插件的宏展开的相关功能）提供展开scripted trigger/scripted effect/inline script（乃至定义注入）的两种意向动作（递归+单步）
  - Rust插件的参考实现：弹出一个包含编辑器的popup（无顶栏，非dialog）
  - 暂不考虑提供装订线图标（Rust插件会在光标位于当行时提供）
  - 暂不考虑在预览中适用语义高亮（Rust插件当前未适用）
- [x] P3 如果用户在内联数学表达式中引入封装变量引用时使用了 `@var`（而非正确的 `var`），可以考虑在语法层面兼容，但是通过annotator提供报错和快速修复。
- [ ] P2/MS 3.1.0+ 重构复杂表达式的API，尤其是解析逻辑与校验逻辑。
  - 关键词：Token、TokenStream、Scanner、Resolver
  - 关键词：Visitor、Validator?、Evaluator?
  - 考虑将相关代码移到 `icu.windea.pls.expression`

### 2026-04-27

- [x] P1 适用 `FileRenderCodeInjector` 时，如果需要解析 rootInfo，多次调用 `ParadoxMetadataService.getLauncherSettingsJsonFile` 可能导致 IDE 冻结一段时间

### 2026-05-01

- [x] P2 重构 rootInfo rootMetadata rootMetadataInfo 的相关逻辑
  - 解析这些数据时，不应也不需要依赖VFS，因此也无需 readAction。
  - 直接基于 `Path` 定位文件，解析时不需要依赖文件的PSI。
- [ ] P4 重构和扩展基于Diagrams插件/调用层级的图表功能
  - 优化相关的设置页面，提供更好的、更易扩展的配置方式。
  - 考虑在已有EP的基础上再次提取插件特定的EP。
  - 借助AI，收集想法，考虑提供更多种类的图表。
- [ ] P3 如果tiger输出的json中提供了快速修复信息，考虑完善集成以适用 - 目前看起来并未提供
- [ ] P2/MS 3.1.0+ 优化对复杂表达式的支持：优化对动态链接节点中传入的字面量的处理逻辑
- [ ] P2/MS 支持匹配带前缀标签的脚本表达式（"前缀标签"指目标脚本表达式之前紧邻的作为前缀的字符串，例如 `k = list v` 中的 `list`） (#263)

### 2026-05-02

- [ ] P3 重构/重新设计插件设置的数据类和页面
- [x] P3 再次验证索引游戏目录时的性能，检查是否存在性能回退

### 2026-05-04

- [x] P4 对代码补全系统的重构
  - 改为传递专门的、只读的上下文对象，而非直接传递processingContext
  - 按需复制上下文对象，以切换上下文
- [x] P4 对查询和查询器的重构
  - 改为传递专门的、只读的上下文对象，而非直接传递searchParameters
  - 按需复制上下文对象，以切换上下文
  - 重构和清理代码，以便后续进一步重构，以允许更灵活的查询
- [x] P2 增强对定值（define）的支持
  - [x] 特殊的图标、高亮、快速文档
  - [x] 代码补全（适用于声明处）
  - [x] 导航动作、装订线图标和实现查询（仅适用于定值变量）
  - [x] 相关代码检查（重载、不正确的重载）（仅适用于定值变量）
  - [x] 引入定值规则（defineConfig），提供快速文档文本和规则上下文
  - [x] 适配相关规则的导航（relatedConfigProvider）
- [x] P3 将 directiveConfig 重命名为 macroConfig（对齐Rust）

### 2026-05-05

- [x] P3 #314 支持在 rowConfig 中指定列的数据表达式时，使用 `value[x]`、`value_set[x]`等，从而将匹配的列解析为单个的动态值

### 2026-05-06

- [x] P2 提供工具动作，弹出对话框，以便快速复制各种路径与链接。
- [ ] P3/CONSIDER 重构或重新编写代码，以更好地生成与合并规则，便于维护
  - 如果要考虑严谨性、可扩展性和可维护性的话，事情会变得非常复杂。
  - 不能简单地只设计一个 generator 组件，考虑分成 dataExtractor/dataMerger/generator 等组件，并且拥有额外的工具类和上层组件。
  - 后续改进时，可以考虑引入AI。

### 2026-05-11

- [x] P3 增强对 mesh locator 的支持
  - 将这些引用视为动态引用，尽管其声明实际上位于 .mesh 文件中。
- [x] P3 增强对 shader effect 的支持
  - 将这些引用视为动态引用，尽管其声明实际上位于 .shader 文件中。

### 2026-05-19

- [ ] P4 新增参考文档：功能速查表 - 可从xml配置文件提取，可借助AI

### 2026-05-20

- [x] P3 2.1.9 同步和补充对 `SpecialPathservice` 和 `SpecialUrlService` 的测试（仅打印）。

### 2026-06-09

- [ ] P4/MAYBE 提供实用工具动作的EP接口，以及一组预定义的实用工具动作
  - EP 接口：`icu.windea.pls.ep.tool.ExtraUtilityProvider`
  - 设置类：`icu.windea.pls.lang.tool.ExtraUtilitySettings`
  - 服务类：`icu.windea.pls.lang.tool.ExtraUtilityService`
  - 预设：打包模组（可配置）/审计游戏和模组文件（按查询作用域）/调用渲染器（不确定）
- [x] P2 2.1.10 重构 path/expression/complexExpression/config/configExpression 的解析器与解析的相关代码（改为：模型接口上的静态解析方法 + 委托给解析器类的对应方法）
- [x] P2 2.1.10 重构 expressionSupport 以及相关代码（精简与规范化）
- [x] P3 2.1.10 重构代码补全系统的相关代码（改为：传递专门的、只读的上下文对象+存在全局上下文/动态上下文/特定上下文，需要一定的设计工作）
- [x] P3 2.1.10 提供动作，以进行定义/定义注入之间的差异比较。
- [x] P2/MS 2.2.0 完善对 CSV 文件与 rowConfig 的支持 (#314)
  - [x] 允许在 CSV 文件中声明复杂枚举值（提案：列规则上的 `## declare_complex_enum = x`）。
  - [x] （已移除）~~允许在 CSV 文件中声明定义（提案：列规则上的 `## declare_type = x`）。~~
    - 将一整行视为定义声明，将某个列视为指定了定义名的列。
    - 需要架构上的大幅重构，并且涉及一些领域设计上的问题，因此暂不考虑。
  - [x] 为 rowConfig 添加字段 type，可选值包括 key/index，默认 key。表示是按键还是按索引来匹配行中的每一列。
    - 表头列的列名（columnKey/columnName）可以重复，因此在解析规则数据和语义解析时，可能需要基于列索引，而非列名。
  - [x] 为 rowConfig 添加字段 skip_last_row 和 skip_last_column，值为布尔值。表示匹配与解析时是否忽略最后一列/最后一行。
    - 表头列的最后一列，以及文件中的最后一行，可能需要在语义解析时忽略，因此需要提供对应的规则字段。
  - [x] （已移除）~~考虑将从（脚本/CSV）表达式解析为复杂枚举值的表达式引用（即PSI引用）的逻辑，提取为需要置顶的 expressionSupport 的EP实现。~~
    - 后续也可以考虑以类似方式处理各种特殊标签。
    - 目前不采用，对于特殊标签和复杂枚举值声明，使用需要提前处理、可能不依赖匹配的规则的特殊硬编码逻辑。
  - [x] 调整相关的代码检查的代码。

### 2026-06-10

- [ ] P4 通过新引入的EP，提供更多标准/特殊/定制化的层级视图
  - EP 接口：`icu.windea.pls.ep.hierarchy.ParadoxDefinitionCallHeirarchyViewProvider`
  - 两种主要类别：过滤型  VS 关系型。
  - 前者仅显示定义节点，并且只是过滤要显示的定义类型。
  - 或者通常仅显示定义节点，可以更改子节点的获取方式。
- [x] P4/2.1.10 借助AI，提供更多 specialPathProvider 和 specialUrlProvider 的默认EP实现

### 2026-06-11

- [x] P2 补充维护者笔记，公开路线图
- [x] P2/MS 3.0.0 修订参考文档，尤其是各个参考手册（修正事实性错误，补充必要的细节）
- [x] P2/MS 3.0.0 改进与补充 `README.md`
  - 叙事/问题解决/FAQ/已知限制/……
- [x] P2/MS 3.0.0 新增与补充 `CONTRIBUTING.md`
  - 概述，说明如何贡献代码/文档/规则（步骤/建议/复杂性警告）
- [x] P2/MS 3.0.0 改进与补充 `CONTRIBUTORS.md`
  - 概述，列出主要贡献者（代码/文档/规则/特别感谢/其他）
- [ ] P2/MS 3.2.0+ 支持内联定义（索引/查询/语义信息/引用解析/快速文档内嵌提示/……）
  - 即通过内联脚本声明的定义，其名字可以取决于传入的参数值
- [ ] P3 3.2.0+ 实现内联脚本的展开评估器，提供对应的意向动作（单步展开/递归）
  - 点击打开非阻塞的对话框，可以复制文本，可以打开为临时文件
  - 保留处理后仍然带参数的用法
  - 忽略存在递归的用法，并且给出警告（注释）
- [ ] P3 3.2.0+ 实现scripted_trigger/scripted_effect 的展开评估器，提供对应的意向动作（单步展开/递归）
  - 详细说明同上
- [ ] P3 3.2.0+ 实现定义注入的展开评估器，提供对应的意向动作（合并当前/合并所有）
  - 点击打开非阻塞的对话框，可以复制文本，可以打开为临时文件
- [ ] P3/MAYBE 3.1.0+ 实现 script_value 的评估器，提供对应的意向动作（求值数值结果）
  - 这可能需要依赖游戏运行时的上下文（此时显示为动态结果/条件结果）
- [ ] P4/MAYBE 提供特殊的工具动作，以对当前文件设置或清空注入的文件信息

### 2026-06-12

- [x] P2 2.1.10 支持形如 `event_target:target@root` 的动态链接节点
  - 可在作用域字段表达式（scopeFieldExpression）和值字段表达式（valueFieldExpression）中使用，适用于传入的任意类型的动态值
- [x] P2 2.1.10 支持标签集表达式（tagsExpression）
  - 写：`set_flags = "tag1,tag2"`
  - 读：`required_flags = "tag1,not(tag2)"`
  - `tag1` 和 `tag2` 视为标识符（动态值），`not` 视为关键字，允许多余的空白
  - 要求必须用双引号括起，否则给出警告
- [x] P2 2.1.10 （已移除）~~支持数组定值引用表达式（arrayDefineReferenceExpression）~~
  - 格式：`array_define:Namespace|Name|Index`，索引从0开始
  - 区别于已支持的 defineReferenceExpression
  - 用于：CK3/VIC3/EU5
  - 移除：情况比预想的更加复杂，实际上，`array_define:Namespace|Name|Index` 自身是一个值字段表达式，`Namespace|Name|Index` 则是其中嵌套的数组定值引用表达式。
- [x] P2/FAST 2.1.10 在推断游戏类型时，同时提供描述信息，并在模组设置对话框中显示
  - 例如说明模组目录直接位于游戏创意工坊目录下，因此被推断为对应的游戏类型
  - 此时不允许在模组设置对话框中更改游戏类型
- P2/FAST 2.1.10 （已移除）~~在打开项目时，递归扫描项目中的目录，检测未配置游戏目录的模组目录，并逐个发送警告级别的通知~~
  - 跳过以 `.` 开始的目录、游戏目录和模组目录
  - 尽管已经在文件级别提供了警告级别的编辑器通知……
  - 忽略：存在其他类似的编辑器通知

### 2026-06-13

- [ ] P2 新增与补充关于复杂表达式的参考文档
- [ ] P2 新增与补充关于常见术语（IDE/领域）的参考文档

### 2026-06-15

- [x] P2 清理 `CHANGELOG.md`，进一步确定编写规范
- [x] P3 如果当前光标位于一个复杂表达式中，按照复杂表达式的结构来展开光标（Extend Selection） - 相关EP：`extendWordSelectionHandler`
- [ ] P4 考虑将与定值相关的语言构造/领域概念，从 *define/defineNamespace/defineVariable* 重命名为 *defineNamespaceOwner/defineNamespace/define* - 不是特别必要，但现有方案可能导致一些歧义……

### 2026-06-16

- [x] P1 2.1.10 [Stellaris] 兼容 Stellaris 4.4 开始出现的 `? =`（包含空白的安全赋值运算符）
- [x] P1 2.1.10 [Stellaris] 在文法级别区分 Stellaris 4.4 中的 `? =` (SAFE_CALL_ASSIGN) 与 CK3/VIC3/EU5 中的 `?=` (SAFE_ASSIGN) & 优化格式化逻辑
- [x] P2 2.1.10 [Stellaris] 完善代码检查 `ParadoxScriptIncorrectSyntax`：验证 `? =` `?=` 是否受游戏类型支持，且左值和右值是否在文法级别合法
- [x] P3/QoL 2.1.10 提供意向和代码检查，以在作用域调用语句的安全形式（`owner ?= ...` 或 `owner? = ...`）与普通形式（`owner = ...`）之间进行转换
- [x] P3/QoL 2.1.10 提供意向和代码检查，以在作用域调用语句的链式形式（`root.owner = ...`）与嵌套形式（`root = { owner = ... }`）之间进行转换（不检查调用链是否过长）

### 2026-06-17

- [x] （已移除）~~P2/QoL 提供扩展的规则选项，通过引用额外的文件位置来注入文档注入~~
  - 提案：`## documentation = some/doc.md`
  - 提案：`## inject_doc` （使用当前路径） / `## inject_doc = some/config.cwt@some/path` （使用指定路径）

### 2026-06-19

- [x] P3/QoL 2.1.10 提供代码检查 `UnmatchedFileInspection`（对于脚本文件或CSV文件），以报告当前文件无法匹配到任何 `CwtFilePathMatchableConfig`（默认级别：`WARNING`） - 这意味着当前文件是特殊的，或者缺失相应的规则
- [x] P3/QoL 2.1.10 考虑与验证能否将 `ParadoxInlineScriptEditorNotificationProvider` 改为 `DeclaredInlineScriptInspection`（默认级别：`TEXT ATTRIBUTES`） - 为了对齐已有的 `UnusedInlineScriptInspection`
- [ ] P3/QoL 3.1.0+ 支持扩展的规则选项 `## doc = some.md`，通过引用指定的文档路径，从而包含额外的快速文档文本 - 同时补充相关参考文档
- [ ] P3/QoL 3.1.0+ 支持扩展的规则选项 `## inject_doc`（使用当前规则路径）或 `## inject_doc = some/config.cwt@some/path`，通过引用指定的规则文件路径上的指定规则路径，从而注入额外的快速文档文本 - 同时补充相关参考文档
- [ ] P3/QoL 3.1.0+ 提供对规则文件中的文件路径引用和规则路径引用的引用解析

### 2026-06-22

- [ ] P3 3.3.0+ 提供数据流分析，以及相关代码检查，以检测作用域是否（在当前上下文处）存在
- [ ] P3 3.3.0+ 提供数据流分析，以及相关代码检查，以检测特定类型的动态值（event_target/variable）是否（在当前上下文处）存在
- [x] P2 3.0.4 ~~支持 *位置感知的数据类型*，适用于定义和本地化的匹配（如 `localisation|$_name,$_desc`），并替换掉现有的 *后缀感知的数据类型* （如 `localisation|_name,_desc`） (#340)~~ - 已变更
- [ ] P4 3.1.0+ 推断作用域时，可以采用 *快速推断* 策略，而非默认的 *合并所有* 策略
- [x] P3 2.2.0 支持 *并集规则（unionConfig）*，类似枚举规则（enumConfig），但是其中预定义的是任意数据表达式
- [x] P3 2.1.10 在工具菜单中新增规则系统相关的动作，并且另外提供动作，以强制刷新内置规则目录、强制刷新规则分组数据

### 2026-06-24

- [x] P3 2.2.0 对于 *模式感知的数据类型*，除了 *常量/模板/ANT路径模式/正则* 之外，额外支持 *GLOB模式*
- [x] P2 2.2.0 提取 EP `incorrectSyntaxChecker` - 对齐已有的 `incorrectExpressionChecker`

### 2026-07-04

- [x] P3 2.2.0 提取 EP `unresolvedExpressionDecorator`
- [ ] P3 3.1.0+ 重构查询相关本地化和相关图片的API，考虑提供EP和查询器

### 2026-07-06

- [ ] P3 3.1.0+ 考虑提供 `ParadoxModiferSearch`
- [ ] P3 3.1.0+ 考虑提供 `ParadoxRelatedLocalisationSearch`
- [ ] P3 3.1.0+ 考虑提供 `ParadoxRelatedImageSearch`
- [ ] P2 3.1.0+ 确定、验证和规范化重命名定义的逻辑
  - 解析得到文本范围完全匹配的脚本表达式元素（nameField / nameIdentifier），然后调用 elementManipulator 或者  seValue。
  - 考虑新增 `ParadoxDefinitonNameService`，或者完善 `ParadoxDefinitonService`
  - 提取 `ParadoxDefinitionManipulationService`，主要用于重命名
  - 考虑优化：可以从 typeKey 或者 nameField 出发来重命名对应的定义
- [ ] P2/MS 3.2.0+ 支持内联定义
  - 新增“可能声明定义”的内联脚本用法的存根索引。
  - 查询内联定义时，先查询这些内联脚本用法，在对应的脚本属性上一组缓存解析信息（inlineDefinitionInfo），依赖于自身和所有内联脚本文件。
  - 解析时，先找到最相关的那个内联脚本文件，对其进行展开，将定义名、定义类型等评估结果，以及内联脚本用法和定义模板的 PSI 指针，一同保存下来。
  - 仅缓存 inlineDefinitionInfo，后续再转为 definitionLightElement，并且直接使用 definitionInfo 作为字段，以适配已有架构。需要进行一定的重构和调整。
  - definitionLightElement 也继承自 definitionElement，但在快速文档/装订线图标等处拥有不同的行为逻辑，并且不提供内嵌提示。另外，与其他大部分 lightElement 不同，它存在一个确定的、可导航的声明处（也就是对应的内联脚本用法）。
  - 在声明了定义的内联脚本用法处，提供额外的快速文档/装订线图标，以说明这一点。
  - 如果定义名来自单一的脚本表达式元素，并且文本范围完全匹配，那么更完善的方案是，认为此内联定义是可重命名的。并且，可以考虑提供额外的代码高亮。

### 2026-07-07

- [ ] P3 事件链解析应能跨越 scripted_effect
- [ ] P2 3.1.0+ 继续分析与优化构建索引时的性能和内存占用
- [ ] P2 3.1.0+ 继续分析与优化完成项目分析后的性能和内存占用

### 2026-07-11

- [x] P3 3.0.0 API 变更：将 EP `unresolvedExpressionDecorator` 改为 `unresolvedExpressionChecker`
- [x] P2 3.0.0 改为为内联脚本文件提供编辑器通知，而非代码检查，以避免无法适用于非项目文件（回退到 `ParadoxInlineScriptEditorNotificationProvider`，移除 `DeclaredInlineScriptInspection`）
- [x] P2 3.0.2 完善脚本文件的 lexer：更好的对可选空白和高级插值语法（如 `a_$p$_[[p]b]`）的支持
- [x] P2 3.0.0 完善本地化文件的 lexer：更好的对可选空白和高级插值语法（如 `a_$p$_[b]`）的支持
- [x] P3 3.0.1 对于作为上下文的规则以及匹配的规则，有时需要展开并集（`union[x]`）和别名（`alias_keys_field[x]`）

### 2026-07-14

- [ ] P4 在快速文档中渲染尺寸较大的 dds 图片（可能也包括其他格式的图片）时，快速文档的 popup 可能会发生抖动
- [x] P2 3.0.1 对于 `alias[x] = union[y]`，匹配逻辑不符合预期 (#374)

### 2026-07-16

- [x] P3 3.0.1 移除 FastList 等别名，需要明确 fastutil 的对象集合并不一定意味着性能优势，有时可能更适合使用 ImmutableList 或 SmartList，并且IDE目前并不能很好地支持别名导入，同步记录架构决策
- [x] P3 3.0.1 （忽略）~~评估是否可以在原始的索引数据（indexData 和 stub）中直接使用数组，以最大化性能和最小化内存占用，同步记录架构决策~~ - 然而构建过程通常是动态的，只是在反序列化时大小是固定的 - 仍然保持使用 ImmutableList，同步记录架构决策
- [x] P3 3.0.1 接上面两条，记录关于“集合选型”的整体上的架构决策
  - 这是偏细节的决策，因此目前不一并写入代码规范文档。
- [x] P2 3.0.1 定义名应允许为任意字符串字面量（而非仅限合法的标识符） (#369)
  - 这通常见于定义名来自属性值的情况。
  - 特别的，需要兼容包含空白的情况，进行代码补全时按需加上引号。
- [x] P2 3.0.1 考虑将 `ROADMAP.md` 移到 `documents/notes/开发路线.md`，将原本的 `开发路线.md` 重命名为 `想法记录.md`
  - 这仍然是一个更偏维护笔记性质的文档，并且是几乎全部用中文写的，出于对齐的目的，最好同样归为维护者笔记。
  - “开发路线”笔记用于记录已经放到开发路线图上的，相比更新日志拥有更多细节的更新事项，并且主要按照版本归类。这里涉及的细节如果过多，可以考虑移到且链接到“架构决策”笔记或“问题解决”笔记，乃至单独的参考文档和需求文档。这份笔记是进一步整理后的。
  - “想法记录”笔记用于记录随时产生的，主要以待办事项的形式出现的想法，并且主要按日期归类。这份笔记并不会包括所有形式的想法，也不会包括所有已记录的待办事项，只是选择公开的、相对明显和确定的那些。

### 2026-07-21

- [x] 重命名：显示名称/localizedName -> 展示名字/presentableName
- [x] 重命名：显示文本/localizedText -> 展示文本/presentableText

### 2026-07-23

- [ ] P3 3.1.0+ 考虑进一步重构 select API
  - 主要思路是更好的链式调用方式，更好的向上或向下查询的方式
- [ ] P3 3.1.0+ 考虑进一步重构 search 和 searcher 的相关API
  - 主要思路是更好的使用方式，比如直接通过单次链式调用执行查询，无需额外创建和传入 selector 对象。
- [ ] P2 3.1.0+ 规范化展示（presentation）的相关 API
  - 展示：包括文本展示（textPresentation，来自本地化文本/扩展规则/resourceBundle/等等）和图形展示（graphPresentation，来自图标/图片/切分后的图片/等等）。
  - 区别于“名字/name”，一些目标（定义/动态值/等等）也存在“展示名字/presentableName”，一般来自最相关的本地化或同名的本地化的文本。
  - 对于展示名字、相关本地化、相关图片，存在不同的适用目标和不同的来源策略，考虑提供对应的EP。
  - 相关代码应主要位于 `icu.windea.pls.lang.presentation`。
  - 考虑提供 manager，用于从各种目标获取展示名字、相关本地化、相关图片、等等。
- [ ] P2 3.1.0+ 规范化数据（data）的相关 API
  - 数据：接近原始状态的数据，适用于脚本/本地化/定义/等等，可通过属性委托和数据模型类等方式获取，通常是经过解析（`@sv`）和评估（`@[...]`）的。
  - 相关代码应主要位于 `icu.windea.pls.lang.data`。
  - 考虑重构和提供 dataManager/dataResolver。
  - 考虑移除已有的 dataProvider  EP。不用显式注册，如果要扩展，直接新增数据模型类即可。
  - 考虑提供 `ParadoxDataManager`，用于从表达式的模型或 PSI 转换为指定类型的数据。
  - 考虑在未来另外提供 `ParadoxJsonDataManager`。
  - 目前仅按需提供特定游戏类型和定义类型的定义数据模型类。
- [ ] P2 3.1.0+ 规范化可视化（visualization）的相关API
  - 可视化：基于HTML/Swing/WebView的进阶图形展示。
  - 相关代码应主要位于 `icu.windea.pls.lang.visualization`。
  - 考虑重构和提供 visualizationManager/visiualizationResolver/相关工具类。
  - 考虑移除已有的 visualizationProvider EP。不用显式注册。如果要扩展，直接新增组件类即可。
  - 目前仅提供（基于Swing UI的）科技卡的可视化组件类。
  - 插件自身不应也不计划直接提供更加进阶的可视化组件类。
  - 然而，仍然有可能在未来额外提供一些基于 Swing UI 的可视化组件类。
- [x] P2 3.0.1 优化索引逻辑：使用更精确的 inputFilter，避免在不必要时仍然更新索引（参见 `FileBasedIndexExtension` 的文档注释）
- [x] P2 3.0.1 重构测试作用域方法，提取到 `ChronicleTestScope`
- [x] P2 3.0.1 重构 `CwtDataExpression` （元数据不应公开可变，以及其他）

### 2026-07-28

- [x] P4 `icu.windea.pls.config.option.CwtOptionMetadata.predicate` - 目前从未被实际使用，考虑移除、注释、或者提供快速返回策略
  - 参见：`cwt/cwtools-stellaris-config/config/common/scripted_actions.cwt`
- [ ] P4 `ParadoxDefinitionSubtypeExpression` - 考虑支持 `|` 运算符，用于取并集（但这不是必要的，`!` 和 `&` 应当已经足够）
  - 参见：`cwt/cwtools-stellaris-config/config/common/scripted_actions.cwt` L134

### 2026-08-03

- [x] P2 3.0.1 链接前缀（即动态链接的名字，如 `event_target`）应忽略大小写
- [x] P2 3.0.2 完善作用域的匹配和合并逻辑，兼容“并集作用域”
  - 主要目的是为了兼容 Stellaris 中的 `carrier` 作用域。
  - 或者称之为“带继承关系的作用域”。
  - 考虑复用并应用作用域规则的字段 `is_subscope_of`。
- [x] P3 3.0.2 完善字面量的加括号/去括号（quote/unquote）逻辑，进行更严格的检查以避免意外行为
  - 新增 `PsiQuoteAwareElement` 接口，提供方法 canQuote/canUnquote/needQuote 等。
  - 提供更完善的 setName/setValue/elementManipulator/quoteIntention/unquoteIntetion 的实现。

### 2026-08-03

- [x] P2 3.0.1 优化：为合并索引提供专门的上下文对象，直接在其中缓存 expressionReferences，并且跳过不需要的逻辑，
- [x] P2 3.0.1 优化：为 `ParadoxCompositeLocalisationIconSupport.fromDefinition` 中注册过的定义类型提供单独的索引约束
- [x] P2 3.0.1 优化：为定义和本地化提供单独的、对应已有的索引约束（`indexConstraint`）的受限索引（`constrainedIndex`）
- [x] P2 3.0.1 优化：查询定义和复杂枚举值时，如果指定了类型信息，在访问文件索引之前，预先对文件进行过滤

### 2026-08-05

- [x] P3 3.0.2 在架构决策文档中补充章节：懒加载的魔法与24字节的摩擦
- [x] P2 3.0.2 修正名需要忽略大小写，尤其是在匹配和解析时 ([#385](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/385))
- [x] P2 3.0.2 修正的图标对应的文件名需要忽略大小写 ([#385](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/385))
- [x] P2 3.0.2 尽管修正名被认为是忽略大小写的，相关缓存的 cacheKey 应当仍然需要使用原始的 modifierName ([#385](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/385))
  - 这只是在检查相等性/包含关系时是忽略大小写的。

### 2026-08-18

- [x] P2 查询文件路径时，应可以指定是否忽略文件名的大小写 ([#385](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/385))
  - 对于修正图标忽略大小写，对于普通图标和其他文件目前认为不忽略大小写。

### 2026-08-23

- [x] P3 3.0.2 需要为引号处理的相关重构补充ADR（包括当前已经采用的一些抉择和假设）
- [x] P3 3.0.2 需要为并集作用域支持（匹配和合并）的相关重构补充ADR（包括现状、改进点、假设等），另外也需要补充测试（尽管接近单元测试）
- [x] P3 3.0.2 进一步的对引号处理的相关重构：引入 `QuotePattern`
  - 这是一种“策略模型”类，既包含一些只读的数据，也提供对特定逻辑的策略。
  - 相关的接口代码与实现代码统一移到 `icu.windea.pls.core.text`。
  - 在 `icu.windea.pls.core.TextExtensions.kt` 中提供相关的扩展方法。
  - 迁移代码、补充细节。
- [x] P4 3.0.2 同样地，考虑引入 `EscapePattern`
  - 相关的语义层的代码，需要考虑移到语言基础设施层。
- [x] P4 3.0.2+ 考虑引入区分于 `CwtLocaleConfig` 的 `ParadoxLocale`（主要目的是避免一些不太期望的模块依赖）  
  - 尽管这看上去是一个更加规范和理想的选择，但是涉及的范围过大。

### 2026-08-25

- [x] P2 3.0.2 引入 `ParadoxAnnotatedData`。
  - 模型代码位于 `icu.windea.pls.model.data.annotated` 中。
  - 其他相关代码位于 `icu.windea.pls.lang.data.annotated` 中。
  - 迁移自 `icu.windea.pls.lang.codeInsight.annotated`。
  - 提供 `ParadoxAnnotatedDataPresets.kt`（一组预定义的模型实现）。
  - 提供 `ParadoxAnnotatedDataFactory`。
  - 这类“注解数据”可用于提取、嵌入、渲染、检查一些关键语法信息和语义信息。
  - 可以用来实现 annotatedRenderer，而这又可用于快照测试。
- [ ] P2 3.1.0+ 引入 `ParadoxData` `ParadoxDataSource`。
  - 模型代码位于 `icu.windea.pls.model.data` 中。
  - 其他相关代码位于 `icu.windea.pls.lang.data` 中。
  - 提供 `ParadoxDataPresets.kt`（一组预定义且按需提供的模型实现）。
  - 提供 `ParadoxDataService` `ParadoxDataFactory`。
  - 这类数据是基于上下文的，dataSource 作为数据源提供元数据、上下文信息、查询方法等，data 则是各种特定上下文中的数据模型类（比如事件的数据模型）。
  - 可以用来在为前后端代码提供限定的、仅必要的上下文数据。
  - dataSource 不应在接口层面绑定PSI，但是默认实现自然是基于PSI的。查询方法得到的可以是切换后的 dataSource，或者具体的 data，或者可直接序列化的数据。
  - data 应尽可能地作为纯粹的数据类，通过手动方式或者基于注解的方式来创建（排除基于属性委托的方式，因为这不怎么适用于数据类）。其字段除了可直接序列化的数据之外，也包括一个可选且只读的 metadata 字段（需要为其设计序列化和反序列化的方式）。
  - 主要面向脚本文件提供，但也要考虑为本地化文件和 CSV文件提供（尽管使用场景相对受限）。
  - 通常不需要在创建时严格检查游戏类型/文件信息/定义信息等，而是直接假设正确，应在调用处保证。
- [x] P3 3.0.4 考虑将 JSON 序列化框架从 jackson 改为 kotlinx-serialization
  - 主要目的是为了未来能够更加轻松地接入 ktor/rpc/web-view。

### 2026-08-26

- [x] P4 3.0.4 意外行为：Markdown 文件中的部分内联代码（如 `import icu.windea.pls.ChronicleFacade`）可以被意外地通过查找用法指向到 `effects.cwt` 中的多个 effect
  - `icu.windea.pls.ChronicleFacade` ✖
  - `import icu.windea.pls.ChronicleFacade` ✔
  - `ArrayList` ✖
  - `ArrayList()` ✔
  - `ArrayList(...)` ✔
  - 可能来自：`icu.windea.pls.lang.search.searchers.usages.CwtConfigSymbolUsagesSearcher`
  - 可能来自：`icu.windea.pls.lang.search.searchers.usages.CwtConfigUsagesSearcher`
  - 也可能来自 Markdown 插件自身……

### 2026-09-01

- [ ] P2/MAYBE 提供更完善的“块模版/子句模板”的代码补全
  - 基于规则文件以及特定算法，且提供一定的配置项。
  - 不需要依赖LLM（无论远程和本地），而是通过算法实现。
  - 这里的算法实现应当便于维护和扩展，考虑提取服务和EP。
  - 主要适用于键为常量的子属性，如果数量较少存在差异，需要考虑标注为参数/约束。
  - 可能需要限制条目个数。可配置最大条目个数和换行阈值。
  - 预期有相当的复杂性，考虑视为里程碑。
- [ ] P3 3.1.0+ 对于脚本文件和本地化文件中的那些特殊语法（插值/富文本），需要研究一下在不同游戏中的支持情况
- [ ] P3 3.0.4 分离出代码高亮的配置项分组（语义高亮、抑制插值内容/注入内容的首尾语法错误、等等
- [ ] P4 3.0.4 对于脚本文件，考虑从 `IncorrectSyntaxInspection` 分离出 `UnsupportedOperatorInspection`，以强调这是“不支持的语法”，并且通常不应禁用这项检查
- [ ] P4 3.0.4 通过 `IncorrectExpressionInspection` 报告字符串/快形式的颜色字段的参数不正确（越界/缺失/过多）
- [ ] P4 3.0.4 通过 `IncorrectSyntaxInspection` 报告颜色块的参数不正确（越界/缺失/过多）
- [ ] P4 3.0.4 完善颜色块的语法支持（使用特殊的词元类型）
- [x] P4 3.0.4 完善对CSV文件的语言功能支持：通过 contextInfo/stickyLines 置顶表头（已存在，参见 `ParadoxCsvDeclarationRangeHandler`）
- [ ] P4 3.0.4 对于脚本文件，考虑统一 colorfulText/textIcon/textFormat 的风格（PSI命名/词元类型命名/AST结构/等等），可能的方案是将 colorfulText 改为 textColor + textColorText

### 2026-09-02

- [ ] P3 3.1.0+ 需要进一步完善对内联脚本和参数的上下文规则的推断逻辑（结合对游戏脚本文件的分析）

### 2026-09-07

- [ ] P3 3.1.0+ 如果存在来自 `Unresolved...Inspection` 或 `UnsupportedRecursionInspection` 的报错，且可通过更改代码检查的配置项来忽略符合条件的报错，则提供对应的快速修复，以通过这种方式快速忽略当前位置的报错
- [ ] P4 3.1.0+ 对于来自内置/远程规则分组的规则文件，支持通过编辑器通知等方式，快速打开对应的远程仓库页面
- [ ] P4 3.1.0+ 对于 `£mod_job_resort_worker_add£` 这类不存在直接对应的修正图标文件的图标引用，可能需要采用某种回退策略（通过特定代码逻辑合成最终需要的图标？），需要推定游戏引擎的实际行为
- [ ] P3 3.1.0+ `events/game_start.txt`（Stellaris 游戏目录，L943）中使用到了 `NOT = { is_same_value = event_target:sol_system_earth? }`，需要推定游戏引擎的实际行为，考虑将 `k? = v` 中的 `?` 识别为 linkedExpression 的一部分
  - 这需要级联更改相当多的内容，目前暂不考虑……

### 2026-09-08

- [x] P4 3.0.3 区分“语法宏”与“语义宏”，考虑为“语法宏”引入额外的 PSI 接口（如 `ParadoxScriptMacro`），更新相关文档和注释
- [x] P2 3.0.3 将 `configExpression` 和可能的 `config` 移出 `matchContext`，从而简化代码、减少上下文对象的创建

### 2026-09-17

- [x] P3 3.0.3+ （已移除）~~考虑在PSI层面合并 int 和 float~~
  - 例如，将 `ParadoxScriptInt` 和 `ParadoxScriptFloat` 合并为 `ParadoxScriptNumber`。
  - 原因：插件目前并不会检查数值溢出，游戏引擎也不一定仅支持 int 和 float(也有可能在一些地方支持 long 和 double)。
  - 原因：数值字面量不一定仅作为表达式使用，比如，也可以在内联数学块中使用。而在那些地方目前是不区分 int 和 float 的。
  - 原因：取消绑定意味着在进行评估时，可以更加灵活而自由地选用更合适的精确度，比如，直接使用 double 来评估内联数学表达式。
  - 忽略：暂不采用。
- [x] P2 3.0.3 进行引用解析时，在返回最终的 PSI 引用之前，需要考虑尽可能排除带参数的情况（主要适用于表达式的 PSI引用）
  - 可能已经存在相关的检查逻辑，需要确认。
  - 对于部分数据类型，可能会展开为多个 PSI 引用，此时即使带参数，也要尽可能地对可确定的文本范围进行引用解析。
- [x] P2 3.0.3+ 如果匹配得到的规则最终仍然存在多个，在一些情况下，需要进一步的过滤
  - 如果需要全部类型信息，则应保留所有规则。
  - 对于代码高亮，认为需要使用数据类型优先级最高的第一个规则。为了与引用解析的行为对齐，也可以考虑仅使用唯一规则。
  - 对于引用解析，认为需要使用数据类型优先级最高的唯一规则。
  - 对于类型信息，至少需要保留数据类型优先级最高的所有规则。
  - 对于装订线图标、内嵌提示等延伸语言功能，需要确认代码和行为，并进行分析和决策。
  - 对于作用域上下文的评估（`ParadoxScopeService.evaluateScopeContextFromMember`），认为需要使用数据类型优先级最高的唯一规则。

### 2026-09-21

- [x] P1/MS 3.0.4+ 通过新增数据类型“定义引用片段/definitionReferenceSnippet”和“本地化引用片段/localisationReferenceSnippet”，以支持片段匹配
- [x] P4 3.0.3 考虑重构 scriptExpressionMatcher/csvExpressionMatcher/scriptExpressionSupport/csvExpressionSupport 的实现风格
  - 也许可以改为使用内部类，例如 `ParadoxBasicScriptExpressionSupport.ForInt`。
  - 如此一来，就能通过查阅 `chronicle-ep.xml` 得到更清晰的初步见解。
- [x] P3 3.0.4 考虑将“优先级规则/priorityConfig”重命名为“覆盖规则/overrideConfig”，同步更改规则文件和文档
- [x] P3 3.0.4 尝试确认各个游戏的各个目录的覆盖策略，更新 `00_overrides.cwt` 和 `overrides.cwt`，并在 `documents/ai_notes/domain` 中新增笔记（附带版本和日期的标注）
- [ ] P3 考虑进一步完善 `ParadoxScriptExpressionBlockMatchOptimizer`
- [ ] P3 考虑进一步完善 `ParadoxMatchResultFactory.forBlock`，或者直接将相关逻辑整合到 `ParadoxScriptExpressionBlockMatchOptimizer` 中

### 2026-10-07

- [x] P3 3.0.5 提供轻量化的推流（push stream）
  - 提供简洁、灵活且更加符合直觉的 API 调用方式，同时保持性能
  - 零开销的推模式流（区别于 Iterator/Stream/Sequence 等拉模式流）
  - 拥有更高性能的同时，也能保持可读性
  - 声明为内联类，接收 `dispatch: Processor<in T>.() -> Boolean`
  - 提供一组预定义的内联高阶方法，如 map/filter/any/all/none
  - 可以用来直接封装 processXxx 方法，也可以用来作为 searchXxx 方法的返回值
  - 有限迁移：目前仅有限应用于强调“读”（而非“遍历”）的一些API
  - 例如：expansion/relatedItems/presentableItems 的相关代码
- [ ] P3 3.1.0+ 考虑继续重构 relatedItem/presentableItem API
  - 目标：更加简洁，更加灵活，同时保持性能
  - 考虑返回 `Query`（类似常规的查询，如 `ParadoxDefinitionSearch`）
  - 考虑改为直接返回 `PushStream`
  - 考虑一定程度上缓存结果（这会直接缓存 PSI，需要慎重考虑缓存失效策略）
  - 如果改为直接返回 `PushStream`（或者其他使用懒加载策略的返回结果），缓存结果会变得不合适，以后需要通过 profiling 验证性能表现
- [ ] P4 3.1.0+ 考虑继续重构 search API
  - 目标：更加简洁、更加灵活
- [ ] P4/QoL 考虑提供与Steam模组上传相关的实用功能
  - 以侧边栏或对话框的形式。
  - 考虑通过工具动作提供入口。
  - 或者，直接在模组描述符文件的编辑器通知中提供入口。
  - 简单来说，只需要提供一个可配置的UI，以及附带的网络IO操作，就能达成需求了。至于更加复杂的细节，比如bbcode支持，并不是那么必要。
  - 低优先级，目前仅作记录。

### 2026-10-08

- [x] P2 3.0.5 优化插件自身提供的 `CommandLineExecutor` API
  - 考虑默认委托给平台提供的 `GeneralCommandLine`/`CapturingProcessHandler`。
  - 可以通过传入 `ProgressIndicator` 来进行取消检查（抵达时间间隔阈值时）。
  - 可以指定执行超时。
- [ ] P3 3.0.5+ 考虑将 scriptedVariable/localisation 的 type 属性改为 lang 模块下的扩展属性，因为它们实际上是语义层的。然而，由于 type 的 resolve 静态方法直接位于 model 模块下，需要可能需要进一步的决策和重构
- [ ] P3 3.1.0+ 考虑提供一种纯文本形式的 hintTextRenderer
  - 可用于快照测试、上下文信息提取、RAG
  - 由于其繁琐性与复杂性，可以且应当借力AI
  - 然而，仍然需要一些设计与决策
- [ ] P4 3.1.0+ 基于上下文（用法/数据流）的对 event_target/variable 的检查（保存/使用）
  - 可参考 cwtools 源码（实际上，不限于此项检查）
- [ ] P3 3.1.0+ 考虑清理和优化AI模块，并保持在MVP级别
  - 使用更简洁、更易扩展的代码风格
  - 考虑迁移框架，或者仅迁移框架版本
  - 完善测试
  - 调整AI提示，适当地完善上下文注入机制
  - 可以考虑另外提供一些AI功能（MVP级别，有实用价值）
- [ ] P4 3.1.0+ 考虑借助AI来评估cwtools提供的检查器
  - 考虑准确性、复杂性、可参考性、可迁移性，等等
- [ ] P4 3.1.0+ 考虑借助AI来评估tiger提供的检查器
  - 考虑准确性、复杂性、可参考性、可迁移性，等等
  - 代码量可能比较大，有一定难度/上下文限制

### 2026-10-10

- [x] P3/FAST 3.0.5 在快速文档中直接渲染片段的相关本地化
  - 因为片段对应的相关定义/相关本地化可以存在多个，目前仅考虑直接在快速文档中渲染相关本地化。
- [x] P4/FAST 3.0.5 点击装订线图标后，也在弹出提示的标题中显示目标数量

### 2026-10-16

- [x] P4 3.0.5 完善基准测试
  - [x] 改为使用 `ChronicleAssume.includeBenchmark()` + JMH
  - [x] 输出带时间戳的测试报告到 `documents/reports/benchmarks/{timestamp}/`（并编写相关的 python 脚本）
- [x] P4 3.0.5 完善已有的基准测试
  - [x] `icu.windea.pls.core.match.MatchersBenchmark` -> `AntMatcherBenchmark` + `AntFromRegexBenchmark`
  - [x] `icu.windea.pls.core.match.similarity.SimilarityMatchServiceBenchmark`
- [x] P4 3.0.5 编写基准测试，以验证标有 `@Fast` 的扩展方法相比常规版本的性能表现，并输出报告文档
  - [x] `icu.windea.pls.core.StdlibFastExtensionsBenchmark`
  - [x] `icu.windea.pls.core.StdlibFsstExtraExtensionsBenchmark`
  - [x] `icu.windea.pls.core.collections.CollectionFastExtensionsBenchmark`
  - [x] `icu.windea.pls.core.collections.CollectionFastExtraExtensionsBenchmark`
  - [x] `icu.windea.pls.core.collections.CollectionFastBulderesBenchmark`
- [x] P4 3.0.5 ~~编写基准测试，以验证查询/遍历时的性能表现~~ - 搁置
  - 目前包括：List/Stream/Sequence/Query/PushStream
  - 关于这里使用的 Query/PushStream：直接在测试代码中实现并使用
  - 搁置：涉及多种复杂场景，考虑根据日后的 profiling 来分析对比更真实的性能表现

### 2026-10-27

- [x] P2 3.1.0 将最低支持的  IDE 版本 改为 IDEA 2026.3
  - 重构代码以处理平台版本和 Kotlin 版本的兼容性问题
  - 调整启用的编译器参数
- [ ] P3 3.1.0 补充和完善维护者笔记
  - 设计笔记：`language-abstractions.md`
  - AI生成的学习笔记（更系统、更全面、更准确）
  - 潜在竞品的评估笔记（CWTools 等）？
  - 潜在竞品的调研笔记（检查器等）？
- [ ] P3 3.1.0 考虑提供一些附加或实用的额外功能
  - 特点：范围可控、代码易隔离、易于AI协助编程
  - 例如：模组打包、模组上传、环境审计、文件审计、乃至规则生成
- [ ] P3 3.1.0 考虑完善插件的AI代理工作流
  - 例如：MCP、skill、command

### 2026-10-29

- [ ] P4/DELAY 移除图片处理相关的代码注入器（如 `DDSImageReaderCodeInjector`）
  - 因为需要支持直接在编辑器中渲染 DDS/TGA 图片，目前无法这样做
- [ ] P4/DELAY 内置图片解析代码，移除对外部库的依赖，移除相关的代码注入器
  - 尽管这是更理想的选择，但是会带来更多的复杂性，存在无法避免的调研、维护和测试成本
- [ ] P4 内置所有图片工具（以及检查工具），或者提供便捷入口以在使用插件时一键下载对应的工具
  - 需要另行评估

### 2026-10-30

- [x] P4 3.0.6 考虑重构和清理 `ConvertImageFormatAction`
  - 可以改为完全基于 Kotlin 协程实现，但是参考实现（`CopyFilesOrDirectoriesHandler`）目前尚未如此
  - 低优先级，只要能够正常工作即可

### 2026-10-31

- [ ] P4 modifier 的语义高亮在某些主题下（如 `Dark`）可能无法与普通属性的语法高亮相区分，需要考虑调整
  - 参见：`icu.windea.pls.script.highlighting.ParadoxScriptHighlighterColors.MODIFIER`
- [ ] P4 考虑将图片处理库改为 [kotlin-graphics/gli](https://github.com/kotlin-graphics/gli)
  - 结论：非当前目标，需要另行评估

### 2026-11-03

- [x] P4 3.0.5 引入 `CancellableInputStream` 和 `CancellableOutputStream`
  - 可通过 `checker` 进行取消检查
- [x] P4 3.0.6 引入 `MonitorableInputStream` 和 `MonitorableOutputStream`
  - 可监控总长度和已处理长度，可能需要调整命名，可能需要与 `CancellableInputStream` / `CancellableOutputStream` 合并
- [x] P4 3.1.0 ~~在代码补全中提示图片文件的尺寸（tailText，` ({width}x{height})`）~~
  - 忽略并回退：已通过 `DdsLookupInfoProvider` 和 `TgaLookupInfoProvider` 实现。
- [x] P2 3.0.6 考虑将 `ImageRenderRequest`/`ParadoxImageResolveResult` 合并为 `ImageDescriptor`
  - 更加通用，不限于“渲染”，也可用于“描述”和“解析”。
  - 提供图片层的方法 `ImageDescriptor.createImage` `ImageDescriptor.createImageIcon` `ImageDescriptor.resolveUrl`。
  - 考虑区分渲染和解析策略：`Direct` `Delegated`（converted/sliced/convertedAndSliced）。
- [x] P2 3.0.6 考虑物化图片/图标时的缓存策略（读取/渲染/解析）
  - 相关代码位置：`ImageService.createImage` `ImageService.createImageIcon`
  - 参见：`com.intellij.util.IconUtil`
  - 参见：`com.intellij.ui.icons.CachedImageIcon`
- [x] P4 3.1.0 排序：在 `ParadoxScriptExpressionSupport` 等处，将 `annotate` 方法的顺序移到 `complete` 方法之前
- [x] P3 3.1.0 重构：考虑提取 `CwtDataTypePriorities`，以更好地控制数据类型的优先级（这在一些场景下是极其敏感的）
- [x] P3 3.0.6 重构：优化 `JsonService`：新增 `JsonOptions` 并应用
  - 这里的选项应能在合适的范围内控制要使用的底层实现（参见 `Json`），并且可以控制额外的处理逻辑（如对 utf8 bom 的处理） 
  - 提供 `DEFAULT` `JSON5` 等默认选项
- [x] P3 3.0.6 重构：优化 `MarkdownService`：新增 `MarkdownOptions` 并应用
  - 这里的选项应能在合适的范围内控制要使用的底层实现（参见 `MarkdownFlavourDescriptor`），并且可以控制额外的处理逻辑
  - 提供 `GFM` `CommonMark` 等默认选项
- [x] P3 3.0.6 `DownloadOptions`（以及未来可能的 `NetOptions` 等）应可以指定重试机制，并提供默认选项，例如默认重试3次

### 2026-11-08

- [ ] P3 让 `CwtSeparatorType.DoubleEqual`（在规则文件中显式使用 `==`，而非常规的 `=`）可以影响规则匹配
  - 这已经可以影响代码检查，但未默认启用
  - 需要评估是否默认启用

## 2026-11-10

- [ ] P3 为所有 scriptTextRenderer 添加配置项 depth 和 size
- [ ] P3 为所有 csvTextRenderer 添加配置项 columnSize 和 rowSize
- [ ] P3 renderer 的输入可以更加灵活，不仅限于 element/elements
- [ ] P2 细化已有的代码检查（特别是 `IncorrectSyntaxInspection`）
- [ ] P2 对于每种重要的代码检查，交由AI进行专项验证，生成带时间戳的评估报告
- [ ] P2 从代码检查抽象出更灵活的代码检查服务，以驱动更灵活与详细的错误信息输出
- [ ] P3 （探索）游戏错误日志检测 - `error.log`
- [ ] P3 （探索）模组冲突检测
- [ ] P3 （快速）基于 `ParadoxDefinitionInheritSupport` 提供对应的装订线图标
  - [ ] 并且，考虑重构 EP 以支持双向导航

## 2026-11-11

- [ ] 3.1.0+ 初步提取出语义层通用的 `GraphModel` 以及相关的模型类、服务类、EP 等
- [ ] 3.1.0+ 初步提取出语义层通用的 `PresentationModel` 以及相关的模型类、服务类、EP 等
- [x] 3.0.6 重构 `extensions.diagram`，提取出通用代码，解决 EDT/RWA 问题
- [ ] 3.1.0+ 清理和优化AI模块，但保持MVP状态。

## 2026-11-12

- [ ] 3.1.0+ 完善 GitHub 工作流（Issue 模板、标签模板、PR 模板、自动化规则，等等）
  - [x] 3.1.0 完善仓库标签清单（`.github/labels.yml`）与 YAML Issue 模板（`.github/ISSUE_TEMPLATE/`）
- [ ] 3.1.0+ 完善 AI 代理工作流（Issue/PR 监听、自动编写维护者文档、规则自动维护，等等）
  - [x] 3.1.0 标准化 `.agents/` 目录、精简 `AGENTS.md`、落地首批项目级 Skill（`release`、`grammar-kit-codegen`、`issue-triage`）

## 2026-11-18

- [ ] 3.1.0+ 暴露更多工具动作作为 run configuration
- [ ] 3.1.0+ 重构 `extensions.diagram`：将核心逻辑提取到语义层的 `lang.diagram` `lang.graph` 等，`diagramProvider` 等尽可能仅保留作为门面和桥接

## 2026-11-27

- [ ] 3.1.0+ 润色和改进代码检查描述（AI协助）
- [ ] 3.1.0+ 润色和改进参考文档（AI协助）

## 2026-11-29

- [ ] 3.1.0+ 参考官方 Markdown 插件对表格的支持，增强插件对 CSV 文件的支持
  - 例如，提供特殊的内嵌提示（上边框和左边框）
- [ ] 3.1.0+ 让 toolProvider 完全无状态，操作时传入 options
  - options 不可变
  - options 可来自插件设置（生产环境默认）
  - options 也可来自环境变量或注入（测试环境可选）

## 2026-11-30

- [ ] 3.1.0+ 将大多数插件设置的实现方式改为 `SerializablePersistentStateComponent` + kotlinx-serialization `@Serializable data class`，并提供设置迁移器
- [x] 3.1.2 将大多数 kt 文件名中的 `Impls` 改为 `Presets`（预设）
- [x] 3.1.1 提示词的进一步改进（目前仅限本地化的翻译和润色）
- [x] 3.1.1 遗留问题：无法从快速文档中的链接正确打开 Steam 客户端（通过注入 `BrowserLauncherAppless.browse(URI, WebBrowser?, Project?)` 并协同重构 `SpecialUrlServiceImpl` 解决
  - 参见：[solutions/steam-custom-protocol-browser-launcher-injection.md](solutions/steam-custom-protocol-browser-launcher-injection.md)

## 2026-12-04

- [ ] 3.1.1+ P2 需要优化本地化文本的 lexer，以将孤立的 `&` `|` 视为普通文本（居然还还要兼容这个？）
- [ ] 3.1.1+ P2 需要优化本地化文本的 lexer，评估一些富文本语法的结尾标记（如 `£`）是否可以直接忽略（至少在语法级别 + 可能要区分游戏类型）

## 2026-12-17

- [ ] 3.1.1+ P3 重构 `ParadoxRootInfo`，让 `ParadoxRootInfo.Injected` 可选传入 `name` 和 `version`，并在相关测试（目前应当仅涉及AI数据集测试）补充相关断言。
- [ ] 3.1.1+ P2 重构 `ParadoxExpressionService` 中涉及引号处理的通用方法，如 `getExpressionOffset`，评估重构方案，以妥善处理表达式中存在 `\"` 等转义引号的场景。

## 2026-12-18

- [ ] 3.3.x 改进：让快速文档中的规则来源（如 `Built-in`）可点击导航
- [x] 3.1.2 整理维护者文档中的资源文件（`documents/notes/.assets/`，堆栈/线程转储/图片等）
  - 评估应集中放到何处。
  - 重新评估文件命名和归类的子目录。
- [x] 3.1.2 整理和补充工具脚本（`scripts/`）
  - 更加妥善的分类（例如，原本位于根目录中的那些审计脚本，可能应考虑移到子目录 `audit` 中）。
  - 适当补充一些工具脚本（例如，检测空目录、检查悬空引用链接、检查写作规范，或者其他分类的）。
  - 适当提供“入口脚本/门面脚本”（例如，已存在的 `run_reports.py`）。
  - 暂不考虑封装为内置的 skill/linting。
- [x] 3.1.2 继续完善 GitHub 工作流
  - 将 Release Notes 中给出的 roadmap 链接，替换为（或者额外给出）对应版本的 roadmap 链接。
  - 由于正式发布前必须经过 PR，PR 本身就会经过 build CI，正式发布时经过的 build CI 应当是不必要的，移除后可以加快发布流程。
  - 必须确认 CI 中的工作流状态。
  - 应当通过后台监听或前台等待，一次性地完成整个流程，例如发布流程。
- [x] 3.1.2 明确写作指南
- [x] 3.1.2 明确注释、文档、提交信息的风格、格式和哲学

## 2026-12-23

- [ ] 3.3.x `inspectionDescriptions` 中可以直接使用md文件（而非仅限html）？如果可行则应考虑迁移。可能也有其他可以直接用md替代html的地方，一并评估并按需落实。
- [x] ~~3.1.2 将 `DESCRIPTION.md` 也拆分为中文和英文两个文件~~（保留单文件，首尾存在赞赏与社区公共链接等共用区域）。
- [x] 3.1.2 将 `guidelines.md` 中关于“排序”的内容也单独拆分为一个单独的代码规范笔记。这是一个需要记录，但不太重要的部分。
