# 术语概览与翻译约定

> - 版本：`v3.1.0`
> - 更新日期：`2026-11-30`
> - 状态：**现行活规范（Living Specification）**
> - 文档定位：作为 [领域名词与术语表](terminology.md) 的简略版与思路概览版，集中说明插件领域术语的设计思路、常见命名与翻译约定、高频消歧边界及核心词汇速查对照。

---

## 一、核心思路与翻译原则

- **跨游戏统一抽象优先**：插件同时支持 Stellaris、CK3、VIC3、HOI4、EU4、EU5 等多款 Paradox 游戏。术语体系优先提炼跨游戏一致的领域抽象，而非照搬单一游戏 Wiki 或社区的字面译法（例如将不同游戏的脚本实体统称为 *定义/definition*，将 `INJECT:`、`REPLACE:` 等数据库条目模式统称为 *定义注入/definition injection*）。
- **语义定名与高风险消歧**：遇到英文近形词或跨子系统复用的词根时，优先选用区分度更高的中文译法或强制限定词，确保语义边界清晰（例如用 *定值/define* 区分 *定义/definition*，用 *封装/scripted* 强调可复用宏语义而非字面“脚本化”）。
- **面向增量演进的克制原则**：约定优先约束新增代码、KDoc、UI 文案与维护者文档。对于历史代码或外部工具中的既成差异，以在 [领域名词与术语表](terminology.md) 中标明对照与消歧边界为主，不单纯为了表面一致而发起全局改名。

---

## 二、常见命名与翻译约定

- **CWT 规则与游戏规则**：多数情况下，可以直接用 *规则/config* 指代 *CWT 规则/CWT config*，英文语境统一使用 `config` 而非 `rule`；与之相对，游戏引擎逻辑中的规则对象必须显式称为 *游戏规则/game rule*。
- **成员、属性与值**：对于 `key = value` 形式的语法项，称之为 *属性/property*，而非 *attribute* 等；对于 `value` 形式的语法项，称之为 *值/value*，若其直接位于某个容器（块、条件化块、根块等）中作为列表项而非属性值，则称之为 *直接的值/directValue*（不再使用旧称“单独的值”）；属性与值统称为 *成员/member*，再包含封装变量声明与条件化块则统称为 *语句/statement*。
- **参数与实参**：对于 `$PARAM$` 形式的占位符语法，称之为 *参数/parameter*，而非 *宏/macro* 等；调用宏或脚本值时传入的具体赋值（如 `MY_PARAM = "value"`）称为 *传入参数（实参）/argument*。
- **条件化块**：对于 `[[PARAM]text]` 形式的语法，设计规范与新文档统一称之为 *条件化块/conditional block*（部分历史 UI 文案与 KDoc 中亦见“参数化块”，新增内容优先使用“条件化块”）。
- **语法宏与语义宏**：将文法层即可识别的复用构造（如 *封装变量引用*、*参数*、*条件化块*、*内联数学* 等）统一归类为 *语法宏/syntax macro*；将语义层需由 CWT 规则驱动展开的复用构造（如 *内联脚本*、*定义注入*）统一归类为 *语义宏/semantic macro*。
- **英式拼写约定**：插件的语言名、功能名、类型命名与文档正文统一使用英式拼写 *localisation*（而非 *localization*），同时在目录探测等运行时逻辑中兼容 `localization` 拼写。

---

## 三、高频易混边界速览

- **`define`（定值）与 `definition`（定义）**：`define` 专指 `common/defines/` 中由引擎导出的底层全局常量；`definition` 指脚本中声明的具名数据实体（如事件、特质、国策）。社区常将 `defines` 译作“定义”，插件内部必须严格区分。
- **`variable`（变量）与 `scripted variable`（封装变量）**：`variable` 指游戏作用域对象上动态保存的变量（`var:x`）；`scripted variable` 指源码中以 `@var = 1` 静态声明并替换的常数（区分局部封装变量与全局封装变量）。
- **`injection` 的多层语义**：按子系统严格加注限定语。脚本语义宏称为 *定义注入/definition injection*，IntelliJ 平台子语言嵌入称为 *语言注入/language injection*，插件底层 `icu.windea.pls.inject` 字节码修改称为 *代码注入/code injection*。
- **`scope` 的跨层限定**：单提 *作用域/scope* 默认指 Paradox 脚本作用域；涉及平台或并发模型时需带限定语，如 *搜索作用域/search scope*（`GlobalSearchScope`）、*协程作用域/coroutine scope*。
- **`parse` 与 `resolve` 的区分**：二者在中文里常同译为“解析”。在代码、KDoc 与技术文档中，应保留英文或加注限定语区分文法层的 *语法分析（parse / parser）* 与语义层的 *语义解析（resolve / resolver）*。
- **`presentable name / text`**：插件 UI 与代码已统一为 *展示名字* / *展示文本*，取代旧称“显示名称/显示文本”。

---

## 四、常见词汇速查对照

### 4.1 领域与规则核心词汇

| 英文 | 推荐中文 | 常见下位或关联词条 |
| :--- | :--- | :--- |
| **config** | **规则** | *config group*（规则分组）、*override config*（覆盖规则） |
| **scope** | **作用域** | *scope context*（作用域上下文）、*union scope*（并集作用域） |
| **modifier** | **修正** | *modifier category*（修正分类） |
| **trigger** | **触发器** | *scripted trigger*（封装触发器） |
| **effect** | **效果** | *scripted effect*（封装效果） |
| **scripted** | **封装** | *scripted variable*（封装变量）、*scripted trigger*、*scripted effect* |
| **script value** | **脚本值** | *script value reference*（脚本值引用） |
| **game rule** | **游戏规则** | 不可简称为“规则” |
| **define** | **定值** | *define namespace*（定值命名空间）、*define variable*（定值变量） |
| **definition** | **定义** | *inline definition*（内联定义）、*definition source*（定义来源） |
| **on action** | **动作触发** | — |
| **localisation** | **本地化** | *locale*（语言环境 / 语言区域）、*synced localisation*（同步本地化） |
| **event** | **事件** | *event namespace*（事件命名空间）、*event target*（事件目标） |
| **sprite** | **精灵** | — |
| **macro** | **宏** | *syntax macro*（语法宏）、*semantic macro*（语义宏）、*inline script*（内联脚本）、*definition injection*（定义注入） |

### 4.2 语言构造与平台功能词汇

| 英文 | 推荐中文 | 说明 |
| :--- | :--- | :--- |
| **property** / **value** / **direct value** | **属性** / **值** / **直接的值** | 脚本与 CWT 的基础语法构造 |
| **block** / **member** / **statement** | **块** / **成员** / **语句** | 容器与节点层级统称 |
| **parameter** / **argument** | **参数** / **传入参数（实参）** | 宏形参与实参区分 |
| **conditional block** | **条件化块** | `[[PARAM]...]` 语法结构 |
| **inline math** / **complex expression** | **内联数学** / **复杂表达式** | 延迟解析或 CWT 驱动的轻量表达式 |
| **dynamic value** / **complex enum** / **snippet** | **动态值** / **复杂枚举** / **片段** | 语义级引用与匹配抽象 |
| **inspection** / **intention** / **quick fix** | **代码检查** / **意向（意向动作）** / **快速修复** | IntelliJ 平台静态分析与重构入口 |
| **inlay hint** / **line marker** | **内嵌提示** / **装订线标记** | 编辑器内联与行号旁视觉提示 |

> 完整词条表、CWT 细粒度规则类型、更多平台工程术语及跨来源对照（官方 Wiki / CWTools / Tiger），请参见 [领域名词与术语表](terminology.md)。
