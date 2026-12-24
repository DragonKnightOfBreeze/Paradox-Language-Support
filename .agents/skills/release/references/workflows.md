# Release Workflows and Safety Guards

## Pre-Dispatch CI Verification and Watching

For stable releases, confirm the target commit has a completed, successful `Build` run before dispatching `release-github.yml`:

```bash
# 1. Verify Build CI status on the target commit (stable release gate)
gh run list --commit "$(git rev-parse master)" --workflow build.yml --json status,conclusion,databaseId,url

# 2. Dispatch release-github.yml (see commands below), then watch it to completion
gh run list --workflow release-github.yml --limit 5 --json databaseId,status,conclusion,headBranch,url
gh run watch <run-id> --exit-status
```

## Dispatching `.github/workflows/release-github.yml`

```bash
# Pre-release (force-moves an existing pre-release tag and publishes immediately)
gh workflow run release-github.yml \
  --ref <branch> \
  -f tag=v<version>-dev \
  -f prerelease=true \
  -f run_checks=true

# Stable release (verifies Build CI passed, skips duplicate check/verifyPlugin, creates a Draft release on master)
gh workflow run release-github.yml \
  --ref master \
  -f tag=v<version> \
  -f prerelease=false
```

Pass `-f extra_notes="..."` to append extra Markdown to the release body.

## Safety Guards in `release-github.yml`

- `prerelease=true`: force-moves the tag (`git tag -fa`), sets `roadmapRef` to `${GITHUB_REF_NAME}`, runs `./gradlew check -Dchronicle.test.include.local.env=false` when `run_checks=true` (skipping `verifyPlugin`), and publishes immediately (`draft=false`).
- `prerelease=false`: verifies that `build.yml` has a completed `success` run for `github.sha`, skips duplicate `check` and `verifyPlugin` runs, packages via `./gradlew buildPlugin`, sets `roadmapRef` to `$TAG`, creates a **Draft** release (`draft=true`), and refuses to overwrite a published stable release or hijack an existing pre-release tag.

## Marketplace Publishing (`.github/workflows/release.yml`)

After watching `release-github.yml` succeed and inspecting the generated Draft release, ZIP artifact, and release notes on GitHub, the maintainer manually clicks **Publish release**. Publishing a non-prerelease, non-draft release triggers `release.yml`, which checks out the release tag, runs `./gradlew publishPlugin`, uploads artifacts if needed, and closes the matching milestone (`v<version>`).
