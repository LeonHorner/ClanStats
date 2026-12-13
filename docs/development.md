# Development

## Prerequisites

- Java 25 (the Gradle wrapper is included)
- Node.js 24 and npm
- Docker with Compose (local database and Testcontainers)

## Backend

```bash
cd backend
./gradlew bootRun   # starts PostgreSQL from ../compose.yaml, then the backend
./gradlew build     # compiles and runs all tests
```

`bootRun` starts the services in `compose.yaml` automatically and leaves them
running. The backend listens on `http://localhost:8080`; health is reported at
`/actuator/health`.

Configuration uses environment variables with local defaults:

| Variable | Default |
|---|---|
| `CLANSTATS_DB_URL` | `jdbc:postgresql://localhost:5432/clanstats` |
| `CLANSTATS_DB_USER` | `clanstats` |
| `CLANSTATS_DB_PASSWORD` | `clanstats` |

Tests start their own PostgreSQL container through Testcontainers and never use
network access to the Clash of Clans API.

## Frontend

```bash
cd frontend
npm ci
npm start             # development server on http://localhost:4200
npm run lint
npm run format:check
npm run test:ci       # single test run without watch mode
npm run build         # production build including server-side rendering
```

## Database migrations

Add a new file `backend/src/main/resources/db/migration/V<n>__<description>.sql`.
Never edit a migration that has been merged to `main`.

## Pull requests

See [contributing](../CONTRIBUTING.md). CI runs the backend build and the
frontend lint, format, test and build steps; the single `ci` check summarizes
them.

## Repository settings

The `main` branch ruleset is defined in
[`.github/rulesets/main.json`](../.github/rulesets/main.json) and imported
through **Settings → Rules → Rulesets → Import a ruleset**. It requires a pull
request, squash merges, resolved conversations and passing `ci` and `pr-title`
checks on an up-to-date branch, and blocks force pushes and deletion.
Repository administrators can bypass the rules only through a pull request.
No approving review is required while the project has a single maintainer;
raise `required_approving_review_count` to 1 when more maintainers join.
Update the file whenever the ruleset changes.

## Dependency updates

Dependabot proposes weekly grouped minor and patch updates and monthly release
tooling updates. Framework major versions (Spring Boot, Angular and its
tooling), TypeScript minor and major versions, and `@types/node` beyond the
Node.js runtime major version are excluded: they are upgraded deliberately in a
dedicated pull request, for Angular with `ng update`.
