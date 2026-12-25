#!/usr/bin/env bash
# End-to-end test of the deployment: the agent deploys real images with deploy/compose.yaml,
# makes a backup before the second deployment and restores the previous version when a deployment
# fails. GitHub is replaced by fake_github.py and the registry by a local one.
# Usage: deploy/agent/e2e/run.sh <backend image> <frontend image>
set -euo pipefail

backend=${1:?backend image}
frontend=${2:?frontend image}
here=$(cd "$(dirname "$0")" && pwd)
deploy=$(cd "$here/../.." && pwd)
work=$(mktemp -d)
registry_port=5055
api_port=5056
prefix="localhost:${registry_port}/example/clanstats-"
sha_main="1111111111111111111111111111111111111111"
sha_other="2222222222222222222222222222222222222222"

cleanup() {
  if [ -f "$work/env/compose.yaml" ]; then
    docker compose --project-directory "$work/env" --env-file "$work/env/clanstats.env" \
      --env-file "$work/env/images.env" down --volumes >/dev/null 2>&1 || true
  fi
  docker rm -f clanstats-e2e-registry >/dev/null 2>&1 || true
  [ -n "${api_pid:-}" ] && kill "$api_pid" 2>/dev/null || true
  rm -rf "$work"
}
trap cleanup EXIT

# A registry with the images, so that they can be deployed by digest.
docker run -d --name clanstats-e2e-registry -p "127.0.0.1:${registry_port}:5000" \
  registry:3@sha256:41d26afe8fcc6a4207477775043700b6a3af939268b9d5b44b8af9bd6aeef2c0 >/dev/null
for _ in $(seq 1 30); do curl -sf "http://localhost:${registry_port}/v2/" >/dev/null && break; sleep 1; done
digest() {
  docker tag "$1" "${prefix}$2:e2e"
  docker push -q "${prefix}$2:e2e" >/dev/null
  docker inspect --format '{{range .RepoDigests}}{{println .}}{{end}}' "${prefix}$2:e2e" | grep "^${prefix}$2@"
}
backend_ref=$(digest "$backend" backend)
frontend_ref=$(digest "$frontend" frontend)

# The environment directory as an operator sets it up.
mkdir -p "$work/env/router" "$work/env/legal" "$work/backups/wal"
# Writable for the postgres user of the image, without root (the provisioning makes it its owner).
chmod 0777 "$work/backups/wal"
cp "$deploy/compose.yaml" "$work/env/"
cp "$deploy/router/nginx.conf" "$work/env/router/"
cat > "$work/env/clanstats.env" <<ENV
CLANSTATS_DB_USER=clanstats
CLANSTATS_DB_PASSWORD=e2e-password
CLANSTATS_PUBLIC_HOST=staging.example.test
CLANSTATS_HTTP_BIND=127.0.0.1:18090
CLANSTATS_METRICS_BIND=127.0.0.1:18091
CLANSTATS_WAL_ARCHIVE=$work/backups/wal
ENV
echo "e2e-token" > "$work/token"

deployment() { # id sha creator backend frontend
  printf '{"id": %s, "sha": "%s", "environment": "staging", "creator": {"login": "%s"}, "payload": {"backend": "%s", "frontend": "%s"}}' "$@"
}
write_state() { # deployments [tags]
  printf '{"main": ["%s"], "tags": [%s], "statuses": {}, "deployments": [%s]}' "$sha_main" "${2:-}" "$1" > "$work/state.json"
}
states() { # id: the states reported for the deployment
  python3 -c "import json,sys; print(' '.join(s['state'] for s in json.load(open(sys.argv[1]))['statuses'].get(sys.argv[2], [])))" "$work/state.json" "$1"
}
shown_version() { # the version in the footer of the website
  curl -s -H 'Host: staging.example.test' http://127.0.0.1:18090/en/ | grep -o 'Version [0-9a-f.]*' | head -1
}
expect() { # description expected actual
  if [ "$2" != "$3" ]; then echo "FAILED: $1: expected '$2', got '$3'" >&2; exit 1; fi
  echo "ok: $1"
}
agent() {
  CLANSTATS_REPOSITORY=example/clanstats CLANSTATS_ENVIRONMENT=staging CLANSTATS_IMAGE_PREFIX="$prefix" \
    CLANSTATS_DEPLOY_DIR="$work/env" CLANSTATS_BACKUP_DIR="$work/backups" CLANSTATS_BASE_URL=http://127.0.0.1:18090 \
    CLANSTATS_ENVIRONMENT_URL=https://staging.example.test CLANSTATS_GITHUB_TOKEN_FILE="$work/token" \
    CLANSTATS_GITHUB_API_URL="http://127.0.0.1:${api_port}" python3 "$here/../clanstats_deploy.py"
}

write_state "$(deployment 1 "$sha_main" "github-actions[bot]" "$backend_ref" "$frontend_ref")"
python3 "$here/fake_github.py" "$api_port" "$work/state.json" & api_pid=$!
for _ in $(seq 1 30); do curl -sf "http://127.0.0.1:${api_port}/repos/x/deployments" >/dev/null && break; sleep 0.2; done

agent
expect "the first deployment succeeds" "in_progress success" "$(states 1)"
expect "the site answers through the router" "200" "$(curl -s -o /dev/null -w '%{http_code}' -H 'Host: staging.example.test' http://127.0.0.1:18090/de/)"
# The image names the commit it was built from, not the invented one of the deployment.
revision=$(docker inspect --format '{{index .Config.Labels "org.opencontainers.image.revision"}}' "$frontend")
expect "it shows the commit between two releases" "Version ${revision:0:7}" "$(shown_version)"
expect "the metrics listen on their own address" "200" "$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:18091/actuator/prometheus)"

write_state "$(deployment 1 "$sha_main" "github-actions[bot]" "$backend_ref" "$frontend_ref"), $(deployment 2 "$sha_other" "github-actions[bot]" "$backend_ref" "$frontend_ref")"
agent
expect "a commit that is not on main is rejected" "error" "$(states 2)"

write_state "$(deployment 3 "$sha_main" "github-actions[bot]" "$backend_ref" "$frontend_ref")" \
  "{\"name\": \"v1.2.3\", \"commit\": {\"sha\": \"$sha_main\"}}"
agent
expect "a later deployment succeeds" "in_progress success" "$(states 3)"
expect "it shows the version of the release" "Version 1.2.3" "$(shown_version)"
expect "it makes a backup first" "1" "$(find "$work/backups" -name 'clanstats-*.dump' -size +0 | wc -l | tr -d ' ')"

missing="${prefix}backend@sha256:$(printf '0%.0s' $(seq 1 64))"
write_state "$(deployment 4 "$sha_main" "github-actions[bot]" "$missing" "$frontend_ref")"
agent
expect "a deployment that cannot start fails" "in_progress failure" "$(states 4)"
expect "the previous version is restored" "CLANSTATS_BACKEND_IMAGE=$backend_ref" "$(grep BACKEND "$work/env/images.env")"
expect "the version is restored with it" "Version 1.2.3" "$(shown_version)"
expect "the site still answers" "200" "$(curl -s -o /dev/null -w '%{http_code}' -H 'Host: staging.example.test' http://127.0.0.1:18090/en/)"

echo "Deployment end-to-end test passed"
