---
name: db-migration
description: Rules for changing the ClanStats PostgreSQL schema with Flyway - naming, compatibility with the running version (expand, migrate, contract), data migrations, partitioned tables and how to test migrations. Use whenever a change adds or modifies tables, columns, indexes, constraints or stored data.
---

# Database migrations

Flyway owns the schema. Hibernate-style schema generation is not used; the
application only works against a schema that Flyway migrations produced.

## Files

- Location: `backend/src/main/resources/db/migration/`.
- Name: `V<next number>__<snake_case_description>.sql`, for example
  `V3__add_player_history.sql`. Use the next free number on `main`; renumber
  if another pull request merged the same number first.
- **Never edit, rename or delete a migration that has been merged to `main`.**
  Fix mistakes with a new migration.
- One coherent change per migration. Comment non-obvious decisions in SQL.

## Schema conventions

- `snake_case` names; tables in plural (`players`, `clan_wars`).
- Every table has a primary key. Every foreign key has an index.
- Name constraints and indexes explicitly and readably:
  `pk_players`, `fk_war_attacks_war`, `uq_players_tag`, `ix_war_attacks_attacker`.
- Use `NOT NULL` unless absence is a valid state; use `timestamptz` for points
  in time (always UTC), `text` instead of length-limited `varchar` unless a
  limit is a business rule, `bigint` or `uuid` for surrogate keys.
- Time-series tables (snapshots, histories) are partitioned by time range.
  Create upcoming partitions ahead of time and document the retention.
- Player and clan tags use the `coc_tag` domain. Enumerations are `text` with a
  check constraint listing the `snake_case` values (`ck_<table>_<column>`).
- Name constraints `pk_`, `fk_`, `uq_`, `ck_`, `ex_` (exclusion) and indexes
  `ix_`, or `uq_` for unique indexes. `SchemaConventionsIT` fails on other
  names and on foreign keys without an index.
- Add a schema test for every constraint with a business rule, covering the
  boundary values (see `backend/src/integrationTest/.../schema`).

## Compatibility: expand, migrate, contract

During a deployment the previous application version may still run against the
new schema, and a rollback runs the previous version against it. Every
migration must therefore be compatible with the currently deployed version.

1. **Expand:** add new tables, nullable columns or columns with defaults, new
   indexes (use `CREATE INDEX CONCURRENTLY` on large tables in its own
   migration without a transaction).
2. **Migrate:** deploy code that writes to the new structure and backfill
   existing data, in batches for large tables.
3. **Contract:** remove the old structure in a later release, once no deployed
   version reads it.

Never rename or drop a column, or add a `NOT NULL` constraint without a
default, in the same release that changes the code using it.

## Data migrations

- Prefer recomputing derived data from raw snapshots over transforming it in
  SQL when the logic already exists in the application.
- Make data migrations idempotent and safe to run on an empty database.
- Long-running backfills run as application jobs, not inside a Flyway
  migration that blocks startup.

## Testing

- Integration tests apply all migrations to an empty PostgreSQL database
  (Testcontainers); this must always succeed.
- Add an integration test for every migration with a data change or a
  non-trivial constraint: insert representative data, apply, and assert the
  result.
- Check query plans (`EXPLAIN`) for new queries on large tables.

## jOOQ

Database access uses jOOQ with classes generated from the migrated schema.

- The Gradle task `generateJooq` starts a throwaway PostgreSQL container,
  applies all migrations and generates classes into `build/generated/jooq`
  (package `app.clanstats.jooq`). `compileJava` depends on it, so Docker is
  required to compile the backend. The task is skipped while the migrations
  are unchanged. Generated sources are never committed.
- After adding a migration, run `./gradlew compileJava` and use the new
  generated types; never write table or column names as strings.
- `app.clanstats.jooq` is an open Spring Modulith module. A module that
  accesses the database lists `jooq` in its `allowedDependencies` and only
  uses the tables it owns. Other modules' data is read through their public
  interface or events.
- Nullable columns generate JSpecify `@Nullable` accessors, so NullAway checks
  their use; declare columns `NOT NULL` whenever absence is not a valid state.
- Keep queries in repository classes in the module's internal package and
  return domain types, never generated records, from them.
- Bulk writes use batched statements or multi-row
  `INSERT … ON CONFLICT … DO UPDATE` (upsert) instead of one statement per row.
- Test repositories with `@JooqTest` and `IntegrationTestConfiguration`
  (integration test suite).
