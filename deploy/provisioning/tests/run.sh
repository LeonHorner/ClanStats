#!/usr/bin/env bash
# Provisions this machine (a disposable CI runner) and checks the result:
# the first run without settings, then with settings, then once more without changes.
# Usage: sudo deploy/provisioning/tests/run.sh
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
cd "$here/.."
playbook() {
  ansible-playbook -i tests/inventory.yml playbook.yml \
    -e clanstats_github_token=test-token -e clanstats_backup_password=test-password
}

playbook
"$here/verify.sh" without-settings

echo "CLANSTATS_DB_PASSWORD=test" > /srv/clanstats/environment/clanstats.env
playbook
"$here/verify.sh" with-settings

playbook | tee /tmp/clanstats-provisioning-rerun.log
grep -Eq 'localhost +: ok=[0-9]+ +changed=0 ' /tmp/clanstats-provisioning-rerun.log \
  || { echo "FAILED: a second run changed something" >&2; exit 1; }
echo "ok: a second run changes nothing"
