# Appendix: Additional Resources Reference

<!--
@doc-meta
This document introduces additional resources in the project that are not directly part of the plugin code or user documentation, but are still useful for mod authors and interested developers.

@see docs/.vuepress/highlighters/
@see docs/.vuepress/plugins/
@see docs/.vuepress/configs/highlighters.ts
-->

## Overview {#overview}

This document introduces additional resources bundled with the project. They are not directly part of the plugin source code or user-facing documentation, but still hold reference value for mod authors, config file co-maintainers, and anyone interested in the plugin project.

Currently includes:

- **Syntax highlighting definition files**: Highlighting grammar definition files under `docs/.vuepress/highlighters/`, providing code block syntax highlighting for CWT, Paradox Script, Paradox Localisation, and Paradox CSV.
<!-- NOTE 3.1.2 考虑到附加脚本（`scripts/`）已被重新归类，目前不再在此参考文档中列出，包括但不限于审计与统计脚本（`scripts/audit/`） -->
<!-- NOTE 3.1.2 取决于后续版本计划，完善此参考文档 -->

## Syntax Highlighting Definition Files {#highlighters}

<!-- @see docs/.vuepress/highlighters/ -->

The project provides syntax highlighting definition files for four languages — CWT, Paradox Script, Paradox Localisation, and Paradox CSV — enabling syntax coloring in Markdown code blocks. These definitions are used by the project's documentation site (built on VuePress) and can also be reused in other environments that support the corresponding formats.

### Highlighting Schemes {#highlighters-schemes}

Syntax highlighting definitions are provided in three formats, covering the major code highlighting engines:

- **TextMate grammars** (`docs/.vuepress/highlighters/text-mate/`): Standard `.tmLanguage.json` format, serving as the foundational grammar definitions for the other two schemes. TextMate grammars are widely supported — VS Code, Shiki, GitHub, and others are all based on this format.
- **Shiki language registrations** (`docs/.vuepress/highlighters/shiki/`): TypeScript modules that load the corresponding TextMate grammar files and adapt them to Shiki's `LanguageRegistration` interface.
- **Prism language definitions** (`docs/.vuepress/highlighters/prism/`): JavaScript modules that independently define grammar rules using Prism's token pattern API.

Each of the four languages has a complete set of definition files:

| Language | TextMate | Shiki | Prism |
|---|---|---|---|
| CWT | `cwt.tmLanguage.json` | `shiki-cwt.ts` | `prism-cwt.js` |
| Paradox Script | `paradox-script.tmLanguage.json` | `shiki-paradox-script.ts` | `prism-paradox-script.js` |
| Paradox Localisation | `paradox-localisation.tmLanguage.json` | `shiki-paradox-localisation.ts` | `prism-paradox-localisation.js` |
| Paradox CSV | `paradox-csv.tmLanguage.json` | `shiki-paradox-csv.ts` | `prism-paradox-csv.js` |

### VuePress Integration {#highlighters-vuepress}

<!-- @see docs/.vuepress/plugins/ -->
<!-- @see docs/.vuepress/configs/highlighters.ts -->

The project documentation site is built with [VuePress](https://vuepress.vuejs.org/) + [vuepress-theme-hope](https://theme-hope.vuejs.press/). To support syntax highlighting for the four languages above in documentation code blocks, the project implements corresponding VuePress plugins (under `docs/.vuepress/plugins/`), in both Prism and Shiki variants:

- **Prism plugins** (`docs/.vuepress/plugins/prism/`): Register Prism language definitions in the `extendsMarkdown` hook.
- **Shiki plugins** (`docs/.vuepress/plugins/shiki/`): Wrap `@vuepress/plugin-shiki` with custom language registration injection.

The choice of highlighting engine is controlled by the `usePrism` flag in `docs/.vuepress/configs/highlighters.ts`. **Shiki is currently used** as the highlighting engine (`usePrism = false`). Switching engines only requires changing this flag — the corresponding plugins and language registrations will switch automatically.

### Reuse Notes {#highlighters-reuse}

These highlighting definition files can be reused outside the project documentation site:

- **TextMate grammars** (`.tmLanguage.json`) can be used directly in VS Code extensions, Shiki integrations, GitHub Linguist, and any other scenario that supports TextMate grammars.
- **Prism language definitions** can be registered in any website or tool using Prism.js via `registerXxx(Prism)`.
- **Shiki language registrations** can be imported directly into any project using Shiki via their factory functions.