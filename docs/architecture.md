# Architecture

This document describes the target architecture of ClanStats 1.0.0 and the
decisions behind it. Decisions are recorded as dated entries; the rest of the
document describes the intended state in present tense.

## Goals

- Track many clans with low latency while staying inside the Clash of Clans API
  rate limits.
- Never lose collected data: restarts, deployments and API outages must not
  create gaps that cannot be recovered.
- Keep the system small enough to be run and understood by one maintainer.
- Make new data sources (for example Clan War League or Raid Weekends) additive
  changes instead of redesigns.

## Overview

```text
Clash of Clans API
        │  rate-limited HTTP (one or more API keys)
        ▼
┌─────────────────────────── backend ───────────────────────────┐
│ Collector                                                     │
│   job queue (PostgreSQL) → fetch → raw snapshot → processors  │
│                                                       │       │
│ API (/api/v1)  ◄──── statistics tables ◄──────────────┘       │
└───────────────────────────────────────────────────────────────┘
        ▲
        │  HTTP (OpenAPI contract)
        ▼
frontend (Angular, server-side rendering)  ◄── browsers
```

The backend is a modular monolith with two roles, **collector** and **API**,
built from one code base. Version 1.0.0 runs both roles in one process. The
roles share no in-memory state, so they can later run as separate,
independently scaled deployments.

## Backend modules

The backend is structured with Spring Modulith. Each direct subpackage of
`app.clanstats` is an application module:

| Module | Responsibility | May depend on |
|---|---|---|
| `coc` | Clash of Clans primitives: tags, API timestamps, war states, JSON value helpers | – |
| `collector` | Job queue, scheduling, Clash of Clans API client, raw snapshots | `coc`, `jooq` |
| `clans` | Tracked clans, clans, players and memberships | `coc`, `collector`, `jooq` |
| `clangames` | Clan Games events and per-player season results | `clans`, `coc`, `collector`, `jooq` |
| `wars` | Regular and Clan War League wars, participants and attacks, league seasons | `clans`, `coc`, `collector`, `jooq` |
| `donations` | Troops donated and received per player over time | `clans`, `coc`, `collector`, `jooq` |
| `raids` | Clan Capital Raid Weekends: attacks, unused attacks and capital gold per member | `clans`, `coc`, `collector`, `jooq` |
| `families` | Clan families from the configuration, with combined statistics of their clans | `clangames`, `clans`, `coc`, `wars` |
| `api` | HTTP API (`/api/v1`) | `clans`, `clangames`, `coc`, `donations`, `families`, `raids`, `wars` |
| `jooq` | Generated database schema classes (open module, no logic) | – |

- Types directly in a module package form its public interface; subpackages
  (for example `internal`) are private to the module. Allowed dependencies are
  declared per module.
- A unit test (`ApplicationModules.of(...).verify()`) fails on access to
  another module's internals, on undeclared dependencies and on cycles.
- The collector is the lowest domain module: it publishes an event for every
  stored snapshot (`ClanSnapshotStored`, `PlayerSnapshotStored`,
  `CurrentWarSnapshotStored`) and learns what to collect through interfaces
  that other modules implement (`CollectionTargets` for the tracked clans,
  `CollectionCalendar` for periods of intensive collection such as Clan Games).
- Modules communicate through application events where possible. Events are
  stored in the event publication registry in PostgreSQL until their listeners
  have completed, so a crash does not lose them.

## Data collection

The external API is the bottleneck, not the backend: Clan Games points are only
available through each player's lifetime achievement counter, so every tracked
player needs its own request.

- **Persistent job queue.** Every target (a clan, a player, a clan's current
  war) has one recurring job in `collector_jobs` with a due time, priority and
  attempt counter; after each run the job is rescheduled.
  Workers claim jobs with `SELECT … FOR UPDATE SKIP LOCKED`. Jobs survive
  restarts and deployments: a claimed job that is not completed within the
  lease (10 minutes) is claimed again. Failed jobs are retried with
  exponential backoff, and several workers never process the same job.
- **Adaptive scheduling.** Polling frequency follows the game calendar: frequent
  during Clan Games and shortly before a war ends, rare otherwise. A player who
  appears in several tracked clans is fetched once, because jobs are unique per
  target. Player jobs that no tracked clan requested for a day are removed.
- **Rate limiting.** A token bucket per API key keeps requests below the limit;
  several keys can share the load. Cache headers returned by the API are
  respected.
- **Tracked clans.** Version 1.0.0 reads the tracked clan tags from
  configuration (`CLANSTATS_TRACKED_CLANS`) and synchronizes them into the
  `tracked_clans` table at startup. All collection logic works on the table,
  so later self-service registration only adds an interface. A clan removed
  from the configuration becomes `inactive`: nothing more is collected, but its
  statistics stay, and the start page and the search keep listing it as no
  longer followed. The same status marks clans of an imported history. A clan
  without a row was never tracked and is not listed; it is only known from the
  data of others, for example as the new clan of a player.
- **Raw snapshots.** Every API response that describes a resource (200, and
  403 or 404 for private or missing resources) is stored compressed before it
  is processed, in the same transaction that publishes the event for its
  processors. Responses about the API itself (throttling, maintenance, server
  errors) are counted in metrics instead. Statistics are derived from these snapshots by idempotent
  processors, so a processing bug can be fixed and the affected statistics
  recomputed instead of being lost. Snapshots are kept for 12 months
  (configurable) in monthly partitions; expired partitions are dropped as a
  whole. Derived statistics are kept indefinitely. A recompute is refused,
  before anything is deleted, if a statistic it would replace was derived
  from a snapshot older than the oldest one stored, or never from a stored
  one.
- **Cumulative counters.** Clan Games points are derived from the difference
  between lifetime achievement values. Because the counter only grows during
  Clan Games, an observation up to one day before an event starts is an exact
  baseline; without one, the player's first observation during the event is
  the baseline and earlier points are not credited. Observations up to two
  days after the end count as the final value. Points are capped per event.
  Missing or malformed data never counts as zero, and observations that would
  make the counter decrease are ignored. Results do not depend on the order in
  which snapshots are processed and can be recomputed from the raw snapshots
  of an event's period.
- **Clan Games events.** Start, end and per-player point cap of every Clan
  Games event are rows in the `clan_games_events` table. The next event comes
  from a configurable monthly schedule and is stored about a month ahead;
  events listed in the configuration take precedence. Processing reads them from the
  table, so game changes need no release and past seasons keep the rules that
  applied to them.
- **Excluded players.** A player who asks for their data to be removed is
  listed in `CLANSTATS_EXCLUDED_PLAYERS`. At startup, before collection
  begins, a newly listed player's own responses and job are deleted, they are
  removed from every other stored response, and the `PlayerExcluded` event
  asks each module to delete what it derived. From then on the collector
  removes them from every response before storing it, so no module sees them
  again and their player job is never requested. Removing means: their entries
  in member lists go, with their own attacks; where another player's data
  refers to them, as the target of an attack, the tag is replaced by `#0`, so
  the other player's result stays complete. Clan totals reported by the API
  stay as they are. The event is published again daily for every excluded
  player, so data brought back by an event from before the exclusion is
  deleted within a day. Removing a tag from the list ends the exclusion; the
  deleted history does not come back.
- **Time-critical data.** Full war attack data is only available while a war is
  current. War-end fetches are scheduled one minute after the war's end time
  and repeated until the ended state has been stored. If a clan's next war is
  observed while an earlier war was never seen ended, the earlier war is
  marked as ended with an unknown result (`result` is empty) and keeps the
  last observed attacks.

## HTTP API

- Versioned under `/api/v1`. Additive changes stay in v1; incompatible changes
  introduce a new major path that runs in parallel during a transition period.
- Responses are DTOs, never persistence types. Errors use RFC 9457 problem
  details with the request's correlation identifier. Timestamps are ISO 8601
  in UTC. Lists that can grow use keyset pagination: `limit` (1–100, default
  20) and an opaque `cursor`; responses contain `items` and `nextCursor`.
- The OpenAPI document (`api/openapi.json`) is generated by springdoc and
  committed. An integration test fails when the code and the committed
  contract differ; CI rejects breaking changes against the target branch with
  oasdiff. The running application does not serve the contract. The frontend
  generates its types from the committed contract.
- Read endpoints serve precomputed statistics and support HTTP caching: every
  response carries an ETag and conditional requests are answered with 304.
- Version 1.0.0 serves clans (`/clans`, `/clans/{tag}`, `/clans/{tag}/members`),
  players (`/players?query=`, `/players/{tag}`), Clan Games (`/clan-games`,
  `/clans/{tag}/clan-games`, `/clans/{tag}/clan-games/{start}`,
  `/players/{tag}/clan-games`) and wars (`/clans/{tag}/wars`,
  `/clans/{tag}/wars/{preparationStartTime}`, `/players/{tag}/wars`). Events
  and wars are addressed by their start time; database ids are never exposed.
  Successful responses may be cached for 60 seconds.
- The rules for changing the API are in the
  [api-change skill](../.agents/skills/api-change/SKILL.md).

## Persistence

- PostgreSQL is the only stateful component. Schema changes are made only by
  Flyway migrations; migrations that have run are never edited.
- jOOQ provides type-safe SQL generated from the migrated schema during the
  build: Flyway migrations are applied to a throwaway PostgreSQL container and
  classes are generated from it into the build directory. Bulk writes use
  batched upserts.
- Tables use `bigint` identity columns as surrogate primary keys. Player and
  clan tags are unique natural keys and the only identifiers exposed through
  the API.
- Large time-series tables (snapshots, player history) are partitioned by time.
- Backups use continuous WAL archiving plus daily base backups, copied
  encrypted to off-site storage with restic, allowing point-in-time recovery.
  A logical dump is taken before every deployment. CI tests the restore of a
  lost host from the off-site copy on every change (see
  [operations](operations.md#backups)).

## Database schema

Each table belongs to one module; other modules read its data through the
owning module's public interface or events.

| Module | Table | Content |
|---|---|---|
| `clans` | `tracked_clans` | Clans whose data is collected: tag, status (`active`, `inactive`), priority, time added |
| `clans` | `clans` | Latest known name and badge of every clan seen |
| `clans` | `players` | Latest known name and town hall level of every player seen |
| `clans` | `clan_memberships` | Membership history with role; at most one open membership per player |
| `collector` | `api_snapshots` | Raw API responses (`jsonb`, lz4-compressed), partitioned by month of `fetched_at` |
| `collector` | `excluded_players` | Players excluded from collection on their request, with the time of the exclusion |
| `clangames` | `clan_games_events` | Start, end and per-player point cap of each event; events never overlap |
| `clangames` | `clan_games_results` | Per event and player: baseline and latest counter value with observation times, the Town Hall level at the baseline, and the points |
| `clangames` | `clan_games_observations` | Changed values of a player's Clan Games counter during an event, for points per day |
| `clangames` | `clan_games_targets` | Minimum points per member for a clan or the installation default, valid from an event on |
| `clangames` | `clan_games_target_town_halls` | Target points by Town Hall level |
| `donations` | `donation_counters` | Latest donation counters of each member of a clan, to compute the next gain |
| `donations` | `donation_gains` | Troops donated and received by a member between two snapshots of a clan |
| `wars` | `wars` | Every war once, with both clans side by side (the smaller tag is clan 1), the winner and, for league wars, season and round |
| `wars` | `war_participants` | Members of both clans with town hall level and map position |
| `wars` | `war_attacks` | Attacks of both clans with stars, destruction, order and duration |
| `wars` | `clan_wars`, `clan_war_participants`, `clan_war_attacks` | Replaced by the tables above and no longer written; kept for the previous version until a later release drops them |
| – | `event_publication` | Spring Modulith event publication registry |

- Tags use the `coc_tag` domain, which only accepts the normalized form
  (`#` followed by `0289PYLQGRJCUV`).
- Enumerations are `text` columns with check constraints, stored in
  `snake_case` (`co_leader`, `in_war`), independent of the API's spelling.
- Time ranges are half-open: an event ending at 08:00 and the next starting at
  08:00 do not overlap.
- Snapshot partitions are named `api_snapshots_<yyyy>_<mm>`. The collector
  creates upcoming partitions and drops those older than the retention period;
  there is no default partition, so a missing partition fails loudly instead
  of collecting rows that block later partitions.
- `SchemaConventionsIT` checks naming conventions and that every foreign key
  has an index.
- Foreign keys to `players` delete with the player (`ON DELETE CASCADE`), so
  that the `clans` module removes an excluded player in one statement.

## Observability

- Logs are structured JSON (Spring Boot structured logging, Elastic Common
  Schema) with correlation identifiers for requests and jobs. HTTP requests
  take the identifier from the `X-Correlation-Id` header if it is valid and
  return it in the response.
- Metrics are recorded with Micrometer and exposed in Prometheus format on a
  separate management port (default 8081) that is not routed to the internet.
  Health, liveness and readiness are served only on that port as well.
- Health checks (liveness and readiness) gate deployments. The overall health
  is also a metric (`clanstats_health`), so monitoring notices a failing
  database connection while the process still answers.
- Collection is observable through API responses by outcome, the remaining
  rate budget over all keys, due jobs, how late jobs start and how long they
  take, and the time of the latest successful fetch of every tracked clan.
- Alert rules (with `promtool` unit tests run in CI) and a Grafana dashboard
  are kept as code in `deploy/monitoring/`. They match scrape job names, not
  addresses; where monitoring runs and who receives alerts is configured per
  installation.

## Frontend

- Angular with signals, zoneless change detection and server-side rendering.
  Public clan and player pages render on the server so that shared links show
  previews and pages are indexable.
- German and English translations, compiled into one build per language and
  served under `/de/` and `/en/`; `/` redirects by the browser's language.
- Own design system (tokens, shared styles and small components) described in
  [design](ux/design.md); no component library.
- TypeScript types of the HTTP API are generated from `api/openapi.json`
  (`npm run api:types`) and committed; CI fails when they are out of date.
- Installable as a Progressive Web App. The service worker caches the
  application files and keeps the latest API responses for one day for
  offline use; page requests go to the server first. A new version is
  downloaded in the background and used after the visitor reloads.
- Every page sets its title, description, Open Graph tags and links to the
  page in the other language, so shared links show previews.
- A few periods (days of an event, weeks of a season) are drawn as simple bars;
  long histories use Apache ECharts with SVG rendering, loaded only by the
  pages that show them. Every chart repeats its numbers in a table.
- Pages read the API with `httpResource`. On the server the API is reached at
  `CLANSTATS_API_URL`; responses are handed to the browser with the page, so
  the browser does not ask again. In the browser the API is under the page's
  own origin (`/api`).
- Every page is rendered for each request; unknown clans, players, families and
  periods answer with status 404.
- Imprint, privacy policy and terms come from the installation: the server
  reads `imprint.html`, `privacy.html` and `terms.html` from
  `CLANSTATS_LEGAL_DIR`, preferring a file in the page's language
  (`privacy.de.html`), and the page shows them without scripts or styles.
  Templates of the imprint, the privacy policy and the terms of use that match
  what ClanStats actually offers and processes are in `docs/legal/`.
- Every page shows the Fan Content Policy notice of Supercell and links the
  source code (AGPL) and the license texts of the third-party code the build
  ships (`/third-party-licenses.txt`, written by the production build).
- A strict bundle budget is enforced in CI.

## Deployment

ClanStats is delivered continuously: every change on `main` is deployed to a
staging environment automatically, and a release, started by the maintainer,
promotes exactly the images tested on staging to production.

- GitHub Actions builds immutable container images for backend and frontend
  once per commit, starts them against a temporary database until their
  health checks pass, and publishes every `main` commit to the GitHub
  Container Registry as `clanstats-backend` and `clanstats-frontend`, tagged
  `sha-<commit>`; `preview` points to the newest of them. A release adds the
  version tag (`1.2.3`) and `latest` to the same images without rebuilding
  them; a beta adds only its version (`1.2.3-beta.1`). `preview` and `latest` are conveniences for trying ClanStats out;
  deployments always reference a version or a digest, never a moving tag. Production runs exactly the image that was tested on staging.
- Images run as non-root users on minimal Alpine-based runtimes and define
  health checks (backend readiness on the management port, frontend
  `/healthz`). A weekly job deletes all but the 30 newest commit images;
  images tagged with a version, `latest` or `preview` are kept.
- Each environment runs Docker Compose with PostgreSQL, backend, frontend and
  an internal router. Hosts build nothing and hold no source code. They are
  set up with an Ansible playbook (`deploy/provisioning/`): Docker, an
  nftables firewall that admits HTTP only from the upstream proxy and metrics
  only from the monitoring, SSH with keys only, automatic security updates and
  the deployment agent. The inventory is input from the installation.
- TLS terminates at an upstream reverse proxy. Hosts are not reachable directly
  from the internet, and deployments need no inbound access to them.
- Deployments are pull-based. The Deploy workflow requests a deployment of a
  commit's tested images, by digest, through the GitHub Deployments API and
  waits for its result. A deployment agent on each host looks for requests of
  its environment every minute, checks them (created by the workflow, commit
  on `main`, images from the project's registry; production only with images
  that succeeded on staging), backs up the database, starts the images with
  Docker Compose, waits for the health checks, runs a smoke test and reports
  the result to the deployment. A failed deployment restores the previous
  images. Only the repository owner deploys to production; a stable release deploys
  it without a further approval.
- Everything specific to a particular installation (host addresses, network
  access, credentials, monitoring and backup locations) is configured through
  environment secrets and on the hosts, never in this repository. Runtime
  secrets such as database credentials and Clash of Clans API keys exist only
  on the hosts.

## Decisions

- **Decision (2026-12-13): Rebuild as a new public repository.** The previous
  `ClanStatsApi` and `ClanStatsWeb` repositories serve only as functional
  reference. The new repository starts without their history.
- **Decision (2026-12-13): One repository, one product version.** Backend and
  frontend are built and released together from the same commit, so they are
  always compatible. The HTTP API carries its own major version (`/api/v1`)
  independent of the product version.
- **Decision (2026-12-13): Java 25 and Spring Boot for the backend.** The
  workload is I/O-bound and limited by the external API; virtual threads handle
  high request concurrency without reactive code. The ecosystem (Flyway, jOOQ,
  Testcontainers, Micrometer) is mature with long-term support. Go was the
  strongest alternative; TypeScript and Rust were rejected for long-term
  stability and development effort respectively.
- **Decision (2026-12-13): jOOQ instead of JPA/Hibernate.** Write-heavy batch
  processing and explicit SQL fit the workload better than an ORM.
- **Decision (2026-12-13): PostgreSQL.** Strong support for partitioning,
  time-series data, JSON and concurrent job queues. TimescaleDB remains an
  option if data volume requires it.
- **Decision (2026-12-13): PostgreSQL as job queue.** No separate message broker
  until measured load requires one.
- **Decision (2026-12-13): Angular with server-side rendering for the frontend.**
  Stable release cadence and an integrated toolchain (routing, forms, i18n,
  service worker, testing). SvelteKit was the strongest alternative.
- **Decision (2026-12-13): Enforce test quality in the build.** Unit and
  integration tests are separate Gradle test suites, so unit tests cannot use
  Spring test support, Testcontainers or Docker and stay fast. Tests run in
  random order, production code reads time only through an injected `Clock`
  (checked by ArchUnit), and Error Prone with NullAway turns likely bugs and
  null dereferences into compile errors.
- **Decision (2026-12-13): Test-driven development for domain logic and bug
  fixes, measured by mutation testing.** Tests written before the code are
  derived from the requirements instead of the implementation, and the failing
  first run proves that a test can detect the missing behavior. PIT mutation
  testing checks the result objectively, independent of the order of work.
- **Decision (2026-12-13): Merge pull requests without requiring an up-to-date
  branch.** Requiring up-to-date branches serializes merges and reruns CI for
  every independent change. GitHub's merge queue is not available for
  repositories owned by a personal account. CI on `main` catches rare semantic
  conflicts between pull requests, and only commits with a passing `main` CI
  are deployed.
- **Decision (2026-12-13): Generated skill pointers instead of a symlink.**
  Codex and Antigravity read skills from `.agents/skills`; Claude Code reads
  only `.claude/skills`. A symlink is checked out as a plain file on Windows
  without extra Git and system configuration, so `.claude/skills` contains
  generated pointers to the shared skills. CI checks them instead of writing
  them, because writing would require write permissions in pull request
  workflows.
- **Decision (2026-12-13): Installation-specific configuration stays outside
  the repository.** The repository describes how to build, test, deploy and
  operate ClanStats in general; the configuration of a specific installation
  is kept in environment secrets, on the hosts and in separate private
  configuration.
- **Decision (2026-12-13): Spring Modulith for module boundaries.** Boundaries
  are verified by a test instead of convention, and the event publication
  registry keeps events between modules durable, which supports the goal of
  never losing data. Modules can later be split into separate services.
- **Decision (2026-12-13): `bigint` surrogate keys, tags as external
  identifiers.** Small, fast keys for large time-series tables; tags are
  permanent in the game and meaningful to users. UUIDs were not needed because
  identifiers are not generated in several places.
- **Decision (2026-12-13): Keep raw snapshots for 12 months.** Long enough to
  recompute a full season after a processing bug; monthly partitions make
  expiry cheap. Keeping snapshots forever was rejected for storage cost,
  not keeping them for the loss of recoverability.
- **Decision (2026-12-13): Clan Games rules as data.** Schedule and point cap
  change between seasons, so they are stored per event instead of in code.
- **Decision (2026-12-13): Tracked clans from configuration in version 1.0.0.**
  Simple and without authentication; the `tracked_clans` table prepares
  self-service registration.
- **Decision (2026-12-13): Structured logs and metrics from the start.** Built
  into Spring Boot and cheap to add now, costly to retrofit across modules.
- **Decision (2026-12-13): AGPL-3.0 license.**
- **Decision (2026-12-13): Event publications are deleted on completion and
  republished on restart.** Completed publications have no further use, so
  deleting them keeps the `event_publication` table small; incomplete ones stay
  until their listener succeeds. Republishing outstanding publications at
  startup delivers events whose listener failed or was interrupted by a
  shutdown. This assumes one backend instance per database; running several
  instances requires revisiting it, because each would republish the same
  events. Listeners are idempotent either way.
- **Decision (2026-12-13): Elastic Common Schema for JSON logs and
  `X-Correlation-Id` for request correlation.** ECS is supported by Spring Boot
  and common log collectors without custom parsing. A client-supplied
  correlation identifier is accepted only if it matches a short, safe character
  set, so it cannot inject content into logs or headers; otherwise a random
  UUID is used. Distributed tracing was not added because the system has no
  remote service calls of its own to trace.
- **Decision (2026-12-13): Generate jOOQ classes from a migrated throwaway
  database.** Generating from a real PostgreSQL schema supports every
  PostgreSQL feature the migrations use (partitioning, custom types), unlike
  parsing the SQL files. The generator runs from a dedicated Gradle source set
  whose dependency versions come from the Spring Boot BOM, so code generation
  and runtime always use the same jOOQ version, without a third-party Gradle
  plugin. Generated classes form an open Spring Modulith module `jooq` that
  database-accessing modules declare as a dependency.
- **Decision (2026-12-13): Raw snapshots as lz4-compressed `jsonb`.**
  PostgreSQL compresses large values itself (TOAST), and lz4 is faster than the
  default algorithm. Unlike compressing in the application, the payload stays
  queryable with SQL, which helps when recomputing statistics or investigating
  data issues. Player responses, the bulk of the data, are large enough to be
  compressed.
- **Decision (2026-12-13, replaced on 2026-12-24): Wars are stored per tracked
  clan.** A war between two tracked clans is stored once for each side. Each
  row is complete for the clan it belongs to, and the rare duplicate is
  cheaper than linking both sides. Opponent clans and players are stored
  inline with tags, because they are usually not tracked.
- **Decision (2026-12-24): Wars are stored once, independent of the observing
  clan.** Storing a war for each tracked clan duplicated wars between two
  tracked clans, more often the more clans are tracked, and statistics over
  all clans had to avoid counting them twice. `wars` holds both clans side by
  side; the smaller tag is clan 1, so that snapshots of either clan update the
  same row. Members and attacks carry the tag of their clan. The perspective
  of a clan (own side, opponent, win or loss) is derived from its tag when
  reading, in one place (`JooqWarQueries`), and the HTTP API is unchanged. A
  known clan that is not tracked also shows its wars against tracked clans.
- **Decision (2026-12-13): Enumerations as text with check constraints.**
  Readable in SQL and easier to extend than PostgreSQL enum types: a new value
  only replaces a check constraint.
- **Decision (2026-12-13): Clash of Clans API client with typed results on the
  JDK HTTP client.** The client returns one result type per outcome (success,
  not found, access denied, invalid key, throttled, maintenance, server error,
  bad request, timeout, network error) instead of throwing, so the collector
  handles every case explicitly. HTTP is behind a small interface, which keeps
  the rate limiting and response handling unit-testable without a server. The
  JDK client needs no additional dependency. API keys are read only from the
  environment, and the default rate of 10 requests per second per key stays
  below the undocumented limit; throttling pauses the affected key.
- **Decision (2026-12-13): Shared `coc` module and the collector as lowest
  domain module.** Tags, timestamps and war states are needed by every module;
  a small module without dependencies avoids cycles. The collector publishes
  snapshot events and obtains tracked clans and the game calendar through
  interfaces implemented by the owning modules, so data flows from the
  collector to the modules that process it, never back.
- **Decision (2026-12-13): One recurring job per target with a lease.** Unique
  jobs per type and target fetch shared players once and make job registration
  idempotent. Rescheduling the same row keeps the table small. A lease instead
  of a separate recovery step re-claims jobs of crashed workers.
- **Decision (2026-12-13): Memberships from clan snapshots.** The clans module
  derives membership history from each clan's member list: a player joins or
  leaves when the change is first observed, so times are accurate to the clan
  fetch interval. Snapshots older than the stored data of their clan are
  ignored, which makes processing independent of event order.
- **Decision (2026-12-13): Clan Games baselines from observations before the
  start.** The collector fetches every player shortly before an event starts,
  so the baseline is exact for players already tracked; a player first seen
  during an event only gets a baseline, never historical points. Baselines are
  only taken within one day before the start and after the previous event,
  so points from unobserved earlier events are never credited.
- **Decision (2026-12-13): Clan Games events from configuration.** Events are
  configured as `clanstats.clan-games.events` (start, end, point cap) and
  stored at startup. Upcoming events follow configuration changes; events that
  have started keep their stored rules. An administrative interface can be
  added later without changing the table.
- **Decision (2026-12-13): Missed war ends are recorded as unknown results.**
  Deriving a result from the last in-war observation could report a wrong
  outcome, because attacks after that observation are missing. The war log
  endpoint could fill the gap for clans with a public war log; this can be
  added later without schema changes.
- **Decision (2026-12-13): Keyset pagination with opaque cursors.** Offsets
  skip or repeat items while new data arrives and get slower on large tables;
  cursors that encode the last sort key avoid both and leave room to change
  the key format.
- **Decision (2026-12-13): Contract generated from code, checked in tests.**
  springdoc generates the contract from the controllers; a test compares it
  with the committed file, so no build plugin has to start the application.
  oasdiff detects breaking changes in pull requests. Shallow ETags (hash of
  the response) are sufficient because responses are small and precomputed.
- **Decision (2026-12-13): Publish an image for every main commit.**
  Continuous delivery to staging needs an image per commit, and promoting the
  same image to production requires that releases only add a tag instead of
  building again. Publishing only on release was rejected for that reason.
  Public packages cost nothing in the GitHub Container Registry, and image
  layers are shared, so a new commit usually only adds the application layer.
  The backend jar is built before the image because generating the jOOQ
  classes needs Docker, which is not available inside an image build.
- **Decision (2026-12-14): Immutable release tags without a creation
  restriction.** Continuous delivery promotes the image of a released commit,
  so a version must always name the same commit. A tag ruleset blocks deleting,
  moving and force-pushing `v*` tags, without any bypass. Restricting tag
  creation to the release workflow would need the workflow to bypass the
  ruleset, and GitHub rejects the built-in GitHub Actions app as a bypass actor
  in repositories owned by a personal account. A dedicated GitHub App with its
  own token could enforce it, but adds a private key to manage for a project
  where only the maintainer can push tags; it can be added later without
  changing the ruleset's other rules.
- **Decision (2026-12-14): Scope of v1.0.0 by top task.** The top tasks in
  `docs/ux/users-and-tasks.md` define the frontend scope. A configurable Clan
  Games target (#55) and donations (#56) are part of v1.0.0: the target answers
  the most important leader task, and donations existed in the previous system.
  Clan families (#57), tracking clans on request (#58), user accounts with
  clan visibility settings (#60) and personal views (#61) follow later. v1.0.0
  has no login: all data is public game data, so accounts would only add
  personal data and attack surface before they are needed.
- **Decision (2026-12-14): v1.0.0 keeps room for access control.** Accounts and
  per-clan visibility (#60) will come after v1.0.0. Until then: API resources
  stay scoped by clan or player tag, so visibility can be checked in one place
  per resource; cache headers are set centrally in `CacheHeaders`, so responses
  can become `private` without touching controllers; the frontend does not
  cache rendered pages in a way that would later serve one user's view to
  another. Players will prove ownership with the game's API token verification
  instead of a password tied to a game account.
- **Decision (2026-12-14): Clan Games targets are stored and judged when read.**
  Targets live in `clan_games_targets`, filled from configuration now and from
  clan settings after #60, with the same rule as events: once valid, a target
  never changes, so past events keep the target they were judged by. Whether a
  player reached the target is computed when results are read, from the stored
  points, the Town Hall level at the baseline and the clan's membership at the
  start of the event, so changing a target or correcting memberships needs no
  recomputation. Membership is read through the new `MembershipHistory`
  interface of `clans`; if a clan's members were not observed yet at the start
  of an event, nobody is marked as joined late. A target above an event's
  points cap stops the application at startup, because such a target could
  never be reached and is a configuration mistake.
- **Decision (2026-12-14): Clan Games progress is stored as counter values.**
  Points per day and the progress of a player come from the observed values
  of the lifetime counter during an event (`clan_games_observations`), not
  from stored increments. Points are derived when read, relative to the
  result's baseline and capped, so observations arriving out of order and a
  more exact baseline that arrives later need no rewrite. Only changed values
  are stored. Event days start with the event and last 24 hours; points count
  for the day of the first observation that shows them, so their time is
  accurate to the collection interval (15 minutes during the Clan Games).
  Observations after the end count for the last day. (Results without stored
  observations were changed on 2026-12-24, see below.)
- **Decision (2026-12-14): Donations are gains between member lists.**
  Donations come from the `donations` and `donationsReceived` counters of the
  clan member list, which is now collected every 5 minutes instead of every
  30. The game resets these counters when a player changes clans and at the
  end of a season, so ClanStats stores the gain between two snapshots instead
  of counter values: a decrease, or a member missing from the previous
  snapshot, counts from zero, and a short visit to another clan loses at most
  what happened between the last snapshot and leaving. A reset of most active
  members at once starts a new season. Lifetime achievements were considered
  instead, because they never reset, but they need a request per player, and
  it is not verified that they count troops the way the game's donation
  counter does; with a 5-minute interval the counters lose little. Snapshots
  are processed in fetch order per clan; an older one is ignored. Days are UTC
  days.
- **Decision (2026-12-14): Donation seasons are calendar months for now.**
  This replaces the detected season starts of the previous decision. The
  sources on the game's reset schedule disagree, and detection per clan is
  unreliable for small or quiet clans. Until a fixed rule is derived from the
  raw snapshots, seasons are calendar months (UTC): the default period of a
  clan's donations is the current month, and `/donations/seasons` lists
  months. Gains are not affected, because a decrease counts from zero
  whatever its cause. Resets of most members at once are still logged, as a
  starting point for finding the rule; the raw snapshots are kept for 12
  months.
- **Decision (2026-12-14): Integration tests run without background work,
  with a fixed clock and an empty database.** A test execution listener
  (`TestIsolation`) sets the test clock back and empties all tables before
  every test, so no test sees what another one left behind. Collector workers
  and scheduled tasks are off (`clanstats.collector.workers=0`,
  `clanstats.scheduling.enabled=false`); tests drive them directly. Listeners
  of events between modules run synchronously in tests, so their results are
  visible without waiting. In production, they stay asynchronous; their
  concurrency is covered by idempotence and the event publication registry,
  not by these tests.
- **Decision (2026-12-14): Clan War League wars are stored with the regular
  wars.** The collector fetches each tracked clan's league group and every war
  tag listed in its rounds (`league_group`, `league_war` jobs). League wars use
  the same tables as regular wars, marked with their group (season) and round,
  so participants, attacks and the war endpoints work for both. Wars of a
  round between other clans are fetched once, then only after the league;
  league war jobs not listed in a group for a day expire. Missed attacks count
  only in ended wars. Earlier wars are no longer ended as "end missed" by a
  league war, because league rounds overlap. A league war fetched before its
  group was stored is skipped until its next fetch.
- **Decision (2026-12-14): Raid Weekends list every member of the clan.** The
  collector fetches each tracked clan's two latest Raid Weekends
  (`capital_raids` job): every `raid-interval` (1 h) while one is ongoing and
  right after its end, otherwise every `raid-idle-interval` (6 h). The API
  lists only members who attacked; ClanStats adds the members of the clan at
  the end of the weekend (or now, while it is ongoing) who did not attack,
  with the base attack limit of that weekend's attackers (5 if nobody
  attacked) unused. Bonus attacks count only for members who attacked. If the
  clan's members were not observed then, only the attackers are listed.
  Rewards are stored only once a weekend has ended.
- **Decision (2026-12-14): Clan families are configuration, not data.** A
  family groups tracked clans per installation (`clanstats.families`); each
  clan belongs to at most one family, and the application refuses to start
  otherwise. Families are not stored, so regrouping the clans changes their
  history as well. A family's history is computed when read from the modules
  of its clans: Clan Games points per event (the last 12 events), ended wars
  per month and members at the end of each month (the last 12 months). A
  clan whose members were not observed yet in a month counts as unknown, not
  as zero.
- **Decision (2026-12-15): A late join is a detail, not a target status.**
  This replaces the `joined_late` status of the decision on Clan Games
  targets. Players who join the clan while the event runs can still earn
  points, so the status depends only on points and target: `in_progress`
  while the event runs, then `reached` or `missed`. Results carry the late
  join separately (`lateJoin`: when, on which event day, how much time was
  left), so a leader can judge a missed target themselves. A join counts as
  late only if the clan's members at the start are known and the player was
  not among them. The removed enum value is not a breaking change for
  clients (checked with oasdiff).
- **Decision (2026-12-15): Design agreed with clickable prototypes before
  building pages.** A style direction, a design-system sheet and clickable
  phone and desktop prototypes were reviewed and approved first, so pages are
  built against an agreed look instead of being reworked after review. The
  result is recorded in `docs/ux/design.md`: Clean Arena (light) and Night
  Raid (dark), blue for actions in both themes, gold only for progress, stars
  and rewards, separate desktop layouts instead of stretched phone screens,
  and earlier periods reachable from every period view.
- **Decision (2026-12-15): Own design system instead of a component library.**
  The pages need few interactive widgets; tokens as CSS custom properties,
  shared classes and small signal-based components keep the bundle small and
  the look consistent. Angular CDK is added only when a widget needs its
  accessibility behavior (for example a menu or dialog).
- **Decision (2026-12-15): Compile-time translations with a path per
  language.** Angular's built-in i18n produces one build per language, so no
  translation runtime is shipped and server-rendered pages are in the right
  language for search engines and link previews. Switching the language loads
  the same page under the other prefix. English is the source language because
  all repository content is English; the build fails on a missing German
  translation.
- **Decision (2026-12-25): Switching the language stays a page load, made
  soft.** The page in the other language fades in, keeps the settings open and
  stays at the same place; session storage carries this over. A change without
  a page load would need a translation library at runtime for all texts, for
  something visitors do once. Browsers without view transitions between
  documents switch without the fade.
- **Decision (2026-12-25): Translated parts are hydrated.** Angular hydrates
  components with translated texts only with `withI18nSupport()`. Without it,
  the browser dropped the content rendered on the server and built it again,
  and every page was empty for a moment. It adds about 2 kB to the initial
  bundle.
- **Decision (2026-12-15): Fonts are served by the application.** Inter and
  Lilita One are bundled from npm packages (SIL Open Font License), so pages
  make no requests to third-party font services and reveal no visitor
  addresses to them.
- **Decision (2026-12-15): Theme choice stays in the browser.** Light, dark or
  the system setting is stored in local storage and applied by a small inline
  script before the first paint. Server-rendered pages follow the system
  setting, so a shared page never depends on another visitor's choice.
- **Decision (2026-12-15): Frontend mutation testing covers logic modules.**
  Stryker mutates plain TypeScript modules whose specs run without the Angular
  build (navigation, formatting, domain rules). Components are covered by
  component tests but not mutated, because mutating them would need a second
  Angular compiler setup for Vitest. Domain logic therefore lives in plain
  functions next to the components that use it.
- **Decision (2026-12-15): Every period has its own URL.** Clan Games, league
  seasons and donation seasons are addressed by month (`/clan-games/2026-12`),
  wars by the start of their preparation day and Raid Weekends by their start,
  the keys the API uses. A page without a key shows the newest period. Links
  to a period can be shared, and the period switcher is a pair of links that
  work without scripts.
- **Decision (2026-12-15): Dates in UTC, times relative.** Dates are written in
  UTC, the time zone of the game's events, so that the server and the browser
  render the same text. Times of day are not shown; running periods count down
  ("ends in 6 h 12 min") instead.
- **Decision (2026-12-15): One war page for regular and league wars.** The
  clan war page steps through all wars, like the war tab of the game; league
  wars name their round. The league page lists the rounds of a season and
  links each to its war.
- **Decision (2026-12-15): Clan pages share one frame.** The routes under
  `/clans/<tag>` have a parent that loads the clan once and answers 404 for an
  unknown clan, so that every page shows the clan's name without asking for it
  again. A player's page shows the navigation of the player's clan.
- **Decision (2026-12-15): Legal pages from the installation.** Imprint,
  privacy policy and terms depend on the operator and must not be in the
  public repository. The server reads them from a directory given by
  `CLANSTATS_LEGAL_DIR`, which keeps them out of the image and lets operators
  change them without a release. Angular's sanitizer removes scripts and
  styles; opened directly, the documents are served with a sandbox policy.
- **Decision (2026-12-15): The clan's top Clan Games tier is a constant.** The
  API does not report the clan reward tiers, so the clan progress bar uses the
  highest tier, 50,000 points (verify against the game), as its maximum.
- **Decision (2026-12-15): The visitor reloads for a new version.** The service
  worker downloads a new version in the background and the application offers
  "Reload". Switching versions in a running page could mix files of two
  builds; reloading on the visitor's command avoids that without losing what
  they are reading. Only a broken cache (files of the cached version missing on
  the server) reloads at once. Page requests use the network first, so server
  rendering and current data stay the default; the cached shell is the offline
  fallback.
- **Decision (2026-12-15): End-to-end tests with invented data, not
  staging.** Browser tests run in CI against the production build behind a
  small router that answers `/api` with invented data. They need no running
  installation, no secrets and no real player data, so they can run for every
  pull request, including those from forks. Times in the data are relative to
  the start of the test, so the tests do not depend on the date.
- **Decision (2026-12-15): Accessibility checks fail CI.** axe-core checks every
  page against WCAG 2.2 AA in the light and the dark design on a desktop and a
  phone. On phones the tab bar covers content that scrolls by; axe would count
  a link under it as too small, so target sizes are checked with the tab bar in
  the page flow. Focused elements stop above the tab bar (`scroll-padding`).
- **Decision (2026-12-16): Vulnerable tool dependencies are overridden.**
  Stryker and openapi-typescript (through `@redocly/openapi-core`) pin
  `minimatch` and `qs` versions with known advisories, and no newer release
  of either tool moves on. `package.json` overrides them inside those two
  tools only, to the patched releases of the same packages. For `qs` that is
  the same major version. For `minimatch` it is a newer major: Stryker uses
  its named exports, which are unchanged. Redocly calls it only to match
  configured headers for remote references, which this project does not use.
  `npm run api:check` and a Stryker dry run confirm both tools still work.
  Remove an override once the tool ships the fix itself.
- **Decision (2026-12-16): Players are excluded by configuration, not by a
  form.** Public game data of a player is pseudonymous personal data: the tag
  identifies an account, and clan members often know who plays it. A player
  who objects to the processing is listed in `CLANSTATS_EXCLUDED_PLAYERS` by
  the operator; requests arrive through the contact in the legal notice. A
  self-service form would need a way to prove that someone owns an account,
  which the Clash of Clans API does not offer to this application. Without the
  list, the next collection would bring the data back. Attacks against an
  excluded player keep their result with `#0` as the target (no real tag
  starts with `0`), so that other players do not appear to have missed an
  attack.
- **Decision (2026-12-16): Privacy policy as a template, not as a page.**
  Who operates an installation, where it is hosted and how long logs and
  backups are kept differ per installation, and the policy must name them. The
  repository therefore contains templates in German and English that describe
  what ClanStats itself processes (`docs/legal/`); the operator fills them in
  and puts them into `CLANSTATS_LEGAL_DIR`. The templates change with the data
  processing.
- **Decision (2026-12-16): Pull-based deployment with GitHub deployment
  statuses.** A workflow that connects to the hosts would need network access
  to them and credentials in GitHub, and its configuration would reveal how
  the hosts are reached. Instead the hosts fetch deployment requests from the
  GitHub Deployments API with a token that can only read and write
  deployments, and report the result there, so the workflow run and the
  Environments page still show what runs where and whether it worked. The
  agent enforces the rules itself (workflow-created requests, commits on
  `main`, images by digest from the project's registry, staging before
  production), because deployments created through the API are not subject to
  environment protection rules. It is a single Python file without
  dependencies, tested with unit tests and an end-to-end test against real
  containers in CI.
- **Decision (2026-12-16): A release is the approval for production.** The
  project has one maintainer, so a second approval step after starting a
  release would only repeat the same decision. Only the repository owner may
  start a release or deploy to production, and the Deploy workflow and the
  agent refuse images that did not succeed on staging. Staging is checked by
  the agent's smoke test after every deployment; the browser end-to-end tests
  run with invented data on every pull request and cannot make assertions
  about the real data on staging. Automatic deployments are switched on with
  repository variables, so CI does not wait for hosts that do not exist yet.
- **Decision (2026-12-17): Ansible for provisioning, nftables for the
  firewall.** A playbook can be run again to change a host, while cloud-init
  only runs on first boot; the installation's inventory stays private and
  feeds the generic role. Only built-in Ansible modules are used, so nothing is
  downloaded from Ansible Galaxy. Docker publishes ports through its own
  forwarding rules, which bypass input rules such as ufw's; the firewall is
  therefore an nftables table of its own that filters the published router
  and metrics ports on the forward path and leaves Docker's tables alone. It
  has its own systemd unit, because Ubuntu's `nftables.service` flushes the
  whole ruleset on restart and would remove Docker's rules with it. CI
  provisions its disposable runner and tests the firewall from a separate
  network namespace.
- **Decision (2026-12-17): WAL archiving with restic instead of pgBackRest.**
  pgBackRest must run inside the PostgreSQL container, so it would need an own
  database image that CI builds, publishes and deploys with every release.
  The official image already archives WAL with `archive_command` and takes base
  backups with `pg_basebackup`; restic, installed on the host, copies both
  encrypted and deduplicated to any off-site storage and applies the
  retention. The restore replays the archived WAL with `restore_command`.
- **Decision (2026-12-18): Node.js 26 and no dependency install scripts.**
  Node.js 26 has been the active LTS line since October 2026, and Angular 22
  supports it, so CI, the frontend image and the release tooling move from 24
  to 26. `@types/node` follows the runtime major version. npm 11 asks which
  packages may run install scripts; none needs one, because esbuild, lmdb,
  msgpackr-extract and @parcel/watcher ship prebuilt binaries as optional
  dependencies. `allowScripts` in `frontend/package.json` therefore denies
  them all, which also keeps a compromised release of one of them from running
  code during `npm ci`.
- **Decision (2026-12-18): SonarQube Cloud analyses in CI, not automatically.**
  Automatic analysis needs no token but cannot import test coverage, so a
  workflow runs the tests and the scanner. Its token is a repository secret;
  pull requests from forks and Dependabot get no secrets, so the analysis runs
  on pushes to `main` and on pull requests from branches of this repository,
  and `pull_request_target` stays forbidden. The job is part of `ci` and fails
  with the quality gate, so a red gate blocks merging; for forks and Dependabot
  it is skipped, which `ci` accepts, and their changes are checked on `main`.
  Backend and frontend form one project, and new code is everything since the
  latest release tag.
- **Decision (2026-12-18): Resolve all SonarQube Cloud findings and pin Gradle
  dependencies.** The first analysis of `main` found 28 issues. Real ones are
  fixed in the code, among them regular expressions that backtrack over runs
  of slashes (a slow request path for the server-side rendering). Findings that
  do not apply are marked where they are: `# NOSONAR` with a reason on file
  modes of configuration without secrets, and
  `sonar.issue.ignore.multicriteria` with a reason for rules that misread the
  code. Gradle dependency locking pins transitive backend dependencies in
  `gradle.lockfile`; Dependabot updates it.
- **Decision (2026-12-18): Minimum test coverage in CI, raised and never
  lowered.** The free plan of SonarQube Cloud cannot change its quality gate,
  whose coverage condition applies to new code only. CI therefore enforces a
  minimum for the whole backend (JaCoCo, unit and integration tests, without
  generated jOOQ code) and the whole frontend (Vitest), just below the
  coverage reached. It applies to every pull request, from forks and
  Dependabot too.
- **Decision (2026-12-18): Imprint and terms of use as templates, like the
  privacy policy.** Every installation needs all three legal pages, and only
  the operator's details differ. The terms allow personal and non-commercial use of the
  website and the API, also automated, as long as it does not impair the
  operation; the AGPL, not the terms, governs the source code. The imprint
  does not repeat the Fan Content Policy notice, which every page shows.
- **Decision (2026-12-18): Legal templates follow Austrian law.** The
  installation the templates are written for is operated from Austria. As a
  non-commercial website whose statistics are not suited to influence public
  opinion, it needs only the small disclosure of § 25(5) of the Media Act
  (name and place of residence, no street address); the information duties of
  the E-Commerce Act apply to commercial services. The privacy policy names
  the Austrian Data Protection Authority and § 165(3) of the Telecommunications
  Act 2021 for browser storage, the terms name Austrian law. The German texts
  address the reader formally, as legal texts usually do.
- **Decision (2026-12-18): A recompute never deletes what it cannot derive
  again.** Recomputing deletes derived statistics and derives them again from
  raw snapshots, which are kept for 12 months while statistics are kept
  indefinitely. Each recompute therefore first looks up the oldest observation
  behind what it would delete (the baselines of a Clan Games event, the last
  updates of the wars in a period, the observations behind a clan's donations,
  the last updates of its Raid Weekends) and refuses with
  `IncompleteSnapshotsException` if it is older than the oldest stored
  snapshot. The check uses the data, not a fixed period, so that a period that
  starts before the first snapshot can still be recomputed when nothing in it
  is older. It also protects statistics that were never derived from stored
  snapshots, such as imported history.
- **Decision (2026-12-23): Releases approve their size, betas stay off
  production.** The version follows from the commit titles, so a mistyped title
  could publish an unintended major version that immutable tags make permanent.
  The Release workflow therefore refuses a major release unless it is switched
  on, and a minor one if it is switched off. Betas are GitHub pre-releases of
  `main` commits, numbered by the workflow instead of a semantic-release
  pre-release branch, because there is only `main`. They are not deployed
  to production, which runs stable versions.
- **Decision (2026-12-25): A beta is deployed to staging.** Staging usually runs
  its commit already, but was deployed before the beta existed and so cannot name
  it. Deploying the beta again shows its version on the website; the next `main`
  commit replaces it.
- **Decision (2026-12-25): The release flow comes from Gantryline.** The projects
  of the owner share the planning and the publication of a release instead of
  copies of it. A release plans and tags the commit it was started for, so a merge
  does not disturb it, and it is published only after its images are tagged.
- **Decision (2026-12-24): Clan Games events follow a monthly schedule.** An
  event had to be configured by hand, and a forgotten one lost the month,
  because a baseline from before the start cannot be observed later. The game
  has held the Clan Games from the 22nd to the 28th for years, so the schedule
  is on by default; days, time and points cap are configurable, and a listed
  event replaces the scheduled one of its month. A scheduled event is only
  created before it starts. An installation that starts during an event
  therefore does not count it incompletely, and imported history for that
  month finds no event in its way.
- **Decision (2026-12-24): Targets are fixed or grow with the Town Hall
  level.** Listing points for every Town Hall level was possible, but long.
  `points-per-town-hall-level` expands to those rows when the target is
  stored, so the stored model and past judgements stay as they are.
- **Decision (2026-12-24): The server searches players.** The start page
  loaded the member list of every clan and so could not find former members.
  `GET /players?query=` searches the names and tags of everyone ClanStats has
  statistics of. Opponents in wars are not in the `players` table and are not
  found. The visitor's text is matched literally, and at least two characters
  are needed. A scan is fast enough for some thousand players; an index can
  follow when it is not.
- **Decision (2026-12-24): No points per day without observations.** Of
  imported events only the totals are known. Crediting them to the day of the
  latest observation showed a day on which everything happened. The API now
  returns empty lists for them, and the website leaves the chart out.
- **Decision (2026-12-25): The visit history stays in the browser.** The start
  page shows returning visitors the clans they visited and the results they
  opened from the search. Both lists are kept in local storage, at most 20
  entries each, and each can be cleared on the start page. The server never learns
  them: it renders the page of a first visit, which a small inline script keeps
  hidden for returning visitors until the history is loaded. The operator's
  privacy policy has to mention the history.
- **Decision (2026-12-25): The start page may be decorative.** Other pages show
  data without decoration. The start page is where visitors learn what ClanStats
  is, so it shows the logo in a painted scene instead of a small icon. The
  pictures are CSS backgrounds: a visitor downloads only those of the own screen
  size and theme, and the page works without them.
- **Decision (2026-12-25): The scene of the start page follows the visitor's
  clock.** Day and night make the page livelier than a scene bound to the theme,
  and visitors who dislike the mix can bind it to the theme. Fixed hours (7 am to
  7 pm) need no location. The server does not know the visitor's time, so it
  renders the scene of the theme, and the inline script in `index.html` corrects
  it before the first paint. The choice is kept in local storage.
