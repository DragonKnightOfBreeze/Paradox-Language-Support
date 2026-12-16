# Guidance to the Paradox Chronicle

## Overview

This repository contains **Paradox Chronicle** (formerly **Paradox Language Support**), the IntelliJ IDEA plugin designed for mod developers of Paradox Interactive games.

At the narrative level, this plugin symbolizes the book also titled **Paradox Chronicle**. While playing on the double meaning of **Chronicle** and **Prophecy Book**, it is, indeed, also the guide book, to the paradox universe.

Given the large codebase (over 120k lines of Kotlin production code) and high complexity (platform & domain & architecture), make this project a challenging undertaking.

As you embark on this journey, keep serious, cautious, and curious.

## Project quick orientation

### What the plugin supports

Following custom languages are supported by the plugin:
- Paradox Script (`PARADOX_SCRIPT`, mainly `*.txt`) - used for providing game data and writing game logic.
- Paradox Localisation (`PARADOX_LOCALISATION`, `*.yml`) - used for providing i18n text.
- Paradox CSV (`PARADOX_CSV`, `*.csv`) - used for describing table data.
- CWT (`CWT`, `*.cwt`) - used for writing CWT config files that drive semantics (completion, inspections, navigation, docs, etc.).

In addition to language features, the plugin also includes:
- Image support (e.g., DDS, TGA) with optional tool-based rendering and conversion.
- Tool integrations (e.g., texconv, ImageMagick, Tiger lint, Translation plugin).
- AI integration focused on localisation translation and polishing workflows.
- An internal extension point architecture (`icu.windea.pls.ep`).
- An internal code injection subsystem (`icu.windea.pls.inject`).

### Key points

- The plugin is written in Kotlin and PSI-based (not LSP-based).
- Many language features are powered by the config system based on CWT config files.
- The relationship between Paradox Script files and CWT config files is roughly like JSON vs JSON Schema.

### Project structure

- `README.md` and `README_zh.md`: overview and usage for this project.
- `CONTRIBUTING.md`: guidance for external contributors.
- `AGENTS.md`: guidance for agents.
- `.agents/`: agent workflow files (e.g., commands, skills).
- `cwt/`: CWT config directories (core and per-game repositories, see `cwt/README.md`).
- `docs/`: end-user reference documentation (see `docs/README.md` and `docs/README_zh.md`).
- `documents/`: maintainer documentation (see `documents/README.md` and `documents/README_zh.md`).
- `src/main/kotlin/`, `src/main/java/`, `src/main/resources/`: plugin source.
- `src/test/kotlin/`, `src/test/java/`, `src/test/resources/`, `src/test/testData/`: tests and test data.
- `src/jmh/kotlin/`: JMH micro benchmarks.
- `src/main/resources/META-INF/plugin.xml`: plugin entry (registrations are split into `META-INF/chronicle-*.xml`).

## Setup and build commands

This project uses Gradle and the IntelliJ Platform Gradle Plugin (JDK 25 + Gradle wrapper).

### Common commands

- Build the plugin ZIP: `./gradlew buildPlugin --no-daemon --console=plain`
- Run targeted tests: `./gradlew test --tests "<fully.qualified.TestClass>" --no-daemon --console=plain`
- Run tests by keyword: `./gradlew test --tests "*SomeKeyword*" --no-daemon --console=plain`
- Enable optional assume-gated tests (e.g., `-Dchronicle.test.include.local.env=true`, also supports `ai`, `remote`, `config.generator`, `external.tools`, `all`)
- Run JMH micro benchmarks: `./gradlew benchmark --no-daemon --console=plain` (optional: `--benchmarks=<pattern>`)
- Generate JMH benchmark reports: `./gradlew benchmarkReport --no-daemon --console=plain`

Avoid running the full `./gradlew test` suite casually during iterative development, as it takes tens of minutes.

### Generating lexers and parsers (Grammar-Kit & JFlex)

- Use the registered Gradle tasks in `build.gradle.kts` directly from the CLI:
  - `./gradlew generateGrammars --no-daemon --console=plain` - generate all lexers and parsers.
  - `./gradlew generateLexers --no-daemon --console=plain` - generate all lexers only.
  - `./gradlew generateParsers --no-daemon --console=plain` - generate all parsers only.
- Do not invoke the unconfigured default `generateLexer` / `generateParser` tasks directly (they fail without a single `sourceFile`).
- Alternative standalone JFlex CLI: `java -jar jflex-1.10.17.jar --skel idea-flex.skeleton -d src/main/gen/<package_dir> <flex_file_path>`.

### Gradle execution

- Run Gradle tasks directly through your built-in shell with `--no-daemon --console=plain` and a bounded timeout.
- Always pass `--no-daemon`, because default daemon mode lets the daemon inherit stdout/stderr and makes the shell appear to hang after the task finishes.
- Confirm results via `build/test-results/**/*.xml` and `build/reports/**` rather than treating a shell timeout alone as failure.
- When diagnosing a suspected hang, inspect existing Gradle and Java processes first, clean up only daemons spawned during diagnosis, and never terminate unrelated processes or leave child processes holding stdout/stderr.

### CWT config repositories

- Local config repos live under `cwt/<repoDir>`, with helper scripts in `cwt/scripts/`.
- The plugin bundles configs under `config/<gameTypeId>`. When absent (e.g., in CI), Gradle downloads archives into `build/generated/cwt/<repoDir>`.

## Documentation and routing

### Lifecycle and scope

- Maintainer documents under `documents/` are primarily in Simplified Chinese with English lowercase `kebab-case` paths, while end-user reference manuals live under `docs/` (EN/ZH).
- Documents under `documents/` follow lifecycle and authority rather than authorship:
  - Living specifications (`documents/design/`, and living trackers under `documents/notes/` such as `guidelines*`, `roadmap*`, `proposals*`, `ideas.md`, `cheatsheet.md`).
  - Immutable archives (`documents/notes/` under `adr/`, `issues/`, `solutions/`, `analysis/`, `evaluations/`, `reports/`), which are sealed point-in-time snapshots and should not be rewritten merely for routine code renames.
- Do not load `documents/` or `docs/` wholesale into context. Read only the specific documents triggered by your current task.

### Required reading by task

- Before writing or modifying code, comments, commit messages, or docs: read relevant sections of `documents/notes/guidelines.md` (covering module boundaries, `Service`/`Manager`/`Util` layering, naming, imports, KDoc, caching, indexing, and formatting).
- Before writing or debugging non-trivial tests or JMH benchmarks: read `documents/notes/guidelines/testing.md` or `documents/notes/guidelines/benchmarking.md`.
- When touching domain terminology, inspection or intention messages, icons, colors, or user-facing docs: read `documents/design/terminology-overview.md` and `documents/design/terminology.md` (e.g., refer to CWT configs as `config`/`规则` instead of `rule`), and consult `documents/design/icon-design.md` or `documents/design/color-scheme.md` when applicable.
- When working on CWT configs, Paradox Script syntax, or language semantics: consult `docs/en/config.md`, `docs/en/ref-syntax.md`, `docs/en/ref-config-format.md`, `cwt/`, and fixtures under `src/test/testData/`.
- When investigating architecture, historical decisions, open design questions, or known bugs and workarounds: read `documents/README.md` to locate the relevant spec in `documents/design/` or note under `documents/notes/` (`ideas.md`, `roadmap.md`, `proposals.md`, `adr.md`, `issues.md`, `solutions.md`, `analysis.md`, `evaluations.md`, `reports.md`).

## Architecture and conventions

### Testing quick pointers

- Tests use JUnit4 and the IntelliJ Platform test framework (e.g., `BasePlatformTestCase`, `ParsingTestCase`).
- Mix in `ChronicleTestScope` via interface composition only when file/root injection or config group initialization is needed (pure CWT syntax tests generally do not need it).
- Follow a one-to-one or many-to-one mapping between `@Test` methods and test points, except for symmetric round-trips and controlled matrix tests (use `MatrixFailureCollector` / `collectMatrixFailures` under `icu.windea.pls.test`).
- Add `@see <TestTarget>` in test KDoc only when targeting one or a few named classes or objects, rather than top-level Kotlin extension files.
- Test data lives under `src/test/testData/`. Local test configs inside `.config/` must sit in subdirectories (e.g., `core/`, `stellaris/`), never directly under `.config/`.

### Common code patterns

- Coroutine scope: `ChronicleFacade.getCoroutineScope(...)`.
- Config group: `ChronicleFacade.getConfigGroup(...)`.
- Settings, options, and capabilities: follow `...Settings` (platform service), `...Options` (immutable data class), and `ChronicleCapabilities`.
- Data formats: handle structured data formats (e.g., JSON, Markdown) through `JsonService`, `MarkdownService`, etc., rather than bypassing them.
- Config context and matched configs: `ParadoxConfigManager.getConfigContext(element)` and `ParadoxConfigManager.getConfigs(element, options)`.
- Query and select APIs: e.g., `icu.windea.pls.config.select`, `icu.windea.pls.lang.select`, `ParadoxDefinitionSearch` (and sibling `Paradox...Search` classes).
- Reuse before reinventing: search existing extensions (e.g., in `icu.windea.pls.core`), components (e.g., `AntMatcher`, `QuotePattern`, `ProcessExecutor`), utilities (e.g., `Caches`, `RecursionGuard` in `icu.windea.pls.core.util`), services, managers, and EPs.

### IntelliJ plugin specifics

- Many registrations live under `src/main/resources/META-INF/chronicle-*.xml` included by `plugin.xml`.
- Optional dependencies (enabled only when present): e.g., JSON, Markdown, Diagrams (Ultimate), Translation plugin.

## Agent instructions

### Skills

- `issue-triage` (`.agents/skills/issue-triage/SKILL.md`): triage GitHub issues, CI failures (test flakiness or build regressions), and ad-hoc user feedback.
- `release` (`.agents/skills/release/SKILL.md`): prepare, verify, and execute pre-releases and stable releases.
- `grammar-kit-codegen` (`.agents/skills/grammar-kit-codegen/SKILL.md`): regenerate JFlex lexers and Grammar-Kit parsers.
- `config-sync` (`.agents/skills/config-sync/SKILL.md`): sync built-in CWT config repositories from upstream.
- `mcp-sync` (`.agents/skills/mcp-sync/SKILL.md`): synchronize project MCP server declarations across agent CLIs.

### Be smart and lovely

- Keep serious, cautious, and curious.
- Keep changes minimal and localized.
- Prioritize consistency over generic external idioms or clever reinventions:
  - Inspect sibling implementations, tests, and surrounding docs first.
  - Keep conceptual consistency across code, comments, documents, and design discussions.
- Add or update tests when necessary and feasible, and run inspections or targeted tests before next steps.
- Add or update related comments and documents when necessary, especially for changelog, roadmap, and ADRs.

### Communication

- Communicate in Chinese or English matching the conversation (usually Chinese).
- Start from `###` (H3) in conversational responses when headings are needed (not for standalone documents).

### Writing

- Follow comment, document, commit, naming, and terminology rules in `documents/notes/guidelines.md`.
- In Markdown prose, never wrap paragraphs mid-sentence just to limit line length, and break lines only after a colon, semicolon, or period when needed.
- Keep ending punctuation consistent across every item in a multi-line list (either end every item with a period, or omit it on all items).
- Keep commit messages concise with optional bracketed tags (e.g., `[fix]`, `[refactor/match]`) or brief summaries (e.g., `Minor updates`), format symbols/files/snippets in backticks, link code or notes instead of long commit bodies, and place related issue/PR/commit references at the end (e.g., `(#468)`).

## Tooling preferences

### General operations

- Use built-in file tools for plain file reads, writes, edits, and patches rather than running shell commands for routine file I/O.
- Whenever an MCP server provides a capability suited to the task, ensure you use MCP rather than falling back to plain text search or shell commands.

### MCP priority and discovery

- Treat both directly declared tools and deferred, on-demand, or client-prefixed servers listed in your environment manifest as mounted and callable.
- Always inspect your environment MCP manifest and resolve on-demand tools through the runtime dispatcher before assuming an MCP capability is absent.
- Core MCP roles (apply the same priority to any additional MCP servers mounted in the future):
  - `intellij-index` (or semantic index MCP): code navigation, symbol/reference/implementation search, type hierarchies, library/JDK/IntelliJ SDK source inspection, code inspections, and safe refactoring.
  - `intellij` (or IDE MCP): IDE-driven actions, run configurations, and editor/project state queries.
  - `context7` (or documentation MCP): up-to-date library and SDK documentation lookup.

### Search and navigation

- Because this is a PSI-heavy Kotlin codebase built on inheritance hierarchies, extension functions, and external IntelliJ Platform APIs, plain text search (`grep`, `rg`) and shell inspection commands miss symbol semantics and SDK/library sources.
- Ensure you use MCP tools first for symbol declarations, usages, implementations, overrides, type hierarchies, library sources, and structured code search.
- Fall back to built-in plain text search (never shell `Get-Content` or `Select-String`) only when targeting unambiguous literals, exact file names, or non-code text (e.g., `.md`, `.properties`, raw config text), or after verifying that no mounted MCP fits or that the relevant MCP call failed.
- State explicitly why MCP was unavailable or insufficient whenever you fall back to plain text search for code navigation.