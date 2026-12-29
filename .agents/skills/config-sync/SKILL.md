---
name: config-sync
description: Sync local CWT config repositories under cwt/cwtools-*-config by pulling from origin and non-detached upstream remotes listed in cwt/scripts/pull_all.sh, resolving merge conflicts, and summarizing synced commits and changes. Use when updating built-in CWT configs from upstream or checking config repository sync status.
---

# CWT Config Repository Sync Workflow

Synchronize local CWT config repositories under `cwt/cwtools-*-config` with `origin` and non-detached upstream remotes (`cwt/core/` is tracked directly in this repository).

## 1. Check Active Upstreams

Inspect `cwt/scripts/pull_all.sh` (and `cwt/README.md`) to distinguish active vs. detached upstreams:

- **Non-detached**: pull both `origin master` and the configured active upstream remote/branch.
- **Detached** (commented out in `cwt/scripts/pull_all.sh`): pull `origin master` only. Do not pull from the commented-out upstream remote.

## 2. Pull Per Repository

- **Pull-only by default**: do not push to `origin` or any upstream remote unless explicitly instructed.
- Verify `git -C cwt/<repo> status --short` is clean and on `master` (refer to `cwt/scripts/clone_all.sh` if a repo is missing).
- Iterate repository by repository (`git -C cwt/<repo> fetch --all` and `git -C cwt/<repo> pull ...`) so failures or conflicts stay isolated.

## 3. Resolve Conflicts

1. Inspect both sides (`git diff --ours`, `git diff --theirs`, `git log --merge -p`).
2. Keep plugin adaptations (compatibility markers, issue comments, plugin-specific expressions, `00_overrides.cwt` / `overrides.cwt`) while integrating upstream game updates.
3. Remove all conflict markers, stage resolved files, and complete the merge commit.

## 4. Verify and Summarize

- Confirm `git -C cwt/<repo> status --short` is clean across all repositories. Run targeted Gradle tests with `--no-daemon --console=plain` when synced changes affect active features or issues.
- Report synced repositories, up-to-date repositories, skipped detached upstreams, key commit groups, changed config areas, conflict resolutions, and verification results.
