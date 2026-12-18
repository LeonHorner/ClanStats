#!/usr/bin/env bash
# Creates a backup on demand and copies it to this machine over SSH: a logical dump in the
# custom format of pg_dump, restorable with pg_restore into any PostgreSQL of the same or a newer
# major version. The SSH user needs sudo on the host.
# Usage: deploy/backup/pull-backup.sh <ssh destination> [target directory]
set -euo pipefail

destination=${1:?usage: pull-backup.sh <ssh destination> [target directory]}
target_dir=${2:-.}
file="$target_dir/clanstats-$(date -u +%Y%m%dT%H%M%SZ).pgc"

umask 077
# systemd-run reads the host's backup settings and streams the dump through SSH.
# shellcheck disable=SC2029 # the command is meant to be expanded here, it contains no variables
ssh "$destination" "sudo systemd-run --quiet --pipe --wait --collect \
  -p EnvironmentFile=/etc/clanstats/backup.env /usr/local/bin/clanstats-backup dump" > "$file.partial"
if [[ ! -s "$file.partial" ]]; then
  rm -f "$file.partial"
  echo "The dump is empty; nothing was saved." >&2
  exit 1
fi
mv "$file.partial" "$file"
if command -v pg_restore >/dev/null; then
  pg_restore --list "$file" >/dev/null && echo "The dump is readable by pg_restore."
fi
echo "Saved $file"
