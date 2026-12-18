#!/usr/bin/env bash
# Starts the backend and frontend images with a temporary PostgreSQL and waits until both report
# healthy. Usage: tools/images/smoke-test.sh <backend image> <frontend image>
set -euo pipefail

backend=${1:?backend image}
frontend=${2:?frontend image}
prefix="clanstats-smoke-$$"

cleanup() {
  docker rm -f "$prefix-db" "$prefix-backend" "$prefix-frontend" >/dev/null 2>&1 || true
  docker network rm "$prefix" >/dev/null 2>&1 || true
}
trap cleanup EXIT

wait_healthy() {
  local name=$1
  for _ in $(seq 1 60); do
    if [[ "$(docker inspect --format '{{.State.Health.Status}}' "$name")" == healthy ]]; then
      echo "$name is healthy"
      return 0
    fi
    if [[ "$(docker inspect --format '{{.State.Running}}' "$name")" != true ]]; then
      break
    fi
    sleep 3
  done
  echo "$name did not become healthy" >&2
  docker logs "$name" 2>&1 | tail -50 >&2
  return 1
}

docker network create "$prefix" >/dev/null
docker run -d --name "$prefix-db" --network "$prefix" \
  -e POSTGRES_USER=clanstats -e POSTGRES_PASSWORD=clanstats -e POSTGRES_DB=clanstats \
  postgres:19-alpine >/dev/null
until docker exec "$prefix-db" pg_isready -U clanstats -d clanstats >/dev/null 2>&1; do sleep 1; done

docker run -d --name "$prefix-backend" --network "$prefix" \
  -e CLANSTATS_DB_URL="jdbc:postgresql://$prefix-db:5432/clanstats" "$backend" >/dev/null
docker run -d --name "$prefix-frontend" --network "$prefix" -e NG_ALLOWED_HOSTS=localhost "$frontend" >/dev/null

wait_healthy "$prefix-backend"
wait_healthy "$prefix-frontend"
