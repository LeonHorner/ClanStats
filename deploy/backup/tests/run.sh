#!/usr/bin/env bash
# Restore test: backs up a database run by deploy/compose.yaml with clanstats-backup, loses the
# whole host (database volume and local backups), restores from the off-site repository and checks
# that every row is back, including rows written after the last base backup. Also restores a
# logical dump into a fresh database. Runs as root (the WAL archive belongs to the postgres user).
# Usage: sudo deploy/backup/tests/run.sh
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
deploy=$(cd "$here/../.." && pwd)
work=$(mktemp -d)
export CLANSTATS_DEPLOY_DIR="$work/environment"
export CLANSTATS_BACKUP_DIR="$work/backups"
export CLANSTATS_METRICS_DIR="$work/metrics"
export RESTIC_REPOSITORY="$work/offsite"
export RESTIC_PASSWORD=restore-test
backup="$deploy/backup/clanstats-backup"

compose() {
  docker compose --project-directory "$CLANSTATS_DEPLOY_DIR" --env-file "$CLANSTATS_DEPLOY_DIR/clanstats.env" \
    --env-file "$CLANSTATS_DEPLOY_DIR/images.env" "$@"
}
sql() { compose exec -T postgres psql -U clanstats -d clanstats -tAc "$1" | tr -d '\r'; }
expect() {
  if [ "$2" != "$3" ]; then echo "FAILED: $1: expected '$2', got '$3'" >&2; exit 1; fi
  echo "ok: $1"
}
cleanup() {
  compose down --volumes >/dev/null 2>&1 || true
  docker rm -f clanstats-restore-target >/dev/null 2>&1 || true
  rm -rf "$work"
}
trap cleanup EXIT

mkdir -p "$CLANSTATS_DEPLOY_DIR" "$CLANSTATS_BACKUP_DIR/wal" "$CLANSTATS_METRICS_DIR"
chown 70:70 "$CLANSTATS_BACKUP_DIR/wal"
cp "$deploy/compose.yaml" "$CLANSTATS_DEPLOY_DIR/"
cat > "$CLANSTATS_DEPLOY_DIR/clanstats.env" <<ENV
CLANSTATS_DB_USER=clanstats
CLANSTATS_DB_PASSWORD=restore-test
CLANSTATS_PUBLIC_HOST=localhost
CLANSTATS_WAL_ARCHIVE=$CLANSTATS_BACKUP_DIR/wal
ENV
# Only the database runs in this test; the application images are never started.
printf 'CLANSTATS_BACKEND_IMAGE=unused\nCLANSTATS_FRONTEND_IMAGE=unused\n' > "$CLANSTATS_DEPLOY_DIR/images.env"

compose up -d --wait postgres >/dev/null
sql "create table rows (id int primary key)" >/dev/null
sql "insert into rows values (1)" >/dev/null

"$backup" base
expect "a base backup is stored locally" "1" "$(find "$CLANSTATS_BACKUP_DIR/base" -name 'base-*.tar.gz' | wc -l | tr -d ' ')"
expect "it is stored off-site" "1" "$(restic snapshots --json | jq length)"
grep -q '^clanstats_backup_last_success_timestamp_seconds [0-9]' "$CLANSTATS_METRICS_DIR/clanstats_backup.prom"
echo "ok: monitoring sees the successful backup"

sql "insert into rows values (2)" >/dev/null
sql "select pg_switch_wal()" >/dev/null
for _ in $(seq 1 30); do
  [ "$(sql "select archived_count > 0 and last_failed_wal is null from pg_stat_archiver")" = t ] && break
  sleep 1
done
"$backup" sync
"$backup" dump > "$work/dump.pgc"

"$backup" base
"$backup" base
expect "only the newest base backups stay on the host" "2" "$(find "$CLANSTATS_BACKUP_DIR/base" -name 'base-*.tar.gz' | wc -l | tr -d ' ')"
sql "insert into rows values (3)" >/dev/null
sql "select pg_switch_wal()" >/dev/null
sleep 2
"$backup" sync

# The host is lost: the database and every local backup are gone; only the off-site copy remains.
compose down --volumes >/dev/null
find "$CLANSTATS_BACKUP_DIR" -mindepth 1 -delete
mkdir -p "$CLANSTATS_BACKUP_DIR/wal"

"$backup" restore
expect "the restored database has every row, also those after the last base backup" "1,2,3" \
  "$(sql "select string_agg(id::text, ',' order by id) from rows")"
expect "the restored database accepts writes" "INSERT 0 1" \
  "$(compose exec -T postgres psql -U clanstats -d clanstats -c "insert into rows values (4)" | tr -d '\r')"

# A dump taken before a deployment replaces the database, including partitioned tables, whose
# constraints pg_restore --clean cannot drop, and objects created since.
sql "create table parts (id int, at date, primary key (id, at)) partition by range (at)" >/dev/null
sql "create table parts_2027 partition of parts for values from ('2027-01-01') to ('2028-01-01')" >/dev/null
sql "insert into parts values (1, '2027-01-22')" >/dev/null
"$backup" dump > "$work/before.dump"
sql "insert into parts values (2, '2027-01-23')" >/dev/null
sql "create table added_later (id int)" >/dev/null
head -c 2000 "$work/before.dump" > "$work/broken.dump"
if "$backup" rollback "$work/broken.dump" 2>/dev/null; then echo "FAILED: a broken dump is refused" >&2; exit 1; fi
expect "a broken dump changes nothing" "2" "$(sql "select count(*) from parts")"
for attempt in first second; do
  "$backup" rollback "$work/before.dump"
  expect "the $attempt rollback brings back the dump" "1|1,2,3,4|f" \
    "$(sql "select (select count(*) from parts), (select string_agg(id::text, ',' order by id) from rows), to_regclass('added_later') is not null")"
  "$backup" dump > "$work/before.dump"
done

# A logical dump, as copied to a maintainer machine, restores into a fresh database.
docker run -d --name clanstats-restore-target -e POSTGRES_PASSWORD=x \
  postgres:19-alpine@sha256:c11abae8b93955fd349fc6aa13cb13b950b8dd7a9317ed11d48f87446a2e641b >/dev/null
until docker exec clanstats-restore-target pg_isready -U postgres >/dev/null 2>&1; do sleep 1; done
sleep 2
docker exec -i clanstats-restore-target pg_restore -U postgres -d postgres --no-owner < "$work/dump.pgc"
expect "a dump restores into a fresh database" "1,2" \
  "$(docker exec clanstats-restore-target psql -U postgres -tAc "select string_agg(id::text, ',' order by id) from rows")"

echo "Backup and restore test passed"
