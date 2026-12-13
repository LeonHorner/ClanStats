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

jOOQ code generation from the migrated schema is described once it is
introduced (issue #5).
