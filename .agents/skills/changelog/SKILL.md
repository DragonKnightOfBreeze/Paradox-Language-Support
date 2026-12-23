---
name: changelog
description: Draft and finalize bilingual changelogs in CHANGELOG.md and CHANGELOG_zh.md from commits, maintainer notes, and roadmaps since the previous release tag, covering both ## Unreleased drafts and finalized version headings. Use when updating changelogs, summarizing commits for a release, or preparing bilingual release notes.
---

# Paradox Chronicle Bilingual Changelog Workflow

Follow this workflow to draft, update, or finalize `CHANGELOG.md` (English) and `CHANGELOG_zh.md` (Simplified Chinese) from repository history and maintainer records.

## 1. Conventions

Follow the changelog section of `documents/notes/guidelines/writing.md` and domain terminology in `documents/design/terminology-overview.md`:

- Keep matching single-language entries in `CHANGELOG.md` (English) and `CHANGELOG_zh.md` (Simplified Chinese), with `#2f89d7` language switcher badges at the top.
- Prioritize user-facing features, compatibility updates, perceptible performance improvements, and bug fixes.
- Summarize meaningful engineering governance changes concisely without listing private symbol churn.
- Write a single flat task list under `## Unreleased`, `## <version>`, or `## <version> - YYYY-MM-DD`, using bare imperative verbs in English and concise verb-object phrases in Chinese.
- Wrap identifiers, paths, and config keys in backticks, and place Issue links at the end as `([#N](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/N))`.
- Keep unrelated changes as separate items, and leave `documents/changelogs/` untouched.

## 2. Collect Commits and Context

1. List release tags to find the baseline `<prev-tag>`:

```bash
git tag --sort=-creatordate --list "v*"
```

2. Inspect non-merge commits since `<prev-tag>`:

```bash
git log <prev-tag>..HEAD --no-merges --format="%h %s%n%b---"
```

3. Cross-reference maintainer notes linked via `Ref:` trailers (`documents/notes/adr/`, `documents/notes/solutions/`, `documents/notes/issues/`, `documents/notes/analysis/`) and `documents/notes/roadmap/v<version>.md` to confirm scope and Issue links.

## 3. Update Both Files

- **Incremental draft**: update `## Unreleased` or the active `## <version>` (without a date or `-dev` suffix) synchronously in both files, marking landed work with `- [x] ` and pending items with `- [ ] `.
- **Release finalization**: move shipped items under `## <version> - YYYY-MM-DD` (stable) or `## <version>` (pre-release) with `- [x] `, keep `## Unreleased` at the top, and ensure both files share matching entries in the same order.

## 4. Verify Output

1. Optionally validate Issue links and heading dates:

```bash
python scripts/util/cleanup_changelog.py --check --file CHANGELOG.md
python scripts/util/cleanup_changelog.py --check --file CHANGELOG_zh.md
```

2. Preview the bilingual release notes (quote `-P...` arguments containing dots on Windows PowerShell):

```bash
./gradlew generateReleaseNotes "-PreleaseVersion=<version>" --no-daemon --console=plain
```

Confirm that `## Release Notes` renders matching English and Chinese sections in order. For full release alignment, see `.agents/skills/release/SKILL.md`.
