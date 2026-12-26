# 测试覆盖度分析报告 - 语言基础设施模块（v3.1.1）

- 版本：`v3.1.1`
- 日期：`2026-12-12`
- 状态：`调研快照`
- 范围：`src/main/kotlin/icu/windea/pls/{cwt,script,localisation,csv}/`（含 `.bnf`/`.flex` 及 `src/main/gen/` 生成接口边界）、`src/test/kotlin/icu/windea/pls/{cwt,script,localisation,csv}/`、`src/test/testData/{cwt,script,localisation,csv}/` 及关联跨包/问题回归测试

## 1. 报告概述

### 1.1 模块范围与架构边界

本报告覆盖 `cwt`、`script`、`localisation`、`csv` 四个语言基础设施模块，盘点其词法与语法定义、PSI 接口与生成实现边界、Stub 序列化与树、格式化与代码风格、折叠、语法注释器、包围与解包、基础编辑器支持（注释器、引号处理、回车、行移动、选中扩展、大括号匹配、智能回车）、结构视图、面包屑、导航栏、拼写检查与文本工具类的测试覆盖度与测试结构规范。

在代码与依赖边界上：

- 四门语言模块下共有 `338` 个手工源码与文法文件（`328` 个 `.kt` 生产文件、`4` 个 `.bnf` 文法文件、`6` 个 `.flex` 词法文件），对应 `src/main/gen/icu/windea/pls/{cwt,script,localisation,csv}/` 下 `182` 个 Grammar-Kit / JFlex 生成的 `.java` 文件；`src/main/java/icu/windea/pls/` 目录下不存在手写 Java 源码。
- 四门语言包遵循基础语言层与 `icu.windea.pls.lang` 解耦约束，不直接承载高层配置匹配、语义索引、补全与引用解析逻辑；报告仅将 Stub 定义与跨包测试对本模块产生的间接覆盖作为引用事实记录，不越界审计 `lang` 子系统本身。
- `lang`、`core`、`test/issues` 中的部分集成测试（如 `PsiServiceTest`、`SuppressionServiceTest`、`EditorServiceTest`、`Paradox*FileManipulationServiceTest`、`Paradox*IndexTest`、`QuoteOrUnquoteLiteralIntentionsTest`、`PutMembersIntentionsTest`、`Issue390Test`、`Issue412Test`、`Issue418Test`）间接使用了四门语言的词法解析、PSI 节点、颜色键、Stub 索引与编辑能力，后文分语言盘点中已区分“直接覆盖”与“跨包间接覆盖”。

### 1.2 总体统计与测试形态分布

#### 生产文件与生成边界统计

| 语言包 | 生产目录总文件数 | `.kt` 文件数 | `.bnf` / `.flex` | `src/main/gen` `.java` | 直接测试类数 | 活跃 `@Test` 数 | `testData` 文件数 |
|---|---:|---:|---|---:|---:|---:|---:|
| `cwt` | 82 | 80 | `1 + 1` | 32 | 9 | 119 | 86 |
| `script` | 110 | 107 | `1 + 2` | 67 | 11 | 157（另 2 个注释掉） | 115 |
| `localisation` | 90 | 87 | `1 + 2` | 73 | 11 | 134 | 67 |
| `csv` | 56 | 54 | `1 + 1` | 10 | 6 | 32 | 25 |
| **合计** | **338** | **328** | **`4 + 6 = 10`** | **182** | **37** | **442（另 2 个注释掉）** | **293** |

#### 测试形态分布（37 个直接测试类）

| 测试形态 | 基类 / 机制 | 测试类数 | `@Test` 数 | 占比 | 覆盖对象分布 |
|---|---|---:|---:|---:|---|
| 纯单元测试 | 无平台夹具（JUnit4） | 8 | 53 | 12.0% | `QuotePattern`（4 类 27 用例）、`TextBuilder`（2 类 18 用例）、`EscapePattern`（7 用例）、`ParadoxScriptSpellcheckerStrategyTest`（1 用例） |
| 平台解析快照测试 | `ParsingTestCase` | 4 | 115 | 26.0% | 四门语言的 `.flex` / `.bnf` / `*ParserDefinition` / `*ParserUtil` |
| 平台 Unwrap 测试 | `UnwrapTestCase` | 4 | 72 | 16.3% | 四门语言 `codeInsight.unwrap` 动作与选项列表 |
| 平台编辑器与服务集成测试 | `BasePlatformTestCase` | 21 | 202 | 45.7% | 格式化（3 类 117 用例）、语法注释器（4 类 32 用例）、`SurroundWith`（2 类 17 用例）、折叠（4 类 10 用例）、注释切换（4 类 9 用例）、`PsiService`（3 类 6 用例）、`PropertyValueElementType`（11 用例） |
| 外部或 `Assume` 受限测试 | `ChronicleAssume` | 0 | 0 | 0.0% | 目标包内无受环境/AI 门控跳过的直接测试 |
| **合计** | — | **37** | **442** | **100.0%** | — |

从生产文件可测性与投入价值角度，328 个 `.kt` 生产文件可分为以下四类：

- **可重测但当前高覆盖（约 19%）**：词法/语法定义、`*ParserDefinition`、`*ParserUtil`、`*FormattingModelBuilder`/`*FormattingBlock`、`*FoldingBuilder`、`*SyntaxAnnotator`、`*SurroundDescriptor`/`*Surrounder`、`*UnwrapDescriptor`/`*Unwrapper`、`*Commenter`、`*QuotePattern`、`*TextBuilder`、`*EscapePattern`、`*PsiService`、`ParadoxLocalisationPropertyValueElementType`。
- **高价值未覆盖/弱覆盖（约 44%）**：四门语言的 `ElementFactory`、`ElementManipulationService`、`ElementManipulators`、`ElementDescriptionService`/`Provider`、`ElementPresentationService`/`Provider`、`PsiExtensions`、`WordSelection`（及 `cwt.editor.worldSelection`）全系列、`Mover`、`QuoteHandler`、`EnterHandler`、`BraceMatcher`、`LocalisationSmartEnterProcessor`、`DeclarationRangeHandler`、`ImplementationTextSelectioner`、`ParadoxCsvHighlightingAnnotator`、`HighlightUsagesHandlerFactory`、各 PSI 接口业务方法及 `PsiImplUtil`、Stub 类、未直接测试的 `SpellcheckerStrategy` 分支、`LightTreeUtil`。
- **平台薄包装与高 UI 胶水（约 12%，不建议投入单测）**：`*CodeStylePanel`、`*ColorSettingsPage`、`*BreadcrumbsInfoProvider`、`*NavigationBarModelExtension`、`*StructureViewFactory`、`*SyntaxHighlighterFactory`、`*TemplateContextType`、`CwtSmartEnterProcessor`（空实现占位类）。
- **纯接口契约、常量与标记载体（约 25%，无需独立单测）**：`*FileType`、`*Language`、`*ElementType`、`*TokenType`、`*TokenSets`、纯接口标记型 PSI 契约（如 `Member`、`Statement`、`Argument`、`Parameter` 等无默认行为接口或仅在生成实现中被组合）。

### 1.3 四门语言覆盖特征与静态审计速览

#### 四门语言关键能力覆盖对比

| 能力域 | `cwt` | `script` | `localisation` | `csv` |
|---|---|---|---|---|
| 词法与语法快照（`ParsingTestCase`） | 32 用例（缺 `####` 等） | 41 用例（缺部分边界恢复） | 31 用例（缺 `tag_sensitive_text` 等） | 11 用例（缺 `\"` 转义与 `PsiErrorElement`） |
| 格式化与代码风格（`FormatterTest`） | 45 用例（高） | 50 用例（高） | 22 用例（高） | 模块无 Formatter 实现（仅 CodeStyle 配置） |
| 语法注释器（`SyntaxAnnotatorTest`） | 6 用例（仅引号检查） | 10 + 2 注释掉（引号/运算符/内联数学） | 10 用例（引号/相邻图标） | 6 用例（仅引号检查） |
| 折叠（`FoldingBuilderTest`） | 3 用例 | 3 用例 | 2 用例（缺概念命令带文本分支回归） | 2 用例 |
| 包围（`SurroundersTest`） | 7 用例 | 10 用例 | 未测试 `SurroundWith`（模块无此能力） | 模块无此能力 |
| 解包与删除（`UnwrappersTest`） | 13 用例 | 26 用例 | 29 用例 | 4 用例（夹具缺陷与实现 bug 未暴露） |
| 行/块注释（`CommenterTest`） | 3 用例（缺 `##`/`###` 操作） | 2 用例 | 2 用例 | 2 用例 |
| `PsiService` / `PropertyValueElementType` | 3 用例 | 2 用例 | 1 + 11 用例 | 0 用例 |
| `QuoteHandler`/`EnterHandler`/`Mover`/`WordSelection`/`BraceMatcher`/`SmartEnter` | 0 用例 | 0 用例 | 0 用例 | 0 用例 |
| `ElementFactory`/`ElementManipulationService`/`PsiImplUtil` | 仅意图测试极少间接路径 | 仅意图测试极少间接路径 | 0 直接覆盖 | 0 直接覆盖 |
| `StructureView` / `ElementPresentation` / `ElementDescription` | 0 用例 | 0 用例 | 0 用例 | 0 用例 |
| `SpellcheckerStrategy` / `TextBuilder` / `QuotePattern` / `EscapePattern` | `QuotePattern` 7 用例 | `Spellchecker` 1 + `Quote` 7 + `TextBuilder` 5 | `Escape` 7 + `Quote` 6 + `TextBuilder` 13 | `QuotePattern` 7 用例 |

#### 只读审计发现的 9 处潜在生产代码缺陷（未被任何现有测试拦截）

1. `src/main/kotlin/icu/windea/pls/csv/psi/ParadoxCsvElementFactory.kt` 第 68–73 行：`createColumn(project, value)` 结尾递归调用自身 `createColumn(project, text)` 而非 `createColumnFromText(project, text)`，调用必将触发 `StackOverflowError`。
2. `src/main/kotlin/icu/windea/pls/csv/codeInsight/unwrap/ParadoxCsvRowRemover.kt` 第 26–38 行：`removeLineEnd` 中 `context.delete(element)` 与 `element.replace(...)` 误操作了行节点 `element` 而非换行空白 `nextElement`。
3. `src/main/kotlin/icu/windea/pls/cwt/codeInsight/CwtImplementationTextSelectioner.kt` 第 22–25 行：`getTextEndOffset` 对 `CwtPropertyKey` 分支误调用 `getTextStartOffset(element.parent)` 而非 `getTextEndOffset(element.parent)`。
4. `src/main/kotlin/icu/windea/pls/script/codeInsight/ParadoxScriptImplementationTextSelectioner.kt` 第 22–25 行：`getTextEndOffset` 对 `ParadoxScriptPropertyKey` 存在同款 `getTextStartOffset(element.parent)` 误调用。
5. `src/main/kotlin/icu/windea/pls/script/psi/ParadoxScriptElementFactory.kt` 第 52–57 行与第 152–156 行：`createScriptedVariableValueFromText` 返回类型与查找目标为 `ParadoxScriptScriptedVariableName` 而非变量值；`createProperty` 模板字符串 `"$${key...}"` 多拼接了一个字面量 `$`。
6. `src/main/kotlin/icu/windea/pls/localisation/psi/ParadoxLocalisationPsiService.kt` 第 46–50 行：第 48 行取 `nextElement.elementType` 而非 `nextNextElement.elementType`，导致 `nextNextElement` 类型判断失效。
7. `src/main/kotlin/icu/windea/pls/localisation/psi/impl/ParadoxLocalisationPsiImplUtil.kt` 第 446–455 行：概念命令折叠占位符在 `withText`（`element.conceptString != null`）分支调用了 `localisationConceptCommandFolder`、无文本分支调用了 `localisationConceptCommandFolderWithText`，与 `ParadoxLocalisationFoldingBuilder` 第 32–34 行的条件恰好相反。
8. `src/main/kotlin/icu/windea/pls/localisation/psi/stubs/ParadoxLocalisationLocaleStub.kt` 第 25–27 行：`Impl.toString()` 硬编码输出 `"ParadoxLocalisationPropertyListStub(...)"` 而非 `ParadoxLocalisationLocaleStub`。
9. `src/main/kotlin/icu/windea/pls/script/psi/impl/ParadoxScriptPsiImplUtil.kt` 第 812–814 行与 `ParadoxScriptTokenSets.kt` 第 33–34 行：`ParadoxScriptConditionalExpression.getPresentableText` 检查 `NOT_EQUAL_SIGN` 而非语法中实际存在的 `NOT_SIGN`，导致取反条件表达 `[[!PARAM] ...]` 丢失 `!`；`ParadoxScriptTokenSets.SEPARATORS` 与 `PROPERTY_SEPARATORS` 中 `SAFE_ASSIGN_SIGN` 均重复出现两次。

---

## 2. 分语言逐文件与逐子包覆盖度分析

### 2.1 CWT（`cwt`）

#### 子包与关键文件覆盖矩阵

| 子包 | 文件数 | 已覆盖文件与行为 | 主要缺口与隐患 | 推荐测试形态 |
|---|---:|---|---|---|
| 根包（`FileType`, `Language`, `ParserDefinition`, `Cwt.bnf`, `Cwt.flex`） | 5（3 `.kt` + 2 文法） | `CwtParserDefinition` 与词法/语法主干由 `CwtParsingTest`（32 用例）及 `CwtFormatterTest` 覆盖；部分附加注释逻辑由 `core/PsiServiceTest` 与 `SuppressionServiceTest` 间接覆盖 | `####` Markdown 文档注释未进入 `CwtParsingTest`；`CwtFileType`/`CwtLanguage` 属载体无需独立单测 | 扩展 `ParsingTestCase` 快照 |
| `lexer/` | 4 | `CwtLexer`、`CwtLexerFactory`、`CwtHighlightingLexer` 随解析与高亮间接触发；`CwtStringLiteralLexer` 被直接关联词法层使用 | 未对 `CwtStringLiteralLexer` 单独验证转义片段偏移划分与非引号字符串边界 | 纯单元 / `LexerTestCase` |
| `parser/` | 1 | `CwtParserUtil`（外部规则、恢复逻辑）通过 `CwtParsingTest` 覆盖常规场景与 `error_unclosed_*` / `error_missing_*` | 选项注释嵌套未闭合与深层错误恢复边界仅 1 个 EOF 快照（`option_comment_nested_eof`） | 扩展 `ParsingTestCase` 快照 |
| `psi/` 与 `psi/impl/` | 27 | `CwtPsiService` 的 `getOwnedDocComments`、`getDocCommentText`、`findStartElementToExtract`、`findEndElementToExtract` 由 `CwtPsiServiceTest`（3 用例）直接覆盖；`CwtProperty`/`CwtBlock` 在 `core/PsiServiceTest`、`EditorServiceTest`、`lang/intentions/cwt` 被间接使用 | `CwtElementFactory`、`CwtElementManipulationService`、`CwtElementManipulators`、`CwtPropertyPointer`、`CwtElementDescriptionService/Provider`、`CwtElementPresentationService/Provider`、`CwtPsiImplUtil`（如 `getName`/`setName`/`getValue`/`setValue`/`getIcon`/`presentation`）几乎全零直接测试；`CwtPsiService.toOption` / 扩展成员 `CwtPsiExtensions` 缺独立断言 | `BasePlatformTestCase`（PSI 修改、Presentation、Description） |
| `formatter/` | 5 | `CwtFormattingModelBuilder`、`CwtFormattingBlock`、`CwtCodeStyleSettings` 由 `CwtFormatterTest`（45 用例）深度覆盖 | `CwtCodeStylePanel` 与 `CwtCodeStyleSettingsProvider` 属于 Swing UI/设置面板注册胶水，不建议单测 | 维持现有 `CwtFormatterTest` |
| `folding/` | 1 | `CwtFoldingBuilder` 由 `CwtFoldingBuilderTest`（3 用例）覆盖 | 缺乏单行块、注释/文档注释/选项注释折叠开关（`ChronicleSettings`）及空块边缘校验 | 扩展 `BasePlatformTestCase` |
| `editor/` 与 `editor/worldSelection/` | 10 | `CwtCommenter` 由 `CwtCommenterTest`（3 用例）覆盖基本注释前缀与行注释切换 | `CwtEnterHandler`、`CwtMover`、`CwtQuoteHandler` 及 `editor/worldSelection/` 下 5 个类（注意包名拼写为 `worldSelection` 而非 `wordSelection`）为 `0` 覆盖；`CwtCommenterTest` 未测试 `##` 选项注释与 `###` 文档注释切换行为；`CwtSmartEnterProcessor` 为空类无需投入 | `BasePlatformTestCase`（动作/选词/回车/移动回归） |
| `codeInsight/` 及其子包 | 14 | `CwtSyntaxAnnotator`（6 用例）、`CwtSurroundDescriptor`/`CwtPropertySurrounder`/`CwtBlockSurrounder`（7 用例）、`CwtUnwrapDescriptor`/`CwtPropertyRemover`/`CwtValueRemover`/`CwtPropertyUnwrapper`/`CwtBlockUnwrapper`（13 用例）均已覆盖 | `CwtImplementationTextSelectioner` 为 `0` 覆盖且 `getTextEndOffset` 存在调用 `getTextStartOffset` 的缺陷；`CwtBraceMatcher` 为 `0` 覆盖；`CwtSyntaxAnnotator` 的属性/选项非法分隔符或除引号外错误节点几乎未测试；`CwtTemplateContextType` 属薄模板上下文不建议单测 | `BasePlatformTestCase` |
| `highlighting/` | 5 | `CwtSyntaxHighlighter` 与 `CwtHighlighterColors` 仅在编辑器打开时平台调用，无直接断言 | `CwtSyntaxHighlighter` token-to-key 映射（含 `OPTION_COMMENT_START`、`!=`、`==`）缺轻量单测；`CwtColorSettingsPage`/`CwtSyntaxHighlighterFactory`/`CwtHighlighterColorSets` 属视觉常量与 UI 胶水 | 可选轻量单测 `CwtSyntaxHighlighter` |
| `structureView/` | 6 | 全部 `0` 覆盖（`CwtStructureViewModel`、`CwtFileTreeElement`、`CwtPropertyTreeElement`、`CwtValueTreeElement` 等） | `StructureView` 排序器、过滤器、节点展示文本与层级未测试；`CwtStructureViewFactory` 属工厂胶水不建议单测 | `BasePlatformTestCase`（`myFixture.testStructureView`） |
| `breadcrumbs/`、`navigationToolbar/`、`spellchecker/`、`text/` | 4 | `CwtQuotePattern` 由 `CwtQuotePatternTest`（7 用例）覆盖 | `CwtSpellcheckerStrategy` 为 `0` 覆盖（字符串/注释/键/值分词器）；`CwtBreadCrumbsInfoProvider`、`CwtNavigationBarModelExtension` 属薄平台导航适配不建议单独单测 | `CwtSpellcheckerStrategy` 可补轻量测试 |

#### CWT 语法快照盲区与编辑器边界

- **语法快照盲区**：`Cwt.flex` 与 `CwtPsiService` 明确支持 `####` Markdown 文档注释识别，但 `src/test/testData/cwt/syntax/**` 全量检索 `####` 为 `0` 命中，仅 `edge_one_doc_comment.test.cwt` 测试了 `###`；此外缺少多行复杂转义字符串闭合异常恢复、选项注释内含深层嵌套 `{ ... }` 与属性混排的恢复用例。
- **PSI 与编辑器缺口**：`CwtImplementationTextSelectioner` 存在 `getTextEndOffset` 误写 bug；`CwtElementFactory`、`CwtElementManipulationService` 缺直接修改/重命名测试；`CwtBraceMatcher`、`CwtQuoteHandler`、`CwtEnterHandler`、`CwtMover` 与 `worldSelection` 在真实缩进和注释块内的行为未覆盖。

---

### 2.2 Paradox Script（`script`）

#### 子包与关键文件覆盖矩阵

| 子包 | 文件数 | 已覆盖文件与行为 | 主要缺口与隐患 | 推荐测试形态 |
|---|---:|---|---|---|
| 根包（`FileType`, `Language`, `ParserDefinition`, `*.bnf`, `*.flex`） | 6（3 `.kt` + 3 文法） | `ParadoxScriptParsingTest`（41 用例）覆盖主脚本与内联数学语法、分离符、参数插值、颜色、条件化块与多种错误恢复；`ParadoxScriptFileType` 在 Mock 配置测试中作为文件类型夹具使用 | 内联数学中的部分错误恢复组合、极端负号一元表达式优先级及文件末尾悬空 `[` / `@[` 组合快照不足 | 扩展 `ParsingTestCase` 快照 |
| `lexer/` | 6 | `ParadoxScriptLexer`、`ParadoxScriptInlineMathLexer`、`ParadoxScriptLayeredLexer`、`ParadoxScriptLexerFactory`、`ParadoxScriptHighlightingLexer` 通过解析和高亮测试间接触发 | 仅 `ParadoxScriptStringLiteralLexer` 需注意边界：`ParadoxScriptLexerFactory.registerLiteralLexer` 实际注册的是 `CwtStringLiteralLexer` 而非 `ParadoxScriptStringLiteralLexer`，后者是否冗余或遗漏未有任何测试覆盖 | 纯单元 / `LexerTestCase` |
| `parser/` | 1 | `ParadoxScriptParserUtil` 由 `ParadoxScriptParsingTest` 覆盖基础外联规则与恢复 | 复杂参数插值边界恢复覆盖依赖少样本，缺专门错误矩阵 | 扩展 `ParsingTestCase` 快照 |
| `psi/`、`psi/impl/`、`psi/stubs/` | 41 | `ParadoxScriptPsiService` 由 `ParadoxScriptPsiServiceTest`（2 用例，覆盖 block/conditionalBlock 提取起止元素）及 `lang/ParadoxPsiServiceTest`、`lang/manipulation` 间接使用；3 个 Stub 类通过 `ParadoxDefineIndexTest`、`ParadoxInlineScriptIndexTest`、`ParadoxScriptedVariableIndexTest` 间接走查索引存取；`ParadoxScriptFile`/`ParadoxScriptProperty` 在跨包意图与渲染测试中广泛使用 | `ParadoxScriptElementFactory` 存在 **2 处明显缺陷**（`createScriptedVariableValueFromText` 误返 `ParadoxScriptScriptedVariableName`、`createProperty` 多拼接一个 `$`）；`ParadoxScriptTokenSets` 中 `SAFE_ASSIGN_SIGN` 重复出现；`ParadoxScriptPsiImplUtil` 中 `ParadoxScriptConditionalExpression.getPresentableText` 检查 `NOT_EQUAL_SIGN` 而非 `NOT_SIGN`；`ParadoxScriptLightTreeUtil`、`ParadoxScriptExpressionLiteralTextEscaper`、`ParadoxScriptElementManipulationService`、`ElementManipulators`、`ElementDescriptionService/Provider`、`ElementPresentationService/Provider`、`ParadoxScriptPsiExtensions` 均为 `0` 直接测试；`Stub.toString()` / `getParentByStub` 等直接断言缺失 | `BasePlatformTestCase` + 纯单测 |
| `formatter/` | 5 | `ParadoxScriptFormattingModelBuilder`、`ParadoxScriptFormattingBlock`、`ParadoxScriptCodeStyleSettings` 由 `ParadoxScriptFormatterTest`（50 用例）详尽覆盖 | `ParadoxScriptCodeStylePanel` / `ParadoxScriptCodeStyleSettingsProvider` 属 UI/配置注册胶水，不建议单测 | 维持现有 `ParadoxScriptFormatterTest` |
| `folding/` | 1 | `ParadoxScriptFoldingBuilder` 由 `ParadoxScriptFoldingBuilderTest`（3 用例）覆盖 | 参数、条件化块、内联条件化块与多行脚本变量折叠细节缺专项用例；缺少 `ChronicleSettings` 折叠配置项开关断言 | 扩展 `BasePlatformTestCase` |
| `editor/` 与 `editor/wordSelection/` | 11 | `ParadoxScriptCommenter` 由 `ParadoxScriptCommenterTest`（2 用例）覆盖 | `ParadoxScriptEnterHandler`、`ParadoxScriptMover`、`ParadoxScriptQuoteHandler` 及 `wordSelection/` 下 7 个类（覆盖块、条件化块、内联条件化块、内联数学、脚本变量、引号感知与过滤器）均为 `0` 覆盖 | `BasePlatformTestCase` |
| `codeInsight/` 及其子包 | 20 | `ParadoxScriptSyntaxAnnotator`（10 用例）、`SurroundWith`（10 用例）、`Unwrap`（26 用例）覆盖度较高 | `ParadoxScriptSyntaxAnnotatorTest` 中存在 **2 个被注释掉的 `@Test`**（`testMissingQuotes_closing_errors` 与 `_fixes`）；`ParadoxScriptImplementationTextSelectioner` 为 `0` 覆盖且 `getTextEndOffset` 存在 `getTextStartOffset` 误调 bug；`ParadoxScriptBraceMatcher` 为 `0` 覆盖（`{}`, `@[ ]`, `[[ ]` 配对与结构上下文匹配未验证）；`ParadoxScriptTemplateContextType` 为薄上下文无需单测 | `BasePlatformTestCase` |
| `highlighting/` | 5 | `ParadoxScriptHighlighterColors` 被 `Issue390Test`、`Issue412Test`、`SnippetMatchTest` 引用校验语义高亮结果 | `ParadoxScriptSyntaxHighlighter` 未独立验证内联数学符号、颜色关键字与转义引号高亮；其余 4 个类为色板与 UI 胶水 | 可选轻量单测 `ParadoxScriptSyntaxHighlighter` |
| `structureView/` | 9 | 全部 `0` 覆盖（`StructureViewModel`、6 类 `TreeElement`、`StructureViewElement` 排序与分组逻辑） | 脚本变量节点、条件化块子节点展开、带参数名节点的 StructureView 文本与图标完全未测试 | `BasePlatformTestCase`（`myFixture.testStructureView`） |
| `breadcrumbs/`、`navigationToolbar/`、`spellchecker/`、`text/` | 5 | `ParadoxScriptSpellcheckerStrategyTest`（1 用例）、`ParadoxScriptQuotePatternTest`（7 用例）、`ParadoxScriptTextBuilderTest`（5 用例）已覆盖核心规则 | `ParadoxScriptSpellcheckerStrategyTest` 仅通过反射检查 `argumentTokenizer` 配置，未验证对 `PROPERTY_KEY`、`STRING`、`COMMENT`、`SCRIPTED_VARIABLE_NAME` 等 PSI 元素返回的实际 `Tokenizer`；`ParadoxScriptTextBuilder` 对部分边界（如带参数脚本变量嵌套拼接）缺专项测试；`Breadcrumbs`/`NavigationBar` 不建议单测 | `BasePlatformTestCase`（补 `SpellcheckerStrategy` 分词路由） |

#### Paradox Script 语法快照盲区与编辑器边界

- **语法快照盲区**：`ParadoxScript.flex` / `ParadoxScript.InlineMath.flex` 支持 `@\[ ... ]`、`@[ ... ]`、`|...|` 绝对值分组与一元运算符，其中 `@\[` 与 `|...|` 已在 `construct_inline_maths.test.txt` 出现，但文件/嵌套边界中“未闭合 `@[` / `[[` 后的紧邻块恢复”、“`rgb`/`hsv`/`hsv360` 混合浮点/缺参/大小写边界”、“`scripted_variable_reference` 嵌于属性键与内联数学混合场景中的 `BAD_CHARACTER`”在现有 41 份快照中仍为空白（`script/syntax/**` 全文检索 `BAD_CHARACTER` 与 `LAB_SIGN` 均为 `0` 命中，仅匹配 `LABS_SIGN`）。
- **PSI 与编辑器缺口**：`ParadoxScriptElementFactory` 两个工厂方法存在直接功能 bug；`ParadoxScriptConditionalExpression.getPresentableText` 漏掉 `!`；`wordSelection` 7 个类、`ParadoxScriptBraceMatcher`、`ParadoxScriptMover`（尤其在条件化块内部上下移动属性）与 `ParadoxScriptEnterHandler` 完全未测试。

---

### 2.3 Paradox Localisation（`localisation`）

#### 子包与关键文件覆盖矩阵

| 子包 | 文件数 | 已覆盖文件与行为 | 主要缺口与隐患 | 推荐测试形态 |
|---|---:|---|---|---|
| 根包（`FileType`, `Language`, `ParserDefinition`, `*.bnf`, `*.flex`） | 6（3 `.kt` + 3 文法） | `ParadoxLocalisationParsingTest`（31 用例）系统覆盖了 locale header、属性行（带/不带编号）、Stellaris/Vic3 图标与文本格式、命令与概念命令、参数、悬空/回退标记与基础不完整属性行；`ParadoxLocalisationPropertyValueElementTypeTest`（11 用例）专门测试 `PROPERTY_VALUE_TOKEN` 惰性重解析与层级结构 | `tag_sensitive_text`（`TAG_SENSITIVE_TEXT_PREFIX` 在 `localisation/syntax/**` 检索为 `0` 命中）及部分跨行引号断行错误场景缺快照 | 扩展 `ParsingTestCase` 快照 |
| `lexer/` | 6 | `ParadoxLocalisationLexer`、`TextLexer`、`LayeredLexer`、`TextLiteralLexer`、`LexerFactory`、`HighlightingLexer` 随解析、ElementType 重解析与 Issue418 间接覆盖 | `ParadoxLocalisationTextLiteralLexer` 与各独立词法状态切换未有独立轻量词法测试 | 纯单元 / `LexerTestCase` |
| `parser/` | 1 | `ParadoxLocalisationParserUtil` 由 `ParadoxLocalisationParsingTest` 覆盖 | 复杂混合富文本内嵌命令参数错误恢复缺专项快照 | 扩展 `ParsingTestCase` 快照 |
| `psi/`、`psi/impl/`、`psi/stubs/` | 31 | `ParadoxLocalisationPropertyValueElementType`（11 用例）、`ParadoxLocalisationPsiService`（1 用例，提取文本范围）；`ParadoxLocalisationIndexTest` 与 `lang/manipulation` / `ai/` 间接覆盖属性遍历与索引查询；`ParadoxLocalisationPsiImplUtil` 的 `getIcon` / `getName` 部分被动触发 | 审计发现 **3 处直接缺陷**：`ParadoxLocalisationPsiService` 第 48 行 `nextElement.elementType` 误检、概念命令占位符 `withText` 条件反置、`ParadoxLocalisationLocaleStub.Impl.toString()` 错打为 `PropertyListStub`；`ParadoxLocalisationLightTreeUtil`、`ParadoxLocalisationElementFactory`、`ElementManipulationService`、`Manipulators`、`ElementDescription`、`ElementPresentation`、`RichTextContainer`/`TextColorAwareElement` 全为 `0` 直接测试；`ParadoxLocalisationPropertyValueElementTypeTest` 也未包含含转义引号的丰富文本格式嵌套验证 | `BasePlatformTestCase` + 纯单测 |
| `formatter/` | 5 | `ParadoxLocalisationFormattingModelBuilder`、`FormattingBlock`、`CodeStyleSettings` 由 `ParadoxLocalisationFormatterTest`（22 用例）覆盖 | `CodeStylePanel` / `CodeStyleSettingsProvider` 属 UI/配置胶水，不建议单测 | 维持现有 `ParadoxLocalisationFormatterTest` |
| `folding/` | 1 | `ParadoxLocalisationFoldingBuilder` 由 `ParadoxLocalisationFoldingBuilderTest`（2 用例）覆盖 | **未测试概念命令与本地化条目文本折叠**：未校验 `['concept', text]` 占位文本，导致 `PsiImplUtil` 中与之逻辑相反的代码长期未暴露 | 扩展 `BasePlatformTestCase` |
| `editor/` 与 `editor/wordSelection/` | 6 | `ParadoxLocalisationCommenter` 由 `ParadoxLocalisationCommenterTest`（2 用例）覆盖 | **`ParadoxLocalisationSmartEnterProcessor`（唯一带真实 `AfterLocalisationKeyFixer` 逻辑的 SmartEnter 处理器）为 `0` 覆盖**；`Mover`、`QuoteHandler` 及 2 个 `wordSelection` 处理器（富文本选词、`PropertyValue` 内部选词）均为 `0` 覆盖 | `BasePlatformTestCase` |
| `codeInsight/` 及其子包 | 17 | `ParadoxLocalisationSyntaxAnnotator`（10 用例，覆盖引号缺失与相邻图标提示）与 10 个 `Unwrap`/`Remover` 实现（`ParadoxLocalisationUnwrappersTest` 29 用例）覆盖充分 | `ParadoxLocalisationBraceMatcher`（`[]`/`§!`/`##`/`$$`/`££` 等多种定界符配对）、`ParadoxLocalisationDeclarationRangeHandler`、`ParadoxLocalisationImplementationTextSelectioner` 为 `0` 覆盖；`TemplateContextType` 不建议单测 | `BasePlatformTestCase` |
| `highlighting/` | 5 | `ParadoxLocalisationHighlighterColors` 被 `Issue418Test` 间接测试语义高亮与颜色键 | `ParadoxLocalisationSyntaxHighlighter` 直接 token 映射未独立测试；其余 3 个颜色页/工厂/集合为 UI 与常量载体 | 可选轻量单测 `SyntaxHighlighter` |
| `structureView/` | 6 | 全部 `0` 覆盖 | Locale 分组节点（`PropertyList`）与本地化属性节点树展开与展示文本未测试 | `BasePlatformTestCase` |
| `breadcrumbs/`、`navigationToolbar/`、`spellchecker/`、`text/` | 6 | `ParadoxLocalisationEscapePatternTest`（7 用例）、`ParadoxLocalisationQuotePatternTest`（6 用例）、`ParadoxLocalisationTextBuilderTest`（13 用例）均已覆盖 | `ParadoxLocalisationSpellcheckerStrategy`（区分键、富文本纯字面文本与命令/概念命令忽略范围）为 `0` 覆盖；`Breadcrumbs`/`NavigationBar` 不建议单测 | `BasePlatformTestCase`（补 `SpellcheckerStrategy`） |

#### Paradox Localisation 语法快照盲区与编辑器边界

- **语法快照盲区**：`ParadoxLocalisation.bnf` 中定义的 `tag_sensitive_text`（`TAG_SENSITIVE_TEXT_PREFIX`）在全量 `localisation/syntax/**` 快照中呈现 `0` 命中，而其余标签变体 `STRING_VARIANT_PREFIX`、`TAG_PART_PREFIX`、`CONTEXT_TAG_PART_PREFIX` 仅见于少数示例；此外，`TEXT_FORMAT` 内嵌套 `COLORFUL_TEXT` 与 `CONCEPT_COMMAND` 跨多级组合时，对应 `PropertyValue` 重解析树快照仍较单一。
- **PSI 与编辑器缺口**：`ParadoxLocalisationSmartEnterProcessor` 是四门语言中唯一实现非空自动补全/修剪的 SmartEnter 组件，直接缺测；概念命令折叠逻辑与 `ParadoxLocalisationFoldingBuilder` 存在方向相反的双重实现差异未测；`ParadoxLocalisationBraceMatcher` 多对富文本定界符匹配缺失校验。

---

### 2.4 Paradox CSV（`csv`）

#### 子包与关键文件覆盖矩阵

| 子包 | 文件数 | 已覆盖文件与行为 | 主要缺口与隐患 | 推荐测试形态 |
|---|---:|---|---|---|
| 根包（`FileType`, `Language`, `ParserDefinition`, `*.bnf`, `*.flex`） | 5（3 `.kt` + 2 文法） | `ParadoxCsvParsingTest`（11 用例）覆盖表头、多行数据、CRLF/LF、空列、尾部逗号/分号、纯注释文件与未闭合引号恢复；渲染与行走能力由 `ParadoxCsvFileManipulationServiceTest`、`ParadoxCsvTextPlainRendererTest`、`ParadoxCsvTextAnnotatedRendererTest` 间接使用 | `csv/syntax/**` 下 **未出现任何 `PsiErrorElement` 或 `BAD_CHARACTER` 快照**；`quoted.test.csv` 未包含带转义引号 `\"` 的列文本用例 | 扩展 `ParsingTestCase` 快照 |
| `lexer/` | 4 | `ParadoxCsvLexer`、`HighlightingLexer`、`LexerFactory`、`StringLiteralLexer` 随解析器运行 | `ParadoxCsvStringLiteralLexer` 对引文列内 `\n`/`\"` 转义区间分割无单独测试 | 纯单元 / `LexerTestCase` |
| `parser/` | 1 | `ParadoxCsvParserUtil` 随 `ParadoxCsvParsingTest` 间接触发 | 缺少明显异常列分割与畸形分隔恢复校验 | 扩展 `ParsingTestCase` |
| `psi/`、`psi/impl/` | 16 | `ParadoxCsvFile`/`Row`/`Header`/`Column` 由解析测试、`lang/manipulation` 与 `QuoteOrUnquoteLiteralIntentionsTest` 间接覆盖 | **`ParadoxCsvElementFactory.createColumn` 存在无限递归 `StackOverflowError` 缺陷**；`ParadoxCsvElementManipulationService`、`ElementManipulators`、`ElementDescriptionService/Provider`、`ElementPresentationService/Provider`、`ParadoxCsvPsiService`、`ParadoxCsvPsiImplUtil` 均为 `0` 直接覆盖 | `BasePlatformTestCase` + 纯单测 |
| `formatter/` | 3 | 未配置单元测试 | CSV 模块仅提供 `CodeStyleSettings`/`Provider`/`Panel`（用于空行与注释符配置），**未实现 `FormattingBlock` 与 `FormattingModelBuilder`**；`Panel` 属 UI 胶水不建议单测 | 无需 Formatter 测试 |
| `folding/` | 1 | `ParadoxCsvFoldingBuilder` 由 `ParadoxCsvFoldingBuilderTest`（2 用例）覆盖 | 数据行数超过阈值或混合注释行分段折叠的边缘逻辑未覆盖 | 可选小幅补充 |
| `editor/` 与 `editor/wordSelection/` | 3 | `ParadoxCsvCommenter` 由 `ParadoxCsvCommenterTest`（2 用例）覆盖 | `ParadoxCsvQuoteHandler`（输入双引号补全与覆盖跨过引号）与 `ParadoxCsvColumnWordSelectionHandler` 为 `0` 覆盖（模块无 `Mover` 与 `SmartEnterProcessor`） | `BasePlatformTestCase` |
| `codeInsight/` 及其子包 | 6 | `ParadoxCsvSyntaxAnnotator`（6 用例）覆盖引号缺失与修复；`ParadoxCsvUnwrappersTest`（4 用例）尝试测试 `ParadoxCsvRowRemover` | **`ParadoxCsvRowRemover.removeLineEnd` 存在 `element` 与 `nextElement` 混用 bug，且现有测试用 `UnwrapTestCase` 未能暴露**；`ParadoxCsvHighlightUsagesHandlerFactory`（同列高亮）、`ParadoxCsvDeclarationRangeHandler` 均为 `0` 覆盖（模块无 `BraceMatcher` 与 `ImplementationTextSelectioner`） | `BasePlatformTestCase`（重点补回归与高亮用法） |
| `highlighting/` | 6 | 全 `0` 直接测试 | **`ParadoxCsvHighlightingAnnotator`**（基于列索引按轮换颜色高亮各列）为 `0` 覆盖，与其余三门语言相比是 CSV 独有基础设施级高亮 annotator；其余 5 类为颜色键/工厂/设置页 | `BasePlatformTestCase`（高亮测试 DSL 验证多列颜色轮换） |
| `structureView/` | 7 | 全 `0` 覆盖（`File`/`Header`/`Row`/`Column` 四层树节点与 `Model`） | 表头节点、各行节点摘要及列单元格展示逻辑未覆盖 | `BasePlatformTestCase`（`myFixture.testStructureView`） |
| `breadcrumbs/`、`navigationToolbar/`、`spellchecker/`、`text/` | 4 | `ParadoxCsvQuotePatternTest`（7 用例）覆盖引号判定与转义增删 | `ParadoxCsvSpellcheckerStrategy` 为 `0` 覆盖；`Breadcrumbs`/`NavigationBar` 不建议单测 | `BasePlatformTestCase`（补 `SpellcheckerStrategy`） |

#### Paradox CSV 语法快照盲区与编辑器边界

- **语法快照盲区**：11 个语法快照中完全没有 `\"` 转义引号列、混合非标准分隔字符（`BAD_CHARACTER`）以及 `PsiErrorElement` 产生节点；`error_unclosed_quotes.test.csv` 仅验证了换行恢复本身。
- **PSI 与编辑动作缺口**：`ParadoxCsvElementFactory.createColumn` 致命递归、`ParadoxCsvRowRemover` 行尾移除错删目标行自身、`ParadoxCsvHighlightingAnnotator` 多列交替高亮、`ParadoxCsvHighlightUsagesHandlerFactory` 均处于无测或漏测状态。

---

### 2.5 明确不建议投入单测的载体与 UI 胶水清单

| 类别 | 代表文件（四门语言对照） | 跳过理由 |
|---|---|---|
| 语言与文件类型标记 | `*FileType`、`*Language` | 纯单例描述符与扩展名声明，已随所有 `ParsingTestCase` / `BasePlatformTestCase` 加载验证，独立单测收益为 `0`。 |
| 词法/语法静态令牌载体 | `*ElementType`、`*TokenType`、`*TokenSets`（不含行为逻辑的纯 `TokenSet` 声明）、`ParadoxScriptInlineMathElementType`、`ParadoxLocalisationElementTypeFactory`/`*ElementTypeFactory` | 静态标识注册与工厂构造在解析测试启动时即已生效，仅需注意排查类似 `SAFE_ASSIGN_SIGN` 重复声明的静态检查。 |
| 空白占位或纯委派编辑器注册点 | `CwtSmartEnterProcessor`（空类）、`*TemplateContextType`、`*SyntaxHighlighterFactory`、`*StructureViewFactory` | 无分支逻辑或仅为 IntelliJ Platform EP 一行委派构造器。 |
| Swing 设置面板与色板元数据 | `*CodeStylePanel`、`*CodeStyleSettingsProvider`、`*ColorSettingsPage`、`*HighlighterColors`、`*HighlighterColorSets` | 强依赖 Swing/颜色展示预览配置或纯静态属性常量，维护成本远高于测试收益，颜色键有效性已在 `Issue*Test` 中顺带保障。 |
| 极薄导航栏/面包屑适配 | `*BreadcrumbsInfoProvider`、`*NavigationBarModelExtension` | 10–30 行以内的纯 PSI 展示字符串透传适配器，若其底层 `ElementPresentation` 与 `PsiImplUtil` 获得测试保障，无需额外编写平台 UI 包装测试。 |

---

## 3. 既有测试结构规范审计

### 3.1 目标包既有测试类总表（37 类）

| 语言 | 测试类 | 基类与 `ChronicleTestScope` | `@Test` 数 | 形态 | `@see` 审计 | `// region` 分组 | 一对多评估 |
|---|---|---|---:|---|---|---|---|
| `cwt` | `CwtParsingTest` | `ParsingTestCase`（缺 `ChronicleTestScope`） | 32 | 平台 | 仅标 `*ParserDefinition` | 无 | 无（按快照 file 一对一） |
| `cwt` | `CwtSyntaxAnnotatorTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 6 | 平台 | `@see CwtSyntaxAnnotator` | 有（1 组） | **有**（1/6 含 4 `run` 块） |
| `cwt` | `CwtSurroundersTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 7 | 平台 | 完整（4 个目标） | 无 | 无 |
| `cwt` | `CwtUnwrappersTest` | `UnwrapTestCase`（缺 `ChronicleTestScope`） | 13 | 平台 | 完整（7 个目标） | 有（4 组） | **轻度**（3/13 混测选项+解包） |
| `cwt` | `CwtCommenterTest` | `BasePlatformTestCase`（缺 `ChronicleTestScope`） | 3 | 平台 | `@see CwtCommenter` | 无 | **有**（3/3，其中 2 项无需平台） |
| `cwt` | `CwtFoldingBuilderTest` | `BasePlatformTestCase`（缺 `ChronicleTestScope`） | 3 | 平台 | 仅标 `CwtFoldingBuilder` | 无 | 无 |
| `cwt` | `CwtFormatterTest` | `BasePlatformTestCase`（缺 `ChronicleTestScope`） | 45 | 平台 | 完整（3 个目标） | 有（8 组） | 无 |
| `cwt` | `CwtPsiServiceTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 3 | 平台 | `@see CwtPsiService` | 有（3 组） | **严重**（3/3，共 13 个 `run` 块） |
| `cwt` | `CwtQuotePatternTest` | 无（纯单测） | 7 | 纯单测 | `@see CwtQuotePattern` | 无 | **有**（7/7 按特征组捆绑多输入） |
| `script` | `ParadoxScriptParsingTest` | `ParsingTestCase` + `ChronicleTestScope` | 41 | 平台 | 仅标 `*ParserDefinition` | 无 | 无 |
| `script` | `ParadoxScriptSyntaxAnnotatorTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 10（+2 注释） | 平台 | `@see ParadoxScriptSyntaxAnnotator` | 有（3 组） | **有**（`testMissingQuotes_valid_noFixes` 含 4 `run`） |
| `script` | `ParadoxScriptSurroundersTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 10 | 平台 | 完整（5 个目标） | 无 | 无 |
| `script` | `ParadoxScriptUnwrappersTest` | `UnwrapTestCase` + `ChronicleTestScope` | 26 | 平台 | 完整（11 个目标） | 有（9 组） | **轻度**（8/26 混测 `assertOptions` + `assertUnwrapped`） |
| `script` | `ParadoxScriptCommenterTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 2 | 平台 | `@see ParadoxScriptCommenter` | 无 | **有**（2/2，其中 1 项无需平台） |
| `script` | `ParadoxScriptFoldingBuilderTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 3 | 平台 | 仅标 `*FoldingBuilder` | 无 | 无 |
| `script` | `ParadoxScriptFormatterTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 50 | 平台 | 完整（3 个目标） | 有（10 组） | **轻度**（3/50 混测多种分隔符） |
| `script` | `ParadoxScriptPsiServiceTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 2 | 平台 | `@see ParadoxScriptPsiService` | 有（1 组） | **严重**（2/2，共 12 个 `run` 块） |
| `script` | `ParadoxScriptSpellcheckerStrategyTest` | 无（纯单测） | 1 | 纯单测 | `@see ParadoxScriptSpellcheckerStrategy` | 无 | 无（但仅反射检查字段，深度偏弱） |
| `script` | `ParadoxScriptQuotePatternTest` | 无（纯单测） | 7 | 纯单测 | `@see ParadoxScriptQuotePattern` | 无 | **有**（7/7 按特征组捆绑多输入） |
| `script` | `ParadoxScriptTextBuilderTest` | 无（纯单测） | 5 | 纯单测 | `@see ParadoxScriptTextBuilder` | 无 | **轻度**（1/5 `conditionalBlock` 测两套重载） |
| `localisation` | `ParadoxLocalisationParsingTest` | `ParsingTestCase` + `ChronicleTestScope` | 31 | 平台 | 仅标 `*ParserDefinition` | 无 | 无 |
| `localisation` | `ParadoxLocalisationSyntaxAnnotatorTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 10 | 平台 | `@see ParadoxLocalisationSyntaxAnnotator` | 有（2 组） | **严重**（5/10 方法含多行或多 `run` 块） |
| `localisation` | `ParadoxLocalisationUnwrappersTest` | `UnwrapTestCase` + `ChronicleTestScope` | 29 | 平台 | 完整（12 个目标） | 有（10 组） | 无（均仅调用 `assertUnwrapped`） |
| `localisation` | `ParadoxLocalisationCommenterTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 2 | 平台 | `@see ParadoxLocalisationCommenter` | 无 | **有**（2/2，其中 1 项无需平台） |
| `localisation` | `ParadoxLocalisationFoldingBuilderTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 2 | 平台 | 仅标 `*FoldingBuilder` | 无 | 无 |
| `localisation` | `ParadoxLocalisationFormatterTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 22 | 平台 | 完整（3 个目标） | 有（7 组） | 无 |
| `localisation` | `ParadoxLocalisationPropertyValueElementTypeTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 11 | 平台 | `@see ParadoxLocalisationPropertyValueElementType` | 有（4 组） | 无（局部断言同一结构属性与层级） |
| `localisation` | `ParadoxLocalisationPsiServiceTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 1 | 平台 | `@see ParadoxLocalisationPsiService` | 有（1 组） | **有**（1/1 含 3 个 `run` 块且同时测起止） |
| `localisation` | `ParadoxLocalisationEscapePatternTest` | 无（纯单测） | 7 | 纯单测 | `@see ParadoxLocalisationEscapePattern` | 有（3 组） | **有**（6/7 按组批量输入与混测双函数） |
| `localisation` | `ParadoxLocalisationQuotePatternTest` | 无（纯单测） | 6 | 纯单测 | `@see ParadoxLocalisationQuotePattern` | 无 | **有**（6/6 按特征组捆绑多输入） |
| `localisation` | `ParadoxLocalisationTextBuilderTest` | 无（纯单测） | 13 | 纯单测 | `@see ParadoxLocalisationTextBuilder` | 无 | 无明显多点混装 |
| `csv` | `ParadoxCsvParsingTest` | `ParsingTestCase` + `ChronicleTestScope` | 11 | 平台 | 仅标 `*ParserDefinition` | 无 | 无 |
| `csv` | `ParadoxCsvSyntaxAnnotatorTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 6 | 平台 | `@see ParadoxCsvSyntaxAnnotator` | 有（1 组） | **有**（`testMissingQuotes_valid_noFixes` 4 `run`，`closing_fixes` 2 `run`） |
| `csv` | `ParadoxCsvUnwrappersTest` | `UnwrapTestCase` + `ChronicleTestScope` | 4 | 平台 | 完整（KDoc 正文误写为 CWT） | 有（1 组） | 无（但 `trailingSpaces` 夹具未实际含尾随空格） |
| `csv` | `ParadoxCsvCommenterTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 2 | 平台 | `@see ParadoxCsvCommenter` | 无 | **有**（2/2，其中 1 项无需平台） |
| `csv` | `ParadoxCsvFoldingBuilderTest` | `BasePlatformTestCase` + `ChronicleTestScope` | 2 | 平台 | 仅标 `*FoldingBuilder` | 无 | 无 |
| `csv` | `ParadoxCsvQuotePatternTest` | 无（纯单测） | 7 | 纯单测 | `@see ParadoxCsvQuotePattern` | 无 | **有**（7/7 按特征组捆绑多输入） |

### 3.2 “单个 `@Test` 覆盖多个独立测试点（一对多）”明细与拆分建议

根据 `documents/notes/guidelines/testing.md` 对“测试方法与测试点一对一或多对一”的要求，目标包中需要拆分的既有测试方法汇总如下：

1. **`CwtPsiServiceTest`（全部 3 个 `@Test` 均用多个 `run { ... }` 堆叠独立输入，共 13 组）：**
   - `getOwnedDocComments_basic`（4 个 `run`）：拆分为 `getOwnedDocComments_whenAttachedDocPresent`、`getOwnedDocComments_ignoresLineComment`、`getOwnedDocComments_whenNoComment`、`getOwnedDocComments_stopsAtBlankLine`。
   - `getDocCommentText_basic`（3 个 `run`）：拆分为 `getDocCommentText_plainHtml`、`getDocCommentText_markdownHeading`、`getDocCommentText_emptyListReturnsNull`。
   - `findElementsToExtract_forBlock`（6 个 `run`，同时测 `findStartElementToExtract` 与 `findEndElementToExtract`）：建议对空块、单行空块、多元素块、单元素块、前后空行与前后注释分别拆为独立方法（至少 6 个 `@Test`，或进一步区分 start/end 断言职责）。
2. **`ParadoxScriptPsiServiceTest` 与 `ParadoxLocalisationPsiServiceTest`（同样大量使用 `run { ... }` 堆叠场景）：**
   - `ParadoxScriptPsiServiceTest.findElementsToExtract_forBlock`（6 个 `run`）与 `findElementsToExtract_forConditionalBlock`（6 个 `run`）：应按空、单行、单元素、多元素、含前后空行与含前后注释拆分为独立 `@Test`。
   - `ParadoxLocalisationPsiServiceTest.findElementsToExtract_forPropertyValue`（3 个 `run`）：拆分为 `findElementsToExtract_forPropertyValue_simple`、`findElementsToExtract_forPropertyValue_empty`、`findElementsToExtract_forPropertyValue_withEmbeddedMarkup`。
3. **四门语言的 `*SyntaxAnnotatorTest`（大量 `run { ... }` 或多错误点同测）：**
   - `CwtSyntaxAnnotatorTest.testMissingQuotes_valid_noFixes`（4 个 `run`）、`ParadoxScriptSyntaxAnnotatorTest.testMissingQuotes_valid_noFixes`（4 个 `run`）、`ParadoxCsvSyntaxAnnotatorTest.testMissingQuotes_valid_noFixes`（4 个 `run`）：各按光标位置与引号状态拆为 `caretBeforeQuoted`、`caretAfterQuoted`、`caretBeforeUnquoted`、`caretAfterUnquoted` 4 个独立 `@Test`。
   - `ParadoxLocalisationSyntaxAnnotatorTest` 中 `testMissingQuotes_valid_noFixes`（4 个 `run`）、`testMissingQuotes_opening_errors`（4 条独立错误属性塞入单次高亮）、`testMissingQuotes_closing_errors`（4 条独立错误属性同测）、`testMissingQuotes_opening_fixes`（3 个 `run`）与 `testMissingQuotes_closing_fixes`（3 个 `run`）：应按“普通无编号/带编号/引号闭合异常位置”等独立规则拆为单场景 `@Test`。
   - `ParadoxCsvSyntaxAnnotatorTest.testMissingQuotes_closing_fixes`（2 个 `run`）：拆分为 `testMissingQuotes_closing_fixes_withoutTrailingColumn` 与 `testMissingQuotes_closing_fixes_beforeSeparator`。
4. **四门语言的 `*CommenterTest`（混合静态常量验证、tokenType 校验与“注释/取消注释”双向动作）：**
   - `CwtCommenterTest.testCommentPrefixes`（混测 4 个前缀属性与 3 个伴生对象常量）与 `testCommentTokenTypesAndDocDetection`（混测 3 个 tokenType、`isDocumentationComment` 3 种注释以及 `isDocumentationCommentText`）：应将不依赖 `myFixture` 的属性/静态文本断言迁出为纯单元测试，仅保留需 `PsiComment` 的方法，并按前缀、tokenType、文档注释识别与“加注释/消注释”双向操作拆分为独立 `@Test`。
   - `ParadoxScriptCommenterTest`、`ParadoxLocalisationCommenterTest`、`ParadoxCsvCommenterTest` 各自的 `testCommenterBasics` 与 `testCommenter`：同理将基础静态属性剥离为纯单测，并把 `testCommenter` 拆分为 `testToggleComment_addsComment` 与 `testToggleComment_removesComment`。
5. **`CwtUnwrappersTest` 与 `ParadoxScriptUnwrappersTest`（部分方法将 `assertOptions` 与 `assertUnwrapped` 耦合在同一 `@Test`）：**
   - `CwtUnwrappersTest`（`testPropertyUnwrapper`、`testPropertyUnwrapper_emptyBlock`、`testBlockUnwrapper`）与 `ParadoxScriptUnwrappersTest`（8 个涉及选项弹窗的 `@Test`）：建议将候选列表校验 `assertOptions(...)` 抽离到独立的 `*_options` 用例，或以 `// region` 下成对命名保持选项校验与实际改写结果解耦。
6. **文本模式与构建器纯单测（`*QuotePatternTest`、`ParadoxLocalisationEscapePatternTest`、`ParadoxScriptTextBuilderTest`、`ParadoxScriptFormatterTest` 少数用例）：**
   - 四门语言各自的 `*QuotePatternTest` 均按类别（例如 `needQuote_specialChars`、`quoteAndUnquote`）在单个方法内循环校验多组独立字符串与正反向操作，其中 `quoteAndUnquote` 同时测 `quote` 与 `unquote`；`ParadoxLocalisationEscapePatternTest` 的 `noChange_returnsSameInstance`、`escape_specialChars`、`unescape_specialChars` 等 6 个方法也呈批量输入耦合。可在保持精简前提下拆为 `quote` 与 `unquote`、`escape` 与 `unescape` 两组核心边界用例（含参数化辅助或独立小方法）。
   - `ParadoxScriptTextBuilderTest.conditionalBlock` 同时覆盖字符串与 Lambda 两套重载，可拆分为 `conditionalBlock_withStringContent` 与 `conditionalBlock_withBuilderAction`。
   - `ParadoxScriptFormatterTest` 中 `testSpaceAroundPropertySeparator_disabled_variousOperators`、`testSpaceAroundPropertySeparator_safeSigns`、`testSpaceAroundPropertySeparator_safeSigns_disable` 将多个分隔符开关或组合在同一断言片段验证，可按 `?= ` / `? =` 运算符拆分为清晰的小粒度场景。

### 3.3 `@see` 标注、注释与稳定性规范问题

1. **CWT 平台测试普遍缺失 `ChronicleTestScope`**：`CwtParsingTest`、`CwtUnwrappersTest`、`CwtCommenterTest`、`CwtFoldingBuilderTest`、`CwtFormatterTest` 共 5 个运行 IntelliJ 测试夹具的测试类未混入 `ChronicleTestScope`（也无 `@Before`/`@After` 调用 `markIntegrationTest()`/`clearIntegrationTest()`），与 `script`/`localisation`/`csv` 全部平台测试类及 `testing.md` 规范不一致。
2. **注释掉的死测试方法**：`ParadoxScriptSyntaxAnnotatorTest` 第 94 行与第 123 行存在被注释掉的 `// @Test` 方法 `testMissingQuotes_closing_errors` 与 `testMissingQuotes_closing_fixes`，长期挂起未追踪或移除。
3. **KDoc 与夹具笔误**：`ParadoxCsvUnwrappersTest` 第 12 行 KDoc 错写为 `"CWT Unwrappers 测试。"`；同一文件中 `testRowRemover_trailingSpaces` 的 `before` 输入（第 79–83 行）与 `testRowRemover_middleRow` 完全相同，未实际构造行尾空格场景，且恰因此漏过了 `ParadoxCsvRowRemover` 中的 `element`/`nextElement` 替换分支 bug。
4. **不必要继承 `BasePlatformTestCase` 的纯单测断言**：四门语言 `*CommenterTest` 的前缀、tokenType、`isDocumentationCommentText` 检查都不需要 IDE 项目环境；`CwtCommenterTest` 等将其混在 `BasePlatformTestCase` 中拉高了测试执行开销。
5. **`@see` 标注覆盖不全与分组缺失**：全部 37 个类虽均有 `@see`，但 `*ParsingTest` 均只标注了 `*ParserDefinition`（未标注自定义 `*ParserUtil` 或生成的词法/语法关键类），`*FoldingBuilderTest` 均缺 `@see ChronicleSettings`；共 21 个直接测试类（含全部 4 个 `*ParsingTest`、4 个 `*CommenterTest`、4 个 `*FoldingBuilderTest`、2 个 `*SurroundersTest`、4 个 `*QuotePatternTest`、2 个 `*TextBuilderTest`、`ParadoxScriptSpellcheckerStrategyTest`）未使用 `// region ... // endregion` 分组。
6. **Highlighting 测试约定注释复用需明确说明**：四门语言的 `*SyntaxAnnotatorTest` 均在文件末尾附加 `# comment` 规避 IntelliJ 高亮测试对 EOF 错误的吞没行为，且已内嵌注释说明，属于平台测试已知的稳定变通方式，建议保留。

---

## 4. 优先级评估与后续补充建议

### 4.1 高优先级（缺陷止血与高风险核心盲区）

| 优先级 | 目标对象 | 缺陷 / 缺口事实 | 建议行动 | 推荐形态 |
|---|---|---|---|---|
| **P0** | `ParadoxCsvElementFactory.createColumn` | 递归调用自身导致 `StackOverflowError` | 修复为调用 `createColumnFromText` 后，补齐引号包裹与原样创建单测 | `BasePlatformTestCase` |
| **P0** | `ParadoxCsvRowRemover.removeLineEnd` | 对行自身 `element` 调用 `delete`/`replace` 而非 `nextElement` | 修复实现后，为 `ParadoxCsvUnwrappersTest` 补齐真实带行尾空格与空行删除场景（顺便修复 `trailingSpaces` 夹具及 CWT KDoc 笔误） | `UnwrapTestCase` |
| **P0** | `CwtImplementationTextSelectioner` & `ParadoxScriptImplementationTextSelectioner` | `getTextEndOffset` 对属性键分支误调 `getTextStartOffset` | 修复并补充对 `PropertyKey` 调用“Quick Definition / 文本范围提取”的范围断言 | `BasePlatformTestCase` |
| **P0** | `ParadoxScriptElementFactory`（`createScriptedVariableValueFromText` & `createProperty`） | 前者返回 `ScriptedVariableName`，后者多写 `$` | 修复两处工厂实现，并建立覆盖全部 `create*` 与 `ElementManipulationService` 的核心 PSI 构建/改写测试 | `BasePlatformTestCase` |
| **P0** | `ParadoxLocalisationPsiImplUtil` 概念命令折叠 & `ParadoxLocalisationFoldingBuilderTest` | `PsiImplUtil` 与 `FoldingBuilder` 对 `conceptString` 占位符分支相反 | 核对游戏预期并统一两处逻辑后，在 `ParadoxLocalisationFoldingBuilderTest` 与 `PsiImplUtil` 测试中补充带文本概念命令折叠校验 | `BasePlatformTestCase` |
| **P1** | `ParadoxLocalisationPsiService` & `ParadoxLocalisationLocaleStub` | 第 48 行 `nextElement` 错检；`LocaleStub.toString()` 类名笔误 | 修复并补 `ParadoxLocalisationPsiService` 边界测试与 Stub 序列化/描述一致性单测 | `BasePlatformTestCase` + 纯单测 |
| **P1** | `ParadoxScriptConditionalExpression.getPresentableText` & `ParadoxScriptTokenSets` | 误判 `NOT_EQUAL_SIGN` 导致 `[[!PARAM]` 丢失 `!`；`SAFE_ASSIGN_SIGN` 重复 | 修复 `NOT_SIGN` 判别并去重 `TokenSet`；为 PSI 接口 `name`/`value`/`presentableText`/`setName` 补核心断言 | `BasePlatformTestCase` |

### 4.2 中优先级（核心编辑器体验与文法快照盲区补齐）

1. **补齐 `ParadoxLocalisationSmartEnterProcessor` 与 `AfterLocalisationKeyFixer` 测试**：作为四门语言中唯一实现非空逻辑的 SmartEnter 处理器，应在 `BasePlatformTestCase` 中覆盖“键冒号后自动补编号与引号、已有引号/数字时的行为”等用例。
2. **补齐四门语言 `wordSelection`（与 `cwt.editor.worldSelection`）及 `Mover`/`QuoteHandler`/`EnterHandler`/`BraceMatcher` 核心测试用例**：优先聚焦 `Script` 与 `Localisation` 富文本中花括号、方括号、彩色块、`@[ ]` 内联数学及引号跨越等高频编辑操作。
3. **补齐四门语言 `ParsingTestCase` 语法快照盲区**：包括 CWT `####` Markdown 文档注释、Localisation `TAG_SENSITIVE_TEXT_PREFIX`、Script 嵌套边界/内联数学 `BAD_CHARACTER` 与 `PsiErrorElement`、CSV 引文列 `\"` 转义及合法/非法混排错误恢复快照。
4. **补齐 `ParadoxCsvHighlightingAnnotator` 与 `HighlightUsagesHandlerFactory` 测试**：在 `BasePlatformTestCase` 中验证 CSV 列索引轮换语义高亮与同列高亮引用行为。
5. **补齐四门语言 `StructureView` 与 `SpellcheckerStrategy` 测试**：通过 `myFixture.testStructureView` 验证树层级、排序与过滤；将 `ParadoxScriptSpellcheckerStrategyTest` 由纯反射升级为针对真实 PSI 节点的行为验证，并补齐 CWT/Localisation/CSV 对应策略检查。

### 4.3 低优先级与测试重构规范收口

1. **既有测试结构重构**：优先拆分 `CwtPsiServiceTest`、`ParadoxScriptPsiServiceTest`、`ParadoxLocalisationPsiServiceTest`、`*SyntaxAnnotatorTest` 中含多个 `run { ... }` 块的一对多方法；拆离 `*CommenterTest` 中的静态常量校验为纯单元测试并区分注释/取消注释动作。
2. **补全规范标识**：为缺失 `ChronicleTestScope` 的 5 个 CWT 平台测试类统一混入 `ChronicleTestScope` 并显式启停集成标记；清理或恢复 `ParadoxScriptSyntaxAnnotatorTest` 中被注释掉的两个 `@Test` 方法；逐步为缺少 `// region` 的测试类补充分组并完善 `@see` 目标类。
3. **可选轻量高亮器回归**：在必要时为四门语言的 `*SyntaxHighlighter` 添加 token-to-key 映射表驱动纯单测，确保语法高亮映射与词法状态同步演进；继续保持 UI 设置面板与纯常量载体的低投入跳过边界。

---

## 5. 报告数据来源与方法说明

- **数据采集范围与方法**：本次调研基于当前工作区源码与测试代码的静态盘点与语义结构审查；利用 IntelliJ 语义索引工具（`ide_search_text`、`ide_find_file`）对生产代码跨测试引用、既有测试类注解与分组规范、以及语法测试快照令牌分布进行了全库检索，并逐一阅读了四门语言的文法/词法定义、核心生产源码、全部 37 个直接测试类以及关联跨包/问题回归测试。
- **统计口径与局限说明**：所有文件计数（`338` 个语言生产/文法文件、`182` 个 `src/main/gen` 生成文件、`37` 个直接测试类、`442` 个活跃 `@Test`、`293` 个 `testData` 文件）均直接来源于代码库静态统计；调研过程未运行 `./gradlew test` 或采集运行时字节码行覆盖率（如 JaCoCo）指标，覆盖评估侧重结构覆盖度、语法快照完整度、PSI 与编辑器能力对齐度以及源码静态缺陷暴露能力。
