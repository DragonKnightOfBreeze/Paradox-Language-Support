---
name: grammar-kit-codegen
description: Regenerate JFlex lexers and Grammar-Kit BNF parsers into src/main/gen, clean stale generated files, and verify compilation and parsing snapshots. Use when modifying .flex or .bnf grammar files or troubleshooting generated lexer/parser/PSI sources.
---

# Grammar-Kit and JFlex Codegen Workflow

This repository generates lexers and parsers for Paradox Script, Paradox Localisation, Paradox CSV, and CWT into `src/main/gen/`.

- [Named tasks and standalone CLI](references/tasks.md)

## 1. Run Targeted Tasks

Run only the named Gradle task(s) matching the modified `.flex` or `.bnf` files with `--no-daemon --console=plain`:

```bash
./gradlew generateParadoxLocalisationLexer generateParadoxLocalisationParser --no-daemon --console=plain
```

Never invoke the unconfigured default `generateLexer` or `generateParser` tasks directly.

## 2. Clean Up and Verify

1. **Stale files**: `purgeOldFiles` is disabled in `build.gradle.kts`, so inspect `git status src/main/gen/` after renaming or deleting rules, PSI types, or lexers, and remove orphaned files manually.
2. **Isolate churn**: inspect `git diff src/main/gen/` and revert accidental regeneration noise in untouched languages.
3. **Verify**: run `./gradlew compileKotlin compileTestKotlin --no-daemon --console=plain` when PSI signatures or `ElementTypes` change, then run the affected `*ParsingTest` (snapshots under `src/test/testData/<lang>/syntax/`) and related regression tests.
