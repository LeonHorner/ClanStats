# Releasing

ClanStats has one product version for backend and frontend, following
[Semantic Versioning](https://semver.org/).

- The Release workflow uses the shared actions of
  [Gantryline](https://github.com/LeonHorner/gantryline),
  which arrive as pull requests when they change.
- Versions are derived by semantic-release from the Conventional Commit titles
  of the squash commits on `main`: `fix` → patch, `feat` → minor, `!` or a
  `BREAKING CHANGE:` footer → major.
- A release creates a Git tag `v<version>` and a GitHub Release with generated
  notes. It never commits to `main`.
- Release tags are immutable: the `release-tags` ruleset blocks deleting,
  moving and force-pushing `v*` tags. Never push a `v*` tag by hand; see
  [repository settings](development.md#repository-settings).
- A release adds the version (`<version>`, without `v`) and, unless it is a
  beta, `latest` as tags to the container images that CI published for the
  released commit, before the release is published. It waits while the
  CI is running on that commit and is refused if the CI fails.
- Merging pull requests does not disturb a running release: it belongs to the
  commit it was started for.
- Releases are started manually by the repository owner: **Actions → Release →
  Run workflow** on `main`. Other users with write access cannot release.
- The inputs of the workflow approve the size of the release and choose the
  channel:

  | Input | Default | Effect |
  |---|---|---|
  | `channel` | `stable` | `stable` publishes a release; `beta` publishes a [beta](#betas) |
  | `allow_minor` | on | Without it, a minor release is refused |
  | `allow_major` | off | Without it, a major release is refused |

  Patch releases are always allowed. A refused release publishes nothing: check
  why the version is higher than expected, then start the workflow again with
  the approval. The approval applies to the change since the last stable
  release, for betas too; the first release counts as the size its commits have.
- A stable release deploys the released images to production right away, through the
  Deploy workflow (see [operations](operations.md#deploying)). There is no
  further approval: starting the release is the decision. The deployment is
  refused unless exactly these images run successfully on staging, so check
  staging before releasing. The release itself (tag, notes, image tags) stays
  even if the deployment fails; fix the cause and run **Actions → Deploy →
  production** with the version.
- No stable release is published before the v1.0.0 milestone is complete; the first
  stable release is `v1.0.0`.
- Breaking changes need an uppercase `BREAKING CHANGE:` footer as the last
  paragraph of the pull request description, because the description becomes
  the squash commit body.

## Betas

A beta publishes the current `main` commit for trying it out before the stable
release:

- Its version is the one the next stable release would get, plus a number that
  counts up: `v1.1.0-beta.1`, `v1.1.0-beta.2`. Betas do not influence the
  version or the notes of the stable release, which cover everything since the
  last stable release.
- It is a GitHub pre-release, so `releases/latest` and the image tag `latest`
  stay at the last stable release.
- It is never deployed to production. It is deployed to staging right away and
  stays there until the next `main` commit is deployed; to put staging back on a
  certain beta, run **Actions → Deploy → staging** with its version.
- Running it again on the same commit is refused. To repeat a failed run, re-run
  its failed jobs.

The HTTP API version (`/api/v1`) is independent of the product version.
