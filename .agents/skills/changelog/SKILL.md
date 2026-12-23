---
name: changelog
description: Draft and finalize bilingual changelogs in CHANGELOG.md and CHANGELOG_zh.md from commits, maintainer notes, and roadmaps since the previous release tag, covering both ## Unreleased drafts and finalized version headings. Use when updating changelogs, summarizing commits for a release, or preparing bilingual release notes.
---

<!-- TODO [review] 3.1.2 SKILL 文档应作为使用指南，而非一并记载不明显的踩坑笔记、不重要的实现细节等；这些内容如需保留，应放到单独的“参考笔记”中。 -->
<!-- TODO [review] 3.1.2 同样的，避免记录历史性更改，以及过度的实现细节。 -->
# Paradox Chronicle Bilingual Changelog Workflow

Follow this workflow to draft, update, or finalize `CHANGELOG.md` (English) and `CHANGELOG_zh.md` (Simplified Chinese) from repository history and maintainer records.

## 1. Authoring Rules and Boundaries

Read the changelog section in `documents/notes/guidelines/writing.md` and domain terminology in `documents/design/terminology-overview.md` before editing:

- **Dual single-language files**: maintain pure English entries in `CHANGELOG.md` and matching pure Simplified Chinese entries in `CHANGELOG_zh.md` with `#2f89d7` language switcher badges at the top. Never write `中文 / English` slash-mixed lines.
- **Dual-track selection for mod developers**:
  - Prioritize user-facing features, game/IDE compatibility adaptations, perceptible performance optimizations, and bug fixes.
  - Distill internal engineering work (tests, CI/workflows, build pipeline, refactoring, code cleanup) into concise, user- or contributor-meaningful summaries without leaking private internal symbol churn.
- **Imperative phrasing & `Markdown It`**:
  - Start English items with bare imperative verbs (`Fix ...`, `Support ...`, `Improve ...`, `Remove ...`), using `localisation` (British spelling) and `config` (instead of `rule`).
  - Start Chinese items with concise verb-object phrases (`修复……`, `支持……`, `优化……`, `移除……`).
  - Wrap symbols, file names, paths, config keys, and snippets in backticks; place Issue links at the end as `([#N](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/N))`.
- **Flat structure & independent granularity**:
  - Keep a single flat task list under `## Unreleased`, `## <version>`, or `## <version> - YYYY-MM-DD`. Never add `### Fix` / `### Feature` / `### Improvement` subheadings.
  - Do not merge unrelated small updates arbitrarily or group unrelated fixes under a generic catch-all line unless genuinely trivial housekeeping remains.
  - Never use `[tag] [topic]` prefixes or `HIDDEN` markers, and leave historical archives under `documents/changelogs/` untouched.

## 2. Collect Commits and Context Since the Previous Release Tag

1. Locate the previous release tag (excluding current `-dev` tags when summarizing an entire release cycle, or using the latest tag for incremental updates):

```bash
git tag --sort=-creatordate --list "v*"
```

2. Inspect non-merge commits from `<prev-tag>` to `HEAD`:

```bash
git log <prev-tag>..HEAD --no-merges --format="%h %s%n%b---"
```

3. Cross-reference related context before drafting entries:
   - Inspect maintainer notes linked via `Ref:` trailers (`documents/notes/adr/`, `documents/notes/solutions/`, `documents/notes/issues/`, `documents/notes/analysis/`).
   - Inspect `documents/notes/roadmap/v<version>.md` to verify completed scope, issue references (`#N`), and accurate user-facing wording.

## 3. Update `CHANGELOG.md` and `CHANGELOG_zh.md`

Choose the mode matching the current task:

- **Incremental draft (`## Unreleased` or active `## <version>`)**:
  - Add or update entries synchronously in both `CHANGELOG.md` and `CHANGELOG_zh.md` using `- [x] ` for landed items and `- [ ] ` for planned/pending items.
  - Keep `## <version>` without a date or `-dev` suffix while the version is still in development (remember that `ChangelogSupport.kt` drops `- [ ] ` lines from Marketplace `changeNotes` while preserving them in GitHub Release Notes).
- **Release finalization (`## <version> - YYYY-MM-DD`)**:
  - Consolidate shipped items under `## <version> - YYYY-MM-DD` (stable) or `## <version>` (pre-release), ensure all shipped items use `- [x] `, and retain `## Unreleased` at the top for incoming work.
  - Ensure `CHANGELOG.md` and `CHANGELOG_zh.md` contain matching entry sets in consistent order.

## 4. Verify Rendering and Formatting

1. Optionally check Issue links and heading dates:

```bash
python scripts/util/cleanup_changelog.py --check --file CHANGELOG.md
python scripts/util/cleanup_changelog.py --check --file CHANGELOG_zh.md
```

2. Preview the bilingual GitHub Release Notes output (on Windows PowerShell, quote `-P...` arguments containing dots):

```bash
./gradlew generateReleaseNotes "-PreleaseVersion=<version>" --no-daemon --console=plain
```

Confirm that `## Release Notes` renders `**Update notes:**` (English) followed by `**更新说明：**` (Chinese) without `###` subheadings.
