#!/usr/bin/env bash
# Smoke test of the rem-home Docker image: runs it next to PostgreSQL in forward-auth (header)
# mode, waits until its HEALTHCHECK reports "healthy" and checks that it does not run as root,
# that the health endpoint is UP and that the API rejects unauthenticated requests.
#
# Usage: smoke-test-image.sh <image>
set -euo pipefail

image="${1:?usage: smoke-test-image.sh <image>}"
postgres_image="${POSTGRES_IMAGE:-postgres:18.7-alpine}"
timeout_seconds="${SMOKE_TIMEOUT_SECONDS:-120}"
network="rem-home-smoke"
subnet="172.28.0.0/24"
database="rem-home-smoke-db"
app="rem-home-smoke-app"
# Throwaway credentials of a database that only lives during this test.
database_password="smoke-test-only"

cleanup() {
  docker rm --force "${app}" "${database}" > /dev/null 2>&1 || true
  docker network rm "${network}" > /dev/null 2>&1 || true
}
trap cleanup EXIT

fail() {
  echo "::error::$1"
  echo "::group::rem-home logs"
  docker logs "${app}" 2>&1 || true
  echo "::endgroup::"
  exit 1
}

# wait_healthy <container>: waits until the container's health status is "healthy".
wait_healthy() {
  local container="$1" status deadline=$((SECONDS + timeout_seconds))
  while true; do
    status="$(docker inspect --format '{{.State.Health.Status}}' "${container}")"
    if [[ "${status}" == "healthy" ]]; then
      echo "${container} is healthy"
      return 0
    fi
    if [[ "$(docker inspect --format '{{.State.Running}}' "${container}")" != "true" ]]; then
      echo "${container} stopped (health: ${status})"
      return 1
    fi
    if ((SECONDS >= deadline)); then
      echo "${container} is not healthy after ${timeout_seconds}s (health: ${status})"
      return 1
    fi
    sleep 2
  done
}

docker network create --subnet "${subnet}" "${network}" > /dev/null

docker run --detach --name "${database}" --network "${network}" \
  --env POSTGRES_DB=remhome \
  --env POSTGRES_USER=remhome \
  --env POSTGRES_PASSWORD="${database_password}" \
  --health-cmd "pg_isready --username=remhome --dbname=remhome" \
  --health-interval 2s --health-timeout 5s --health-retries 30 \
  "${postgres_image}" > /dev/null
wait_healthy "${database}" || fail "PostgreSQL did not become healthy"

docker run --detach --name "${app}" --network "${network}" --publish 127.0.0.1:8080:8080 \
  --env SPRING_DATASOURCE_URL="jdbc:postgresql://${database}:5432/remhome" \
  --env SPRING_DATASOURCE_USERNAME=remhome \
  --env SPRING_DATASOURCE_PASSWORD="${database_password}" \
  --env REM_HOME_AUTH_MODE=header \
  --env REM_HOME_LOGOUT_URL=https://auth.example.com/logout \
  --env REM_HOME_TRUSTED_PROXIES="${subnet}" \
  "${image}" > /dev/null
wait_healthy "${app}" || fail "rem-home did not become healthy"

running_uid="$(docker exec "${app}" id -u)"
default_uid="$(docker run --rm --entrypoint id "${image}" -u)"
echo "uid of the running container: ${running_uid}; default uid of the image: ${default_uid}"
[[ "${running_uid}" != "0" && "${default_uid}" != "0" ]] || fail "the image runs as root"

health="$(curl --fail --silent --show-error http://127.0.0.1:8080/actuator/health)"
echo "health: ${health}"
[[ "${health}" == *'"status":"UP"'* ]] || fail "the health endpoint is not UP"

home_status="$(curl --silent --output /dev/null --write-out '%{http_code}' http://127.0.0.1:8080/api/home)"
echo "unauthenticated GET /api/home: ${home_status}"
[[ "${home_status}" == "401" ]] || fail "expected 401 from /api/home without identity headers"

echo "Smoke test passed"
