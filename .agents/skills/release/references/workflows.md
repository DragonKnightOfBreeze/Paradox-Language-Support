# Release Workflows and Safety Guards

## Dispatching `.github/workflows/release-github.yml`

```bash
# Pre-release (force-moves an existing pre-release tag and publishes immediately)
gh workflow run release-github.yml \
  --ref <branch> \
  -f tag=v<version>-dev \
  -f prerelease=true \
  -f run_checks=true

# Stable release (creates a Draft release on master)
gh workflow run release-github.yml \
  --ref master \
  -f tag=v<version> \
  -f prerelease=false \
  -f run_checks=true
```

Pass `-f extra_notes="..."` to append extra Markdown to the release body.

## Safety Guards in `release-github.yml`

- `prerelease=true`: force-moves the tag (`git tag -fa`), sets `roadmapRef` to `${GITHUB_REF_NAME}`, and publishes immediately (`draft=false`).
- `prerelease=false`: sets `roadmapRef` to `$TAG`, creates a **Draft** release (`draft=true`), and refuses to overwrite a published stable release or hijack an existing pre-release tag.

## Marketplace Publishing (`.github/workflows/release.yml`)

After inspecting the generated Draft release, ZIP artifact, and release notes on GitHub, the maintainer manually clicks **Publish release**. Publishing a non-prerelease, non-draft release triggers `release.yml`, which checks out the release tag, runs `./gradlew publishPlugin`, uploads artifacts if needed, and closes the matching milestone (`v<version>`).
