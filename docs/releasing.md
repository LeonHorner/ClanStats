# Releasing

ClanStats has one product version for backend and frontend, following
[Semantic Versioning](https://semver.org/).

- Versions are derived by semantic-release from the Conventional Commit titles
  of the squash commits on `main`: `fix` → patch, `feat` → minor, `!` or a
  `BREAKING CHANGE:` footer → major.
- A release creates a Git tag `v<version>` and a GitHub Release with generated
  notes. It never commits to `main`.
- Release tags are immutable: the `release-tags` ruleset blocks deleting,
  moving and force-pushing `v*` tags. Never push a `v*` tag by hand; see
  [repository settings](development.md#repository-settings).
- A release adds the version (`<version>`, without `v`) and `latest` as tags to
  the container images that CI published for the released commit. Start a release only after
  CI on that commit has passed, otherwise its images do not exist yet and the
  release workflow fails at that step.
- Releases are started manually by a maintainer: **Actions → Release → Run
  workflow** on `main`.
- No release is published before the v1.0.0 milestone is complete; the first
  release is `v1.0.0`.
- Breaking changes need an uppercase `BREAKING CHANGE:` footer as the last
  paragraph of the pull request description, because the description becomes
  the squash commit body.

The HTTP API version (`/api/v1`) is independent of the product version.
