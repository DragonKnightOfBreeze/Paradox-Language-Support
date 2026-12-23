---
name: issue-triage
description: Triage GitHub issues, CI failures (test flakiness or build regressions), and ad-hoc user feedback; classify compatibility vs regression labels, diagnose PSI/CWT/platform root causes, add Issue<N>Test regression suites when warranted, and archive non-trivial maintainer case notes. Use when investigating, reproducing, fixing, or documenting a GitHub issue, CI failure, or ad-hoc user report.
---

# Paradox Chronicle Issue and Failure Triage Workflow

Follow this workflow when investigating, reproducing, fixing, and documenting GitHub issues, CI failures, and ad-hoc user feedback.

## 1. Canonical Language, Triage, and Label Semantics

- **Canonical language**: write public issues, PRs, commits, and public replies in standard technical **English** by default. Switch to Chinese only when mirroring a Chinese-speaking reporter or discussing Chinese-specific features (avoid mixing both languages arbitrarily in one post). Write Kotlin regression test KDoc (`Issue<N>Test`) in **Simplified Chinese** per `documents/notes/guidelines/writing.md` and `documents/notes/guidelines/testing.md`.
- **Initial triage**: distinguish actionable plugin bugs from upstream game-engine bugs/limitations, user misconfigurations, or duplicate/already-resolved reports before jumping into code changes.
- **Label classification**:
  - `regression`: self-inflicted breakage of previously working plugin behavior caused by recent code changes.
  - `game-compatibility`: breakage or drift triggered by an upstream Paradox game or engine update (e.g., Stellaris 4.6 removing BOM in `common/name_lists`, new Vic3/EU5 syntax).
  - `ide-compatibility`: breakage or deprecation triggered by an IntelliJ Platform, EAP, or Kotlin compiler/runtime upgrade.
  - `game:<id>`: apply only when strongly tied to that game's engine behavior, runtime quirks, or game-specific config semantics (e.g., EU5/Vic3 `INJECT:` rules, Stellaris 4.6 BOM change). Do not attach `game:<id>` when a specific game is only an incidental reproducer for a general plugin/CWT issue, or when a game-inspired feature is designed as general compatibility.
  - `config-system` vs CWT language: reserve `config-system` for CWT rule schemas, matching, and resolution; pure `.cwt` file syntax, folding, or presentation issues belong to `language-infrastructure` / `language-features` / `ui`.
  - `bug` + `enhancement`: may be paired when an infrastructure issue bridges defect fixing and capability expansion.

## 2. Diagnosis and Reproduction

- Re-read the full GitHub issue page at the start of the task (e.g., labels, body images or attachments, comments, etc., via `gh issue view <N> --comments`) so no extra context is missed.
- Use `intellij` and `intellij-index` MCP tools first to trace PSI elements, CWT configs, references, inspections, and existing regression tests.
- For game-compatibility issues, verify the actual upstream game syntax or file encoding/structure before designing a fix.
- For complex or hard-to-reproduce issues (e.g., indexing races, SOFs, cache inconsistencies, freezes), inspect related entries in `documents/notes/issues.md` and `documents/notes/issues/` for prior patterns.
- For ad-hoc user feedback, capture concrete reproduction steps, affected files, logs, or screenshots, then match them against existing issue patterns and notes before editing code.
- For CI failures, pull real log evidence first (e.g., `gh run list --branch <branch> --limit 5` to locate the failed run and `gh run view <run-id> --log-failed` to inspect the failed steps) instead of guessing from summaries.
- Separate runner/network/environment volatility from real code races or regressions before changing code. For suspected test flakiness or PSI/modification-tracking races, verify by rerunning consecutively with Gradle `--rerun-tasks` or `cleanTest --no-build-cache` (e.g., `./gradlew cleanTest test --tests "<TestClass>" --rerun-tasks --no-build-cache --no-daemon --console=plain`); in Windows PowerShell, quote `-P` arguments such as `"-P..."`.

## 3. Regression Tests and Fixtures (When Warranted)

Add dedicated regression coverage when an issue warrants deterministic reproduction (non-trivial bugs, parser/config regressions, or compatibility edge cases), following `documents/notes/guidelines/testing.md`:

- **Test class**: place under `src/test/kotlin/icu/windea/pls/test/issues/Issue<N>Test.kt` using JUnit4 (`BasePlatformTestCase` + `ChronicleTestScope`).
  - Write KDoc in **Simplified Chinese** (aligned with `features.XxxTest`; existing historical regression tests do not need bulk retroactive rewriting):
    - Opening sentence: `[#<N>](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/<N>) 的回归测试。`
    - Body: problem summary, cause analysis, and solution (paragraphs or lists).
    - Trailing `@see` references with `fullQualifiedName` pointing to key code locations.
- **Test data**: place fixtures under `src/test/testData/issues/<N>/` (or `<N>_<shortTopic>/`) with a short `README.md` linking the issue and `Issue<N>Test`.
  - Keep local test configs inside subdirectories of `.config/` (e.g., `.config/core/`, `.config/stellaris/`), never directly inside `.config/`.
  - When copying binary fixtures (e.g., `.dds`, `.tga`, `.png`), chain `myFixture.copyFileToProject(...).injectFileInfo(...)` directly rather than relying on a pending `markFileInfo(...)`.
- **Verification**:

```bash
./gradlew test --tests "icu.windea.pls.test.issues.Issue<N>Test" --no-daemon --console=plain
```

## 4. Maintainer Archive and Closure

- **Issue case note** (selective—only for non-trivial diagnostics, subtle parser/PSI/index bugs, or reusable lessons): add a Chinese case note in `documents/notes/issues/` and link it in `documents/notes/issues.md` (and update relevant ADRs/guidelines if rules changed). Follow the Markdown formatting rules in `AGENTS.md` and `documents/notes/guidelines/writing.md` (do not wrap lines mid-sentence to fit a line length, and use consistent ending punctuation across multi-line list items).
- **CI and reusable lessons**: once a stable root cause is confirmed, update `documents/notes/solutions/` and its index in `documents/notes/solutions.md` as needed. Record only project code, rule, or build facts; do not mix in personal device or network environment details.
- **Commits and local boundaries**: keep commits focused (e.g., fix, regression test, docs/changelog), and reference `(#<N>)` in commit summaries and PR descriptions (or `Fixes: #N` / `Closes: #N` when auto-closing). Focus execution on local investigation, fixes, tests, notes, and local commits; do not push commits, edit GitHub labels, post Issue comments, or close Issues unless explicitly instructed by the maintainer in the current task.
- **Public replies**: when explicitly requested to post a follow-up or closure reply on an Issue or PR, keep it restrained, objective, concise, and strictly technical, linking deterministic repository artifacts (e.g., pushed commits, PRs, `Issue<N>Test.kt`, or maintainer notes) without boilerplate. In addition to posting links to the regression test and maintainer notes, you may also translate the body of the regression test's KDoc (excluding the opening `<link> 的回归测试。` sentence and trailing `参见：...` / `@see ...` lines) into the language matching the reporter and attach it to the reply.
