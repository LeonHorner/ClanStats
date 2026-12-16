# Agent instructions

AGENTS.md is the single instruction file for AI coding agents in this
repository. Do not add tool-specific instruction files such as CLAUDE.md.
Shared agent skills live in `.agents/skills/` and are edited only there.
Claude Code discovers skills only in `.claude/skills/`, so that directory holds
generated pointers: after adding, renaming or removing a skill, or changing its
`name` or `description`, run `node tools/sync-claude-skills.mjs` and commit the
result. CI fails when the pointers are out of date.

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

New skills are added together with the first issue of their area. When a convention changes, update its skill
in the same pull request.

## Validation

- Backend: `./gradlew build` in `backend/` (formatting, Error Prone with
  NullAway, unit tests, architecture rules, integration tests).
- Frontend: `npm run lint`, `npm run format:check`, `npm run test:ci`,
  `npm run build` and `npm run e2e` in `frontend/`.
- The [quality-check skill](.agents/skills/quality-check/SKILL.md) lists every
  command and how to fix findings.
- Never claim that a check passed without running it. Report checks that could
  not run and why.

## Conventions

- Use English for all repository content: code, comments, documentation,
  commit messages, pull requests and maintainer-authored issues. User-facing
  text is translated in the frontend.
- Keep the project small. Add structure only for a concrete, current need.
- Add tests for changed behavior following the
  [testing skill](.agents/skills/testing/SKILL.md). Unit tests never call the
  Clash of Clans API; use synthetic responses and identifiers.
- Production code obtains the current time only from an injected
  `java.time.Clock`.
- Schema changes only through new Flyway migrations. Never edit a merged
  migration.
- API changes follow the [api-change skill](.agents/skills/api-change/SKILL.md):
  DTOs only, problem details for errors, regenerate and commit the OpenAPI
  contract (`api/openapi.json`) in the same change.
- Pin new dependencies to a version and check that their license is compatible
  with AGPL-3.0. CI dependency review rejects known incompatible licenses and
  vulnerable versions.
- Change framework or toolchain major versions only in a dedicated pull request.

## Workflow

1. Read the issue, its acceptance criteria, its blocked-by relationships and
   related open pull requests before editing. Do not start an issue whose
   blocking issues are still open unless asked. Never work directly on `main`.
2. Keep each pull request focused on one coherent change. Do not include
   unrelated cleanup.
3. Use an English Conventional Commit pull request title describing the
   complete change; it becomes the squash commit and release-note entry. Use
   `!` or a `BREAKING CHANGE:` footer only intentionally (see
   [releasing](docs/releasing.md)).
4. Update documentation together with the behavior it describes.
5. Merge `main` into a feature branch to update it. Never force-push or rewrite
   published history.
6. Track dependencies between issues only with GitHub's blocked-by
   relationships, not as lists in issue bodies.
7. Agents never merge, approve pull requests, start releases or deployments, or
   change repository settings unless explicitly asked.
8. If CI fails on `main`, fixing or reverting the breaking change comes before
   any other work.

## Workflow security

The repository is public: anyone can open a pull request from a fork, and
workflow logs are public.

- Never use `pull_request_target`, or `workflow_run` with code from a pull
  request. Pull request workflows run with a read-only token and without
  secrets, and must stay that way.
- Never use self-hosted runners.
- Declare minimal `permissions` per workflow and job. Pin third-party actions
  to a full commit SHA with the version in a comment.
- Pass untrusted values (pull request titles, branch names, issue text) to
  scripts through environment variables, never by expanding `${{ }}` inside
  `run` scripts.
- Deployments run only from `main` through the protected `staging` and
  `production` environments. Server addresses, credentials and other
  environment-specific values are environment secrets; never print them, and
  do not use `set -x` in deployment scripts.

## Public repository

- Write for a public audience: neutral, factual, without references to private
  conversations, sessions or individuals.
- Never commit secrets, credentials, API keys, production data, database dumps
  or machine-specific paths. Configuration examples use placeholders.
- Record decisions in [architecture](docs/architecture.md#decisions) as dated
  entries with their rationale.
