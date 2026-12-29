---
name: release
description: Prepare, verify, and execute Paradox Chronicle pre-releases and stable releases, including CHANGELOG/roadmap alignment, release notes preview, decoupled GitHub/Marketplace workflows, and post-release hygiene. Use when preparing a release, cutting a hotfix, previewing release notes, or triggering release workflows.
---

# Paradox Chronicle Release Workflow

Follow this SOP when preparing a pre-release, stable release, or hotfix.

- [Workflow dispatch commands and safety guards](references/workflows.md)

## 1. Pre-Flight Alignment

- **`gradle.properties`**: verify `pluginVersion` (strip `-dev` for stable releases, keep `-dev` for pre-releases), `pluginSinceBuild`, and `platformVersion`.
- **`CHANGELOG.md` & `CHANGELOG_zh.md`**: update both files using `.agents/skills/changelog/SKILL.md` and `documents/notes/guidelines/writing.md` (use `## <version> - YYYY-MM-DD` for stable releases, and keep `## <version>` without `-dev` for pre-releases).
- **Roadmap & ADRs**: update `documents/notes/roadmap/v<version>.md` and `documents/notes/roadmap.md`, and ensure major release decisions are recorded under `documents/notes/adr/` and indexed in `documents/notes/adr.md`.

## 2. Local Preview

Do **not** run full `./gradlew check` or `./gradlew verifyPlugin` locally as a release gate. CI runs both in GitHub Actions. Preview release notes locally with `--no-daemon --console=plain` (quote `-P...` arguments containing dots on Windows PowerShell):

```bash
./gradlew generateReleaseNotes "-PreleaseVersion=<version>" "-ProadmapRef=<tag-or-branch>" "-PoutputFile=build/release-notes.md" --no-daemon --console=plain
```

Use targeted `--tests` or `compileKotlin compileTestKotlin` for last-minute edits, and `buildPlugin` only when checking ZIP packaging layout.

## 3. Branching, CI Gate, and Release Execution

- **Feature/minor releases**: develop on `dev/<version>-dev` and merge into `master` via PR once `Build` CI passes.
- **Hotfixes**: branch `dev/<version>` from `master` and merge focused changes back into `master` via PR.
- **Stable ordering**: merge `gradle.properties`, `CHANGELOG.md`, `CHANGELOG_zh.md`, and `roadmap/` updates into `master` **before** dispatching `release-github.yml`. Never force-push `master`.
- **Closed-loop execution**: confirm the target commit's `Build` workflow (`build.yml`) has completed with `success` before dispatching a stable release, then watch the dispatched `release-github.yml` run to completion (foreground `gh run watch` or background monitoring) and verify the generated release notes and ZIP artifact before publishing the Draft release.

## 4. Post-Release Hygiene

- Do not assume a fixed linear next version number.
- After a hotfix, merge or fast-forward `master` back into active `dev/*` branches.
- Keep an `## Unreleased` heading at the top of both `CHANGELOG.md` and `CHANGELOG_zh.md`.
- Only after the maintainer confirms `<next>`, create or fast-forward `dev/<next>-dev`, bump `pluginVersion` to `<next>-dev`, and initialize `documents/notes/roadmap/v<next>.md`.
