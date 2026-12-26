# Development

## Repository layout

| Path | Content |
|---|---|
| `backend/` | Java 25 / Spring Boot service: data collection, statistics and the HTTP API |
| `frontend/` | Angular web application with server-side rendering |
| `deploy/` | Production deployment configuration |
| `docs/` | Architecture, development, operations and release documentation |

## Prerequisites

- Java 25 (the Gradle wrapper is included)
- Node.js 26 and npm
- Docker with Compose (local database and Testcontainers)

## Backend

```bash
cd backend
./gradlew bootRun          # starts PostgreSQL from ../compose.yaml, then the backend
./gradlew test             # compile with static analysis, run unit and architecture tests
./gradlew integrationTest  # integration tests with PostgreSQL (Docker required)
./gradlew pitest           # mutation tests of the unit tests
./gradlew spotlessApply    # format Java sources
./gradlew build            # everything CI checks for the backend
```

Gradle's build cache is enabled (`backend/gradle.properties`): tasks whose
inputs did not change, such as the jOOQ generation, compilation and tests, are
taken from the cache instead of running again. CI saves the cache only on
`main`; pull requests read it.

`bootRun` starts the services in `compose.yaml` automatically and leaves them
running. The backend serves the API on `http://localhost:8080`. Operational
endpoints are only available on the separate management port
`http://localhost:8081`, which must not be routed to the internet:

| Endpoint | Purpose |
|---|---|
| `/actuator/health` | overall health |
| `/actuator/health/liveness` | liveness probe (restart the process when down) |
| `/actuator/health/readiness` | readiness probe (route traffic only when up) |
| `/actuator/prometheus` | Micrometer metrics in Prometheus format |

Logs are written to standard output as JSON lines in the Elastic Common Schema
format. Every log entry written while an HTTP request is processed contains a
`correlationId` field. Clients may send their own identifier in the
`X-Correlation-Id` header (1–64 characters `A–Z a–z 0–9 . _ -`); otherwise one
is generated. The identifier is returned in the response header of the same
name. To read logs locally, pipe them through `jq`, for example
`./gradlew bootRun | jq -R -r 'fromjson? | .message'`.

The backend is divided into modules (`clans`, `collector`, `clangames`, `wars`,
`api`); `ModularityTest` checks their boundaries. See
[architecture](architecture.md#backend-modules) and the
[backend testing guide](../.agents/skills/testing/references/backend.md#module-boundaries).

Configuration uses environment variables with local defaults:

| Variable | Default |
|---|---|
| `CLANSTATS_DB_URL` | `jdbc:postgresql://localhost:5432/clanstats` |
| `CLANSTATS_DB_USER` | `clanstats` |
| `CLANSTATS_DB_PASSWORD` | `clanstats` |
| `CLANSTATS_MANAGEMENT_PORT` | `8081` |
| `CLANSTATS_COC_API_KEYS` | none: comma-separated Clash of Clans API keys; without keys nothing is collected |
| `CLANSTATS_TRACKED_CLANS` | none: comma-separated tags of the clans to collect, for example `#2PQ0LY,#8YJ2Q` |
| `CLANSTATS_EXCLUDED_PLAYERS` | none: comma-separated tags of players who asked for their data to be removed (see [operations](operations.md#removing-a-players-data)) |

Clan member lists, which include the donation counters, are collected every
5 minutes; collection intervals, retries and the snapshot retention are set under
`clanstats.collector` and `clanstats.snapshots` in `application.yaml`.

Clan Games events take place every month. ClanStats stores the next one by
itself, at startup and once a day, from the schedule under
`clanstats.clan-games.schedule`. The defaults are the 22nd to the 28th, 08:00 UTC,
with at most 10,000 points per player:

| Variable | Default |
|---|---|
| `CLANSTATS_CLANGAMES_SCHEDULE_ENABLED` | `true`; `false` counts only the events listed below |
| `CLANSTATS_CLANGAMES_SCHEDULE_STARTDAY` | `22` (1–28) |
| `CLANSTATS_CLANGAMES_SCHEDULE_ENDDAY` | `28` (1–28, after the start day) |
| `CLANSTATS_CLANGAMES_SCHEDULE_TIME` | `08:00` (UTC, start and end) |
| `CLANSTATS_CLANGAMES_SCHEDULE_POINTSCAP` | `10000` |

A schedule never creates an event that has already started: an installation
first started during the Clan Games counts from the next month on. A single
month that differs is listed as an event, which replaces the scheduled one of
that month, for example through environment variables
(`CLANSTATS_CLANGAMES_EVENTS_0_START=2027-01-23T08:00:00Z`,
`CLANSTATS_CLANGAMES_EVENTS_0_END=…`, `CLANSTATS_CLANGAMES_EVENTS_0_POINTSCAP=10000`):

```yaml
clanstats:
  clan-games:
    events:
      - start: 2027-01-23T08:00:00Z
        end: 2027-01-29T08:00:00Z
        points-cap: 10000
```

Events that have started never change.

Clan Games targets, the minimum points a clan expects from each member, are
configured the same way. Without a target the API reports none. A target
applies to events starting at or after `valid-from` until a later target of
the same scope replaces it; a clan's own target takes precedence over the
default without `clan`. Points by Town Hall level apply from that level
upwards; the level at the start of the event decides:

```yaml
clanstats:
  clan-games:
    targets:
      - valid-from: 2027-01-22T08:00:00Z
        points: 1000
        town-halls:
          - from-level: 12
            points: 2000
      - clan: "#2PQ0LY"
        valid-from: 2027-03-22T08:00:00Z
        points: 3000
```

A target is either a fixed number of points, as above, or grows with the Town
Hall level: with `points-per-town-hall-level: 100`, a player with Town Hall 14
needs 1,400 points, and `points` applies only to players whose level is not
known. It cannot be combined with `town-halls`. As environment variables:
`CLANSTATS_CLANGAMES_TARGETS_0_VALIDFROM=2027-01-22T08:00:00Z`,
`CLANSTATS_CLANGAMES_TARGETS_0_POINTS=1500` and, if wanted,
`CLANSTATS_CLANGAMES_TARGETS_0_POINTSPERTOWNHALLLEVEL=100`.

Targets are stored at startup. Targets that are already valid never change,
so past events keep the target they were judged by; add a target with a later
`valid-from` instead. The application does not start if a target exceeds the
points cap of an event it applies to. The status depends only on points and
target: `in_progress` while the event runs, then `reached` or `missed`. A
player who joined the clan after the event started can still earn points; the
API reports such a join separately in `lateJoin` (time, event day and the
time that was left).

Clan families group tracked clans, for example a main and a feeder clan, so
that their development can be seen together. Each clan belongs to at most one
family; the `id` appears in URLs (`/api/v1/families/{id}`). Families only
group clans: track every clan with `CLANSTATS_TRACKED_CLANS` as well.

```yaml
clanstats:
  families:
    - id: example-family
      name: Example Family
      clans: ["#2PQ0LY", "#YYLQ2"]
```

Families are not stored: changing them regroups the clans including their
history. The application does not start if the configuration is invalid.

Metrics of the collector (`clanstats_collector_*`, `clanstats_coc_api_*`) are
exposed on the Prometheus endpoint.

Unit tests (`src/test`) run without Spring, Docker or network (compiling the
backend uses Docker once to generate the jOOQ classes). Integration
tests (`src/integrationTest`) start their own PostgreSQL container through
Testcontainers. No test calls the Clash of Clans API. Compiler warnings,
Error Prone and NullAway findings fail the build. See the
[testing skill](../.agents/skills/testing/SKILL.md) for conventions.

## Frontend

```bash
cd frontend
npm ci
npm start             # development server on http://localhost:4200 (English)
npx ng serve --configuration de   # development server in German
npm run lint
npm run format:check
npm run test:ci       # single test run with coverage
npm run test:mutation # mutation tests of the logic modules (reports/mutation/)
npm run build         # production build of both languages including server-side rendering
npm run e2e           # browser tests of the build with axe-core (after npm run build)
```

The development server forwards `/api` to the backend on
`http://localhost:8080` (`proxy.conf.json`), so start the backend first.

The server-side rendering server only accepts requests for allowed host names.
For a local run of the production build, start it with
`NG_ALLOWED_HOSTS=localhost node dist/frontend/server/server.mjs` and open
`http://localhost:4000/de/` or `/en/`. It reads the API at `CLANSTATS_API_URL`
(default `http://localhost:8080`) and the legal documents from
`CLANSTATS_LEGAL_DIR` (see below).

End-to-end tests (`e2e/`) start the built server behind `e2e/fake-router.mjs`,
which answers `/api` with invented data, and run in Chromium on a desktop and a
phone. They need the Playwright browser once: `npx playwright install chromium`.

`npm run icons` writes the app icons and the logo of the navigation from the
paintings in `brand/` and the simplified `public/favicon.svg`.

Page tests open a URL of the application with `PageHarness`
(`src/app/testing/page-harness.ts`): a fixed time, a fake backend that each
test answers request by request, and helpers to read the page. Fixtures use
invented clans and players.

Translations: templates and code are written in English with `i18n` attributes
and `$localize`. After changing texts, run `npm run i18n:extract` (writes the
ignored `src/locale/messages.xlf`) and add or update the units in
`src/locale/messages.de.xlf`. The build fails when a German translation is
missing.

API types: after the OpenAPI contract changed, run `npm run api:types` and
commit `src/app/api/schema.d.ts`. CI checks that it matches the contract.

The design system is described in [design](ux/design.md).

## HTTP API

The OpenAPI contract of `/api/v1` is committed in `api/openapi.json`. After
changing an endpoint, regenerate it and commit the result:

```bash
cd backend
UPDATE_OPENAPI=true ./gradlew integrationTest --tests '*OpenApiContractIT'
```

Pull requests fail when the contract differs from the code or contains a
breaking change. See the [api-change skill](../.agents/skills/api-change/SKILL.md).

## Container images

Both components have a `Dockerfile`. The backend image packages the jar built
by Gradle; the frontend image builds the application itself:

```bash
(cd backend && ./gradlew bootJar)
docker build -t clanstats-backend:local backend
docker build -t clanstats-frontend:local frontend
tools/images/smoke-test.sh clanstats-backend:local clanstats-frontend:local
```

The smoke test starts both images with a temporary PostgreSQL and waits for
their health checks. Runtime settings are environment variables: the
`CLANSTATS_*` variables above for the backend; for the frontend
`NG_ALLOWED_HOSTS` (the public host names), `PORT` (default 4000),
`CLANSTATS_API_URL` (the backend's internal address, used while rendering on
the server) and `CLANSTATS_LEGAL_DIR` (a directory with `imprint.html`,
`privacy.html` and `terms.html`, HTML fragments of the operator, optionally
per language as `privacy.de.html`; the legal pages say that nothing was
published while it is missing; see the [templates](legal/README.md)).

CI publishes the images of every `main` commit to the GitHub Container
Registry (`ghcr.io/<owner>/clanstats-backend:sha-<commit>`, and `preview` for the
newest commit); a release adds the version tag and, unless it is a beta, `latest`. Deployments use a
version or digest, never a moving tag. See [releasing](releasing.md).

## Database migrations

Add a new file `backend/src/main/resources/db/migration/V<n>__<description>.sql`.
Never edit a migration that has been merged to `main`.

jOOQ classes are generated from the migrations by `./gradlew generateJooq`,
which runs automatically before compilation. It applies the migrations to a
temporary PostgreSQL container, so Docker must be running to compile the
backend. See the [db-migration skill](../.agents/skills/db-migration/SKILL.md).

## Pull requests

See [contributing](../CONTRIBUTING.md). CI runs backend unit tests with static
analysis, backend integration tests, backend mutation tests (report only), the frontend API type check, lint, format, test and build, frontend mutation tests (report only)
steps, a secret scan of the full history, a check of the generated Claude Code
skill pointers and, for pull requests, a dependency review and an API contract
compatibility check; the single `ci` check summarizes them.

## Repository settings

The settings follow the standard of
[Gantryline](https://github.com/LeonHorner/gantryline#repository-settings). Its
script shows and corrects differences; change the standard there.

In addition, the ruleset of `main` requires CodeQL code scanning without new
security alerts of high or critical severity or error-level alerts.
Repository administrators can bypass the rules only through a pull request.
No approving review is required while the project has a single maintainer.

The release tag ruleset makes every `v*` tag immutable: nobody, including
administrators, can delete it, move it to another commit or force-push it. It
does not restrict who creates `v*` tags. GitHub accepts the built-in GitHub
Actions app as a ruleset bypass actor only in organizations, so restricting
creation would also block the release workflow. Release tags are therefore
created only through the release workflow by convention: never push a `v*` tag
by hand. A tag pushed by mistake stays, because the ruleset blocks deleting it;
the next release continues from the highest version.

Pull requests do not have to be up to date with `main` before merging, so
independent changes merge without repeated branch updates and CI runs. Two
pull requests that pass individually can still conflict semantically. CI
therefore runs again on `main`, unless the pull request was tested on the
current `main` and so with exactly the merged content; then only the container
images and SonarQube Cloud run. **A failing `main` has priority
over all other work:** fix it, or revert the change that broke it, before
merging anything else. Only commits with a passing `main` CI are deployed.

Workflows of pull requests from forks run only after a maintainer approves
them: **Settings → Actions → General → Approval for running fork pull request
workflows from contributors → Require approval for all external
contributors.** They run without secrets and with a read-only token anyway;
the approval keeps unknown code from using the runners. Before approving,
check whether the pull request changes `.github/workflows/` or build scripts.

Deployments need no GitHub environment settings: the Deploy workflow requests
them through the Deployments API and the agent on each host checks them (see
[operations](operations.md#deploying)). GitHub lists the environments
`staging` and `production` with their deployments under **Environments**.
Automatic deployments start once the hosts exist, with two repository variables
(**Settings → Secrets and variables → Actions → Variables**):

| Variable | Value | Effect |
|---|---|---|
| `CLANSTATS_STAGING_DEPLOYMENTS` | `true` | Every `main` commit is deployed to staging after CI published its images, and every beta when it is released |
| `CLANSTATS_PRODUCTION_DEPLOYMENTS` | `true` | Every stable release is deployed to production |

Without them, CI and releases work as before and nothing waits for a host.

## Security checks

| Check | Runs | Blocks merging |
|---|---|---|
| gitleaks secret scan | every CI run | yes (`ci`) |
| Dependency review | pull requests | yes (`ci`): new dependencies with high or critical vulnerabilities or AGPL-incompatible licenses (`.github/dependency-review-config.yml`) |
| CodeQL code scanning | pushes and pull requests | yes (ruleset): new high or critical security alerts and error-level alerts |
| Secret push protection | every push | rejects pushes that contain known secret formats |
| Dependabot alerts | continuously | no; alerts are triaged and fixed through Dependabot pull requests |

Dependency review covers npm dependencies through their lock files. Gradle
dependencies are pinned in `backend/gradle.lockfile`, transitive ones included;
their vulnerabilities are reported by Dependabot alerts after merging. After
changing a backend dependency, run `./gradlew resolveAndLockAll --write-locks`
in `backend/` and commit the lockfile; Dependabot updates it itself.

## Test coverage

CI fails when test coverage drops below a minimum:

| Part | Measured by | Minimum |
|---|---|---|
| Backend | unit and integration tests together, without generated jOOQ code (`./gradlew test integrationTest jacocoTestCoverageVerification`) | 96 % of lines, 91 % of branches |
| Frontend | unit tests (`npm run test:ci`, `coverageThresholds` in `angular.json`) | 94 % of lines, 93 % of statements, 91 % of functions, 87 % of branches |

The minimums sit just below the coverage reached. They are raised when
coverage rises and never lowered; a change that lowers coverage adds tests.
SonarQube Cloud additionally requires 80 % coverage of new code.

## Static analysis

SonarQube Cloud analyses the whole repository, with the test coverage of
backend and frontend (job `sonarqube` in `.github/workflows/ci.yml`, settings
in `sonar-project.properties`). Its quality gate, "Sonar way", applies to new
code: ratings A for security, reliability and maintainability (no new bugs or
vulnerabilities), every security hotspot reviewed, at least 80 % coverage and
at most 3 % duplication. New code is everything since the latest release. The
free plan cannot change the gate.

The job waits for the gate and fails with it, so a red gate makes the required
`ci` check fail and blocks merging. Pull requests from forks and from
Dependabot get no secrets: the job is skipped for them and they are analysed
after merging, on `main`. The result also appears as a check and a comment on
pull requests.

Setting it up once, as the repository owner:

1. Sign in to SonarQube Cloud with GitHub, import your account as an
   organization on the free plan and install the SonarQube Cloud app for this
   repository only.
2. Import the repository as a single project (not as a monorepo). Choose
   "Previous version" as the new code definition.
3. Under *Administration → Analysis Method*, turn off automatic analysis: the
   workflow analyses, because only it can report test coverage.
4. Create a token and add it as the repository secret `SONAR_TOKEN`. Add the
   organization key and the project key as the repository variables
   `SONAR_ORGANIZATION` and `SONAR_PROJECT_KEY`.

Until the variables exist, the workflow skips the analysis.

## Dependency updates

Dependabot proposes weekly grouped minor and patch updates and monthly release
tooling updates. Framework major versions (Spring Boot, Angular and its
tooling), TypeScript minor and major versions, `@types/node` beyond the Node.js
runtime major version, and Java and Node.js major versions of the base images
are excluded: they are upgraded deliberately in a dedicated pull request, for
Angular with `ng update`.

The base images in `backend/Dockerfile` and `frontend/Dockerfile` are pinned by
digest. Dependabot proposes the new digest when an image is rebuilt under the
same tag, for example with fixed system packages. Each image is written directly
in a `FROM` line, because Dependabot may not resolve an `ARG` there.

npm runs no install scripts of dependencies: CI, the release workflow and the
frontend image install with `npm ci --ignore-scripts`, and `allowScripts` in
`frontend/package.json` lists each package that has one as denied, so local
installs skip them too. When
`npm ci` warns about a new package with an install script, check whether it
works without it (most ship prebuilt binaries) and add it to the list; allow a
script only if the package cannot work otherwise.
