---
name: issue-triage
description: Triage GitHub issues, CI failures (test flakiness or build regressions), and ad-hoc user feedback; classify compatibility vs regression labels, diagnose PSI/CWT/platform root causes, add Issue<N>Test regression suites when warranted, and archive non-trivial maintainer case notes. Use when investigating, reproducing, fixing, or documenting a GitHub issue, CI failure, or ad-hoc user report.
---

# Paradox Chronicle Issue and Failure Triage Workflow

Follow this workflow when investigating, reproducing, fixing, and documenting GitHub issues, CI failures, and ad-hoc user feedback.

## 1. Canonical Language, Triage, and Labels

- **Canonical language**: write public issues, PRs, commits, and public replies in standard technical **English** by default. Switch to Chinese only when mirroring a Chinese-speaking reporter or discussing Chinese-specific features. Write Kotlin regression test KDoc (`Issue<N>Test`) in **Simplified Chinese** per `documents/notes/guidelines/writing.md` and `documents/notes/guidelines/testing.md`.
- **Initial triage**: distinguish actionable plugin bugs from upstream game-engine limitations, user misconfigurations, or duplicate reports before editing code.
- **Label classification**:
  - `regression`: breakage of previously working plugin behavior caused by recent repository changes.
  - `game-compatibility`: breakage or drift triggered by an upstream Paradox game or engine update.
  - `ide-compatibility`: breakage or deprecation triggered by an IntelliJ Platform, EAP, or Kotlin upgrade.
  - `game:<id>`: apply only when strongly tied to that game's engine behavior or game-specific config semantics, not when a game is merely an incidental reproducer.
  - `config-system`: reserve for CWT config schemas, matching, and resolution. File syntax, folding, or presentation issues belong to `language-infrastructure`, `language-features`, or `ui`.
  - `bug` + `enhancement`: pair when a fix also expands infrastructure capability.

## 2. Diagnosis and Reproduction

- Re-read the full GitHub issue page (`gh issue view <N> --comments`) so labels, attachments, and comments are not missed.
- Use `intellij` and `intellij-index` MCP tools first to trace PSI elements, CWT configs, references, inspections, and existing regression tests.
- For game-compatibility issues, verify the upstream game syntax, encoding, or structure before designing a fix.
- For complex or recurring issues (indexing races, SOFs, cache inconsistencies, freezes), check related notes in `documents/notes/issues.md` and `documents/notes/issues/`.
- For ad-hoc user feedback, capture concrete reproduction steps, affected files, logs, or screenshots before editing code.
- For CI failures, fetch actual logs (`gh run list --branch <branch> --limit 5` and `gh run view <run-id> --log-failed`) before hypothesizing.
- Separate runner or network volatility from real code races. For suspected flakiness, rerun cleanly (`./gradlew cleanTest test --tests "<TestClass>" --rerun-tasks --no-build-cache --no-daemon --console=plain`), quoting `-P...` arguments on Windows PowerShell.

## 3. Regression Tests and Fixtures

Add dedicated regression coverage when an issue warrants deterministic reproduction, following `documents/notes/guidelines/testing.md`:

- **Test class**: place under `src/test/kotlin/icu/windea/pls/test/issues/Issue<N>Test.kt` using JUnit4 (`BasePlatformTestCase` + `ChronicleTestScope`).
  - Write KDoc in **Simplified Chinese** (aligned with `features.XxxTest`).
  - Opening sentence: `[#<N>](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/<N>) 的回归测试。`
  - Body: problem summary, cause analysis, and solution.
  - Trailing `@see` references with `fullQualifiedName` pointing to key code locations.
- **Test data**: place fixtures under `src/test/testData/issues/<N>/` (or `<N>_<shortTopic>/`) with a short `README.md` linking the issue and `Issue<N>Test`.
  - Keep local test configs inside subdirectories of `.config/` (e.g., `.config/core/`, `.config/stellaris/`).
  - For binary fixtures (e.g., `.dds`, `.tga`, `.png`), chain `myFixture.copyFileToProject(...).injectFileInfo(...)` directly.
- **Verification**:

```bash
./gradlew test --tests "icu.windea.pls.test.issues.Issue<N>Test" --no-daemon --console=plain
```

## 4. Maintainer Archive and Closure

- **Issue case note**: for non-trivial diagnostics or reusable lessons, add a Chinese note in `documents/notes/issues/` and link it in `documents/notes/issues.md`. Follow maintainer note and Markdown layout rules in `documents/notes/guidelines/writing.md`.
- **Solutions**: once a stable root cause is confirmed, update `documents/notes/solutions/` and `documents/notes/solutions.md` as needed. Record only project code, config, or build facts.
- **Commits**: keep commits focused (fix, regression test, docs/changelog), referencing `(#<N>)` or using `Fixes: #N` / `Closes: #N` when auto-closing.
- **Local boundaries**: keep execution local (investigation, fixes, tests, notes, local commits). Do not push commits, edit GitHub labels, post comments, or close issues unless explicitly requested.
- **Public replies**: when asked to draft or post a reply, keep it concise, objective, and technical, linking deterministic artifacts (commits, PRs, `Issue<N>Test.kt`, or notes). Optionally translate the regression test KDoc body (excluding the opening `<link> 的回归测试。` sentence and trailing `参见：` / `@see` lines) into the reporter's language.
