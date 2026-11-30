---
name: config-sync
description: Sync local CWT config repositories under cwt/cwtools-*-config by pulling from origin and non-detached upstream remotes listed in cwt/scripts/pull_all.sh, resolving merge conflicts, and summarizing synced commits and changes. Use when updating built-in CWT configs from upstream or checking config repository sync status.
---

# CWT Config Repository Sync Workflow

Follow this workflow to synchronize local CWT config repositories under `cwt/` with `origin` and non-detached upstream remotes.

## 1. Scope and Source of Truth

Local CWT config repositories live under `cwt/cwtools-*-config` as independent Git repositories ignored by the parent plugin repository (`cwt/core/` is tracked directly by the parent repository).

Inspect `cwt/scripts/pull_all.sh` (and `cwt/README.md`) first to determine active vs. detached upstreams:

- **Non-detached repositories**: repositories with active (uncommented) `origin` and upstream pull lines in `cwt/scripts/pull_all.sh`. Pull both `origin master` and the configured upstream remote/branch (e.g., `cwtools` `master`, or `kaiser-chris` `main` for `cwtools-eu5-config`).
- **Detached repositories**: repositories whose upstream pull line is commented out in `cwt/scripts/pull_all.sh` (e.g., `cwtools-hoi4-config` and `cwtools-stellaris-config` from `cwtools/*`). Pull `origin master` only, and do **not** pull from the commented-out upstream remote.

## 2. Pre-Flight Hygiene and Execution

- **Pull-only by default**: merge updates into local `cwt/cwtools-*-config` working copies only. Do **not** push to `origin` or any upstream remote unless explicitly instructed by the maintainer.
- **Pre-flight check**: verify `git -C cwt/<repo> status --short` is clean and the repository is on its expected branch (`master`) before pulling. If any `cwt/cwtools-*-config` directory is missing locally, refer to `cwt/scripts/clone_all.sh`.
- **Per-repo execution**: prefer iterating repository by repository (`git -C cwt/<repo> fetch --all` followed by `git -C cwt/<repo> pull ...`) rather than running `cwt/scripts/pull_all.sh` blindly, so failures or merge conflicts in one repository are isolated and handled cleanly.

## 3. Conflict Resolution Guidelines

When merging upstream commits introduces conflicts:

1. Inspect both sides (`git diff --ours`, `git diff --theirs`, and `git log --merge -p`) before editing.
2. Preserve plugin-maintained adaptations while incorporating upstream game updates:
   - Keep plugin compatibility markers and issue comments (e.g., `# since chronicle v...`, issue links, declaration fallbacks).
   - Keep plugin-specific data expressions and override conventions (e.g., `$tags[...]`, `$tags_condition[...]`, `$define_reference`, `single_alias_right[...]`, `00_overrides.cwt` / `overrides.cwt`).
   - Integrate upstream game content updates (new types, triggers, effects, modifiers, enums, links, cardinality adjustments, and comment fixes).
3. Ensure no conflict markers (`<<<<<<<`, `=======`, `>>>>>>>`) remain, stage the resolved files, and complete the merge commit cleanly.

## 4. Verification and Reporting

- **Sanity check**: verify `git -C cwt/<repo> status --short` is clean across all repositories after syncing. When synced changes affect active plugin features or issues, run targeted Gradle tests with `--no-daemon --console=plain`.
- **Report summary**: always include a concise summary in the final response covering:
  - Synced repositories, already up-to-date repositories, and detached upstreams skipped.
  - Key pulled commits per updated repository (summarize or group when there are many commits rather than listing all).
  - Scope of changed files or config areas.
  - Any merge conflicts encountered, how they were resolved, and any verification run.
