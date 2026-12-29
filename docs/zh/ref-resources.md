# 附录：附加资源参考

<!--
@doc-meta
本文档介绍项目中不直接属于插件代码或用户文档、但对模组作者和感兴趣的开发者仍有实用价值的附加资源。

@see docs/.vuepress/highlighters/
@see docs/.vuepress/plugins/
@see docs/.vuepress/configs/highlighters.ts
-->

## 概述 {#overview}

本文档介绍项目中内置的附加资源。它们不直接属于插件源代码或面向用户的文档，但对于模组作者、规则文件协助维护者以及对插件项目感兴趣的人仍然具有参考价值。

目前包括：

- **语法高亮定义文件**：位于 `docs/.vuepress/highlighters/` 目录下，为 CWT、Paradox Script、Paradox Localisation 和 Paradox CSV 提供代码块语法高亮。
<!-- NOTE 3.1.2 考虑到附加脚本（`scripts/`）已被重新归类，目前不再在此参考文档中列出，包括但不限于审计与统计脚本（`scripts/audit/`） -->
<!-- NOTE 3.1.2 取决于后续版本计划，完善此参考文档 -->

## 语法高亮定义文件 {#highlighters}

<!-- @see docs/.vuepress/highlighters/ -->

项目为 CWT、Paradox Script、Paradox Localisation 和 Paradox CSV 四种语言提供了语法高亮定义文件，用于在 Markdown 文档的代码块中实现语法着色。这些定义文件供项目文档站点（基于 VuePress）使用，也可在其他支持相应格式的环境中复用。

### 高亮方案 {#highlighters-schemes}

语法高亮定义以三种格式提供，覆盖主流的代码高亮引擎：

- **TextMate 语法**（`docs/.vuepress/highlighters/text-mate/`）：标准的 `.tmLanguage.json` 格式，是其他两种方案的基础语法定义。TextMate 语法被广泛支持——VS Code、Shiki、GitHub 等均基于此格式。
- **Shiki 语言注册**（`docs/.vuepress/highlighters/shiki/`）：TypeScript 模块，加载对应的 TextMate 语法文件并适配为 Shiki 的 `LanguageRegistration` 接口。
- **Prism 语言定义**（`docs/.vuepress/highlighters/prism/`）：JavaScript 模块，使用 Prism 的 token 模式 API 独立定义语法规则。

四种语言各有一套完整的定义文件：

| 语言 | TextMate | Shiki | Prism |
|---|---|---|---|
| CWT | `cwt.tmLanguage.json` | `shiki-cwt.ts` | `prism-cwt.js` |
| Paradox Script | `paradox-script.tmLanguage.json` | `shiki-paradox-script.ts` | `prism-paradox-script.js` |
| Paradox Localisation | `paradox-localisation.tmLanguage.json` | `shiki-paradox-localisation.ts` | `prism-paradox-localisation.js` |
| Paradox CSV | `paradox-csv.tmLanguage.json` | `shiki-paradox-csv.ts` | `prism-paradox-csv.js` |

### VuePress 集成 {#highlighters-vuepress}

<!-- @see docs/.vuepress/plugins/ -->
<!-- @see docs/.vuepress/configs/highlighters.ts -->

项目文档站点使用 [VuePress](https://vuepress.vuejs.org/) + [vuepress-theme-hope](https://theme-hope.vuejs.press/) 构建。为了在文档代码块中支持上述四种语言的语法高亮，项目实现了对应的 VuePress 插件（位于 `docs/.vuepress/plugins/`），分为 Prism 和 Shiki 两套：

- **Prism 插件**（`docs/.vuepress/plugins/prism/`）：在 `extendsMarkdown` 钩子中注册 Prism 语言定义。
- **Shiki 插件**（`docs/.vuepress/plugins/shiki/`）：封装 `@vuepress/plugin-shiki`，注入自定义语言注册。

高亮引擎的选择通过 `docs/.vuepress/configs/highlighters.ts` 中的 `usePrism` 标志控制。**当前使用 Shiki** 作为高亮引擎（`usePrism = false`）。切换引擎只需修改该标志，对应的插件和语言注册会自动切换。

### 复用说明 {#highlighters-reuse}

这些高亮定义文件可以在项目文档站点之外复用：

- **TextMate 语法**（`.tmLanguage.json`）可直接用于 VS Code 扩展、Shiki 集成、GitHub Linguist 等任何支持 TextMate 语法的场景。
- **Prism 语言定义**可在任何使用 Prism.js 的网站或工具中通过 `registerXxx(Prism)` 注册使用。
- **Shiki 语言注册**可在任何使用 Shiki 的项目中通过工厂函数直接引入。