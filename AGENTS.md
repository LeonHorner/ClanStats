# Agent instructions

## Project overview

ClanStats collects Clash of Clans data, derives clan and player statistics and
serves them through a versioned HTTP API and an Angular web application. Read
[architecture](docs/architecture.md) before structural changes and
[development](docs/development.md) for setup and commands.

## Repository map

- `backend/`: Java 25 / Spring Boot. Package root `app.clanstats`; Flyway
  migrations in `src/main/resources/db/migration`.
- `frontend/`: Angular with server-side rendering.
- `deploy/`: production deployment configuration.
- `api/openapi.json`: the committed OpenAPI contract of `/api/v1`.
- `docs/`: architecture, development, operations and release documentation.
- `compose.yaml`: local development services.

## Skills

Use the skills that match the work. Start every issue with
[implement-issue](.agents/skills/implement-issue/SKILL.md).

| Skill | Use it when |
|---|---|
| [implement-issue](.agents/skills/implement-issue/SKILL.md) | implementing an issue, feature or bug fix (test-driven workflow and self-review) |
| [testing](.agents/skills/testing/SKILL.md) | writing or reviewing tests |
| [quality-check](.agents/skills/quality-check/SKILL.md) | before handing over a commit or pull request, or when CI fails |
| [coc-domain](.agents/skills/coc-domain/SKILL.md) | working on the Clash of Clans API client, collector, Clan Games or clan wars |
| [db-migration](.agents/skills/db-migration/SKILL.md) | changing the database schema or stored data |
| [api-change](.agents/skills/api-change/SKILL.md) | adding or changing an HTTP endpoint, a request or response type, or the OpenAPI contract |
| [ux-design](.agents/skills/ux-design/SKILL.md) | building or changing anything users see or interact with |
| [frontend-feature](.agents/skills/frontend-feature/SKILL.md) | adding or changing frontend code (structure, design system, translations, SSR, API access) |
| [usability-review](.agents/skills/usability-review/SKILL.md) | reviewing usability and accessibility, before releases or after larger frontend changes |
| [operations](.agents/skills/operations/SKILL.md) | deploying, rolling back, checking an environment, backups, or changing `deploy/` and the deployment workflows |

New skills are added together with the first issue of their area. The skills
`implement-issue`, `testing`, `ux-design` and `usability-review` are shared; edit
only their `PROJECT.md`.

## Validation

- Backend: `./gradlew build` in `backend/` (formatting, Error Prone with
  NullAway, unit tests, architecture rules, integration tests).
- Frontend: `npm run lint`, `npm run format:check`, `npm run test:ci`,
  `npm run build` and `npm run e2e` in `frontend/`.
- The [quality-check skill](.agents/skills/quality-check/SKILL.md) lists every
  command and how to fix findings.

## Conventions

- User-facing text is translated in the frontend (German and English).
- Unit tests never call the Clash of Clans API; use synthetic responses and
  identifiers.
- Production code obtains the current time only from an injected
  `java.time.Clock`.
- Schema changes only through new Flyway migrations. Never edit a merged
  migration.
- API changes follow the [api-change skill](.agents/skills/api-change/SKILL.md):
  DTOs only, problem details for errors, regenerate and commit the OpenAPI
  contract (`api/openapi.json`) in the same change.
- New dependencies need a license compatible with AGPL-3.0. CI dependency
  review rejects known incompatible licenses and vulnerable versions.
- The repository is public, and so are its workflow logs. Never commit
  production data or database dumps.
- Deployments run only from `main` through the protected `staging` and
  `production` environments. Server addresses, credentials and other
  environment-specific values are environment secrets; do not use `set -x` in
  deployment scripts.
- Record decisions in [architecture](docs/architecture.md#decisions) as dated
  entries with their rationale. [Releasing](docs/releasing.md) describes how
  pull request titles determine the version.

<!-- gantryline:start (shared rules, overwritten by updates; own rules belong outside) -->

## Shared rules

These rules are the same in every project. Where the project's own rules in this file differ, they win.

### Content

- Use English for all repository content: code, comments, documentation, commits, pull requests and maintainer-authored issues, even when instructions are given in another language. Translate user-facing text the way the project does.
- Write neutrally and factually for readers without context: no references to private conversations, agent sessions or individuals.
- Never commit secrets, credentials, personal or production data, or machine-specific paths. Test data is synthetic, and examples use placeholders.
- Keep the project small. Add structure and dependencies only for a concrete, current need. Pin new dependencies to a version and check their license.
- Record decisions with their date and rationale where the project keeps them.

### Changes

- Read the issue, its acceptance criteria, its blocked-by relationships and related open pull requests before editing. Do not start an issue whose blocking issues are open unless asked. Track such dependencies only with GitHub's blocked-by relationships.
- Ask before choosing when a requirement is ambiguous, contradicts a recorded decision or needs a product choice.
- Never work directly on `main`. Keep a pull request to one coherent change without unrelated cleanup. Upgrade major versions of toolchains and frameworks in a pull request of their own.
- Tests and documentation change together with the behavior they describe. When a convention changes, update its rule or skill in the same pull request.

### Checks

- Never claim that a check passed without running it. Say what could not run and why.
- Never skip, disable or weaken a check, and never repeat it until it is green. Fix the cause or report it.
- If CI fails on `main`, fixing or reverting the cause comes before any other work.

### Git and pull requests

- The pull request title is an English Conventional Commit that describes the complete change. It becomes the squash commit and the release note. Use `!` or a `BREAKING CHANGE:` footer only for a breaking change.
- Update a branch by merging `main` into it. Never force-push, rewrite published history or discard the changes of others.
- Open pull requests and mark finished ones ready for review without asking, even though this starts the automatic checks.
- Merge, start a workflow by hand, release, deploy or change repository settings only when explicitly asked.
- Never submit an approving review. That is up to a person.

### Workflows

- Never use `pull_request_target`, `workflow_run` with code from a pull request, or self-hosted runners. Pull requests from forks get no secrets and only a read-only token.
- Give each workflow and job only the permissions it needs. Pin actions to a full commit SHA with the version in a comment.
- Pass untrusted values such as titles, branch names and issue text to scripts through `env`, never through `${{ }}` inside `run`.
- Never print secrets. Use them only in jobs that run on `main` or are started by a maintainer.

### Agent files

- `AGENTS.md` holds the rules for all agents. `CLAUDE.md` contains only the line `@AGENTS.md`; add no other tool-specific instruction files.
- Skills live in `.agents/skills/`. After adding, renaming or removing one, or changing its `name` or `description`, run `node .agents/sync-skills.mjs`, which writes the pointers in `.claude/skills/`.
- This block and the files marked as shared are maintained in [Gantryline](https://github.com/LeonHorner/gantryline) and overwritten by its updates. Change them there. What only this project needs belongs outside the block, or into the `PROJECT.md` next to a shared skill.

<!-- gantryline:end -->
