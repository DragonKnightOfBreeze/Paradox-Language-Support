# Changelog

[![中文更新日志][badge:changelog-zh]](CHANGELOG_zh.md)
[![English Changelog][badge:changelog-en]](CHANGELOG.md)

## Unreleased

- [ ] Optimize the building logic of the merged index to reduce time consumption
- [ ] Analyze and optimize performance and memory during indexing
- [ ] Analyze and optimize performance and memory after finishing project analysis

## 3.1.2 - 2026-12-29

- [x] Improve the workflow (AI agent, GitHub, writing)
- [x] Improve test data (semantics and language features)
- [x] Add test cases (semantics and language features)
- [x] Split writing, naming, and ordering conventions into dedicated documents under `documents/notes/guidelines/`, adopt Conventional Commits by default, and align contributor and agent guidance
- [x] Split `CHANGELOG.md` and `CHANGELOG_zh.md` into separate single-language files with a bilingual release-notes pipeline and a dedicated `changelog` skill
- [x] Streamline project skills under `.agents/skills/` by moving detailed references into `references/` subdirectories, and reorganize maintainer notes, roadmaps, and `.assets/` attachments
- [x] Optimize `release-github.yml` to reuse passing `build.yml` checks on stable releases, add versioned roadmap links to release notes, and reorganize `scripts/` into `audit/`, `check/`, and `util/` with a unified `run_checks.py` runner
- [x] Fix the invalid `eof=lf` attribute and directory pattern for `.opencode/**` and `src/*/resources/**` in `.gitattributes`
- [x] Support preview rendering and cached DDS icon loading for modifier and localisation icon inlay hint providers, and align `paradox.script.localisationReference` preview resources and i18n keys
- [x] Refactor inlay hint preview detection to mark preview files via `ParadoxHintsProvider.preparePreview` and `UserData` instead of stack-trace inspection, and open provider hooks for direct preview collection
- [x] Fix several inlay hint defects: detect single-field changes in `InlayHintsCustomSettingsProvider.isDifferentFrom`, route `ParadoxDefinitionHintTextHintsProvider` through `ParadoxHintsService.getHintLocalisation`, preserve cancellation in define reference result hints, and fix array value truncation when formatting define arrays
- [x] Fix `ParadoxScriptDataResolver.resolveBlock` ignoring constructor flags (`forward`, `conditional`, `inline`), and fix `ParadoxTypeService.findTypeDeclarations` returning early on property keys before checking complex enum values
- [x] Fix `ParadoxPsiService.inlineInlineScript` throwing on empty files or blank post-substitution text, and fix `ReplaceScriptedVariableReferenceWithResolvedValueIntention` stripping quotes from string values containing spaces
- [x] Fix `DeleteStringByElementTypeFix` removing the trailing `$` in `UnsupportedParameterInspection`, extend `EscapeCommandFix` to support `ParadoxLocalisationConceptCommand`, and report the pre-switch scope ID in localisation `IncorrectScopeSwitchInspection`
- [x] Fix copy-paste bugs in `ParadoxMeshLocatorMergedIndexSupport` and `ParadoxOnActionInEventMergedIndexSupport`, and fix the persisted index ID typo in `ChronicleIndexKeys.DefinitionForLocalisationIconResolvable` (bumping `ChronicleIndexVersions.Definition` from `104` to `105`)
- [x] Fix swapped settings lookups in `ParadoxSearchScope`, reset default fallback values before `ParadoxQueryImpl.find`, manage `ParadoxSearchSelector` fallback updates atomically, and include the source element and trailing locals in `ParadoxScriptedVariableImplementationsSearcher`
- [x] Reorganize test fixtures and expand regression coverage across `lang` semantics, `index`/`search`, and `inlayHints/` preview anchor checks

## 3.1.1 - 2026-12-18

- [x] Refactor the AI module and remove `LangChain4J` dependencies: switch to a lightweight client built on JDK `HttpClient` and Kotlin coroutines (significantly slimming the plugin package), adopt a three-layer `Protocol -> Provider -> Model` system (with official/aggregator/Ollama presets, model fetching and fast selection, thinking capability detection, and safe lowest-thinking-level control), independent controllable context injection (cascading parameter/scripted-variable resolution, dual-path game concepts, and target-locale leak prevention), static English prompts, and opt-in redacted audit infrastructure, while refining settings persistence and chunking defaults
- [x] Unify and enhance background progress indicators and status notifications across AI and non-AI localisation manipulation actions and intentions, supporting live file/entry progress, chunk counters, and thinking stage hints
- [x] Optimize lexical syntax highlighters across all four languages (CWT, Paradox Script, Paradox Localisation, Paradox CSV) to use static optimized map lookups without per-token branching or temporary array allocation, and remove redundant `*HighlighterColorSets` definitions
- [x] Clean up and refine core infrastructure and license compliance: extract shared JSON helpers and fix indent validation in non-pretty mode, remove unused property key/value PSI code injectors and redundant Markdown manager, reorganize data/presentation models and text validators, and add upstream copyright notices to derived files while cleaning obsolete header lines
- [x] Fix the issue since IDEA 2026.1 where `steam://` custom protocol links from quick documentation and other `BrowserUtil` entries failed to open the Steam client, and refine coroutine dispatching and context propagation for custom URLs
- [x] Fix several lexical, syntax, and editor defects: inverted folding placeholder conditions for localisation concept commands, missing `!` prefix in script conditional block presentable text, misused CWT string literal lexer in Paradox Script, wrong implementation selection end offset for CWT/script property keys, unreachable branch in line-start locale/key detection, `cwt.editor.wordSelection` package typo, and edge-case bugs in localisation/script/CSV PSI factories and removers
- [x] Fix and enhance config matching and expression resolution: support inline math expressions in `Scalar` matching, fix `StringIndexOutOfBoundsException` when building the merged index for quoted localisation parameter arguments (such as `"MAX" = $MAX$` and `"$MAX$" = $MAX$`), restore CWT `subtype[...]` symbol collection, and fix bugs in `CwtLinkConfig` resolution, localisation command matching, `inherit` option metadata, empty row attribute evaluation, subtype property matching order, and case-insensitive string-set interning
- [x] Fix several scope, parameter-info, language injection, completion, and reference resolution defects: fix quote stripping in parameter-value injection and off-by-one range length in localisation rich-text injection, fix pipe and prefix-interpolation offsets in quoted script-value parameter info, fix dynamic/inferred scope resolution and inline-script reparse modification-tracker refresh race, fix completion bounds and filtering (including PSI mutation in conditional blocks, `InsertHandler` EOF bounds, and incomplete dynamic link completion), and fix concept command renaming and script-value/event reference dispatch
- [x] Fix several inspection, quick-doc, generation, refactoring, and hierarchy defects: complete indirect recursion and conflict detection across inline-script and scripted effect/trigger refactoring and inspections, fix modifier condition and primary-key misreads in localisation context, cross-language variable replacement leftovers, `%%` tag double-counting, outer quotes in `FromLocale` generation, `UnmatchedFileInspection` superclasses and CSV suppressor target type, CWT option-flag doc dispatch, premature exit in 5 inline processors, scripted-variable anchoring and missing `@` prefix, `canConvertToSafeForm` parameter shadowing, skipped localisation rich-text nodes in callee hierarchy, and complex enum config symbol search
- [x] Fix several image, diagram, tool, and stream-parsing defects: validate temp files before atomic moves in image conversion and concurrent rendering to prevent races or deleting existing targets on failure, fix attribute filter retention in Stellaris tech-tree settings, missing leading `/` in node icon paths, split file groups on mixed path separators in Tiger lint results, duplicate 32-bit Windows registry key for Steam path resolution, and clearing SSE `retry:` on invalid values
- [x] Improve test data
- [x] Add test cases

## 3.1.0 - 2026-12-01

- [x] Switch the plugin repository license from MIT to GNU GPL-3.0, effective from this version
- [x] Bump minimum supported platform baseline to IntelliJ IDEA 2026.3 (`263`), Kotlin to 2.4.21-RC, and compile target/runtime to JDK 25
- [x] Migrate to modern IntelliJ 263 platform APIs, clean legacy 252-262 compatibility branches and reflection fallbacks, and fix runtime type contracts and folding selection behavior
- [x] Reorganize maintainer documentation and agent guidance, deprecating `ai-notes/` and splitting roadmap, proposals, evaluations, testing, and benchmarking guides
- [x] Standardize agent configuration under `.agents/` and add initial project skills (`release`, `grammar-kit-codegen`, `issue-triage`, `config-sync`)
- [x] Fix Markdown inline code and link reference compatibility in IDEA 2026.3, support renaming for inline code symbols, and add related tests
- [x] Fix the bug where subtype-declared localisations and images for some definitions (e.g., Stellaris `section_template` and `civic`) were lost due to eager constructor initialization ([#458](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/458), [#464](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/464))
- [x] Fix `ExceptionInInitializerError` caused by cancellation or missing read access during class initialization of EP caches by migrating EP caches to lazy initialization ([#459](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/459))
- [x] Fix the bug where regular definition icons in quick documentation were erroneously downscaled by the text-icon height limit ([#464](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/464))
- [x] Fix the regression where template, tags, and name-format aliases failed to match during config expansion when no owning config was available: matchers now fall back to a mock config, preventing false *unresolved data source* errors in places such as `should_be_involved` ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430), [#468](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/468))
- [x] Expose `eu5-tiger` and `hoi4-tiger` configuration entries in integration settings and refine edge cases of quick documentation image scaling
- [x] Fix the missing icon path for extended complex enum values, incorrect spellchecker token type for script arguments, and minor UI/reference documentation wording issues

## 3.0.7 - 2026-11-24

- [x] Support the change in Stellaris 4.6+ where `common/name_lists` script files no longer use UTF-8 BOM ([#456](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/456))

## 3.0.6 - 2026-11-19

- [x] Fix the bug where a scope link (e.g., `owner = { ... }`) was reported as a conflicting expression: block content could not distinguish clauses when all of their configs were alias references ([#284](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/284))
- [x] Fix the bug where the `==` separator explicitly used by an alias config was lost when inlining it, so that comparison operators can be checked correctly
- [x] Fix the bug where Victoria 3 localisation commands (e.g., Concept data functions) broke syntax parsing when using the quote escape modifier `|q` ([#451](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/451))
- [x] Extend convert-image-format actions to support `PNG`, `JPG`, `GIF`, `DDS`, and `TGA`, and refactor them into a coroutine-based asynchronous flow to avoid freezing the IDE
- [x] Refactor and optimize data loading and presentation pipelines for event-tree and tech-tree diagrams by preloading node models and isolating image materialization in the background, significantly alleviating UI freezes
- [x] Add automatic retry and real-time speed/size details for downloads such as external tools, and improve various infrastructure options
- [x] Improve the multi-level caching strategy for image rendering and external-tool stream reading: add a pixel-weighted bounded in-memory image cache and `JBImageIcon` reuse to avoid repeated materialization, and coalesce concurrent decode requests
- [x] Write image disk caches to temporary files and move them atomically after validation, add lightweight PNG integrity checks and runtime decode-failure recovery, and enhance the cleaner for placeholders, tool caches, orphan temp files, and empty directories

## 3.0.5 - 2026-11-03

- [x] Render related localisations directly in quick docs for snippets ([#432](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/432))
- [x] Optimize command-line execution and image processing logic to avoid possible IDE freezes ([#396](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/396))
- [x] Fix plugin compatibility issues in IDEA 2026.3 EAP
- [x] Fix the regression where the structure view of CWT and script files could not display correctly (since plugin version 3.0.3)
- [x] Fix the bug where script files incorrectly used the entire file text as the display text in the navigation bar
- [x] Fix the bug where, when a property value is a single alias, the template expression used as the property key could not be resolved correctly (e.g., `alias[trigger:some_<type>] = single_alias_right[some_clause]`) ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] Support UTF-8 BOM when using `kotlinx-serialization` to parse JSON files and text ([#438](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/438))
- [x] Improve benchmarks
- [x] Other optimizations and bug fixes

## 3.0.4 - 2026-10-07

- [x] Trim leading blanks when rendering localisation text in inlay hints and recognize localisation text containing commands ([#418](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/418))
- [x] Fix detection of used parameters in Victoria 3 ([#429](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/429))
- [x] Fix Victoria 3 geographic region short keys and their iterators ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] Add initial support for snippet matching with new data types `DefinitionSnippet` and `LocalisationSnippet` to match strings that are part of a complete definition or localisation reference (e.g., `<sprite>|GFX_$` and `localisation|$_desc`) ([#340](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/340), [#413](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/413))
- [x] Refine config matching logic by adding new data types `WildcardAny` and `WildcardLiteral` as special variants when there are too many matching candidates or no further determination can be made (`$$any`, `$$literal`)
- [x] Organize and improve comments and documentation related to config matching and data types
- [x] Change the JSON serialization framework from `jackson` to `kotlinx-serialization`
- [x] Stop explicitly excluding the `jackson` dependency to resolve compatibility issues in IDEA 2026.3 EAP
- [x] Rename *priority config* to *override config*, and update related code, documentation, and config files accordingly
- [x] Confirm override strategies for each game and improve related config files (`00_overrides.cwt` and `overrides.cwt`)
- [x] Optimize matching and resolution logic of template expressions to better support incomplete mode ([#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430))
- [x] Other optimizations and bug fixes

## 3.0.3 - 2026-09-23

- [x] Fix a regression related to config inference logic for parameter values of inline script parameters ([#412](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/412))
- [x] Fix the issue where parameterized expressions could not correctly match constant strings (e.g., `triggered_$PARAM$_modifier` vs `triggered_ship_modifier`)
- [x] Fix the issue where parameterized expressions could not correctly match alias configs whose keys are constants (e.g., `remove_$SCOPE_TYPE$_flag` vs `alias[effect:remove_ship_flag] = value[ship_flag]`)
- [x] Inline and match alias configs only when further matching is required to optimize performance
- [x] Fix the issue where code highlighting from language injection could be incorrectly overridden by direct code highlighting
- [x] Fix false positives from `MissingExpressionInspection`
- [x] Fix false positives from `TooManyExpressionInspection`
- [x] Skip parameterized expressions (usually property keys) when evaluating scope context from script members
- [x] Optimize matching and expansion logic for union configs and alias configs when expressions are parameterized to avoid unexpected OOM
- [x] Require identifier form without parameters when matching data type `Parameter` (`$parameter`)
- [x] Move `CwtDataTypes.Template` out of pattern-aware data types so it no longer applies to pattern matching (such as matching extension config names)
- [x] Change data expression `wildcard_scalar` to `$literal` (matching any literal expression)
- [x] Other optimizations and bug fixes

## 3.0.2 - 2026-09-08

- [x] Ignore case in generated modifier names and interpolated parts ([#385](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/385))
- [x] Report missing errors for invalid syntax that can cause cascading errors in-game ([#386](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/386))
- [x] Fix `complex_enum` matching issues ([#389](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/389))
- [x] Fix broken syntax highlighting on event targets ([#390](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/390))
- [x] Make modifier names, localisation keys of names and descriptions, and icon file names all case-insensitive
- [x] Rename `ConflictingResolvedExpressionInspection` to `ConflictingExpressionInspection` and disable it by default to avoid false positives and misleading results
- [x] Clean up and improve lexers and parsers
- [x] Improve script lexer to ignore case for color types (e.g., `RGB { 0 255 255}`) ([#399](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/399))
- [x] Improve script lexer support for advanced interpolations (e.g., `a_$b$_[[c]d]_e`)
- [x] Improve scope matching and merging logic to support union scope types (e.g., `carrier` newly added in Stellaris 4.4)
- [x] Improve quoting and unquoting logic for literals with stricter validations to avoid unexpected behaviors
- [x] Improve `UnresolvedExpressionInspection` to enhance strictness and accuracy
- [x] Improve test cases
- [x] Other optimizations and bug fixes

## 3.0.1 - 2026-08-05

- [x] Allow any string literal (not just valid identifiers) as definition names ([#369](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/369))
- [x] Expand unions (`union[x]`) and aliases (`alias_keys_field[x]`) before checking context configs and expected configs
- [x] Improve `ParadoxExecutableFileBasedGameMetadataProvider` and fix regression ([#339](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/339))
- [x] Fix the bug where matching logic did not work as expected for `alias[x] = union[y]` ([#374](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/374))
- [x] Analyze and optimize performance and memory during indexing
- [x] Analyze and optimize performance and memory after finishing project analysis
- [x] Other optimizations and bug fixes

## 3.0.0 - 2026-07-13

- [x] Rename the plugin to *Paradox Chronicle* and update plugin name, introduction text, and description across code, documentation, and community pages
- [x] Improve reference constraints to support union types and alias types when necessary, preventing language features from becoming unavailable
- [x] Improve localisation lexer support for optional blanks and advanced interpolation syntax (e.g., `a_$p$_[b]`)
- [x] Provide brace matching and completion for quoted string expressions in script files ([#351](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/351))
- [x] Fix false positives for unresolved text format references in localisation files ([#357](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/357))
- [x] Provide editor notifications instead of code inspections for inline script files so they work on non-project files
- [x] Other optimizations and bug fixes

## Previous Changelogs

### [Changelog 2.x.x](documents/changelogs/CHANGELOG_2.x.x.md)

### [Changelog 1.x.x](documents/changelogs/CHANGELOG_1.x.x.md)

### [Changelog 0.x.x](documents/changelogs/CHANGELOG_0.x.x.md)

[badge:changelog-zh]: https://img.shields.io/badge/中文更新日志-2f89d7.svg
[badge:changelog-en]: https://img.shields.io/badge/English%20Changelog-2f89d7.svg
