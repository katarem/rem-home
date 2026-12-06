#!/usr/bin/env bash
# End-to-end smoke test of rem-home's OIDC mode against a real Authelia.
#
# It downloads Authelia (checksum verified), generates every secret, key and certificate at runtime in
# e2e/authelia/tmp/ (git-ignored), starts Authelia and rem-home on the loopback interface, seeds a few apps and
# logs in through the real authorization code flow with curl:
#   - alice (group jellyfin_user) only gets her apps on /api/home and is not an administrator;
#   - bob (group rem_home_admin) is an administrator on /api/me;
#   - POST /logout answers with Authelia's URL and ends the rem-home session.
# It prints "SMOKE OK" on success and exits non-zero otherwise.
#
# It never touches /etc/hosts: curl resolves auth.remhome.test with --resolve and the JVM with a private hosts file
# (-Djdk.net.hosts.file). See e2e/authelia/README.md for requirements and settings.
set -Eeuo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
readonly SCRIPT_DIR
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
readonly REPO_ROOT

readonly AUTHELIA_VERSION="${REM_HOME_SMOKE_AUTHELIA_VERSION:-4.39.28}"
readonly AUTHELIA_HOST="auth.remhome.test"
readonly AUTHELIA_PORT="${REM_HOME_SMOKE_AUTHELIA_PORT:-9091}"
readonly AUTHELIA_URL="https://${AUTHELIA_HOST}:${AUTHELIA_PORT}"
readonly REM_HOME_PORT="${REM_HOME_SMOKE_PORT:-8080}"
readonly REM_HOME_URL="http://localhost:${REM_HOME_PORT}"
readonly TMP_DIR="${SCRIPT_DIR}/tmp"
readonly RUN_DIR="${TMP_DIR}/run"
readonly DB_HOST="${REM_HOME_SMOKE_DB_HOST:-localhost}"
readonly DB_PORT="${REM_HOME_SMOKE_DB_PORT:-5432}"
readonly DB_NAME="${REM_HOME_SMOKE_DB_NAME:-remhome}"
readonly DB_USER="${REM_HOME_SMOKE_DB_USER:-remhome}"
readonly DB_PASSWORD="${REM_HOME_SMOKE_DB_PASSWORD:-remhome}"
# A dedicated schema, dropped and recreated on every run, so the data of a development database is never touched.
readonly DB_SCHEMA="rem_home_smoke"
readonly STARTUP_TIMEOUT_SECONDS="${REM_HOME_SMOKE_STARTUP_TIMEOUT:-120}"
# rem-home's fallback when the provider does not announce an end_session_endpoint (Authelia 4.39 does not).
readonly LOGOUT_URL="${AUTHELIA_URL}/logout?rd=http%3A%2F%2Flocalhost%3A${REM_HOME_PORT}%2F"

AUTHELIA_PID=""
END_SESSION_ENDPOINT=""
REM_HOME_PID=""

log() { printf '[smoke] %s\n' "$*" >&2; }

fail() {
  printf '[smoke] FAIL: %s\n' "$*" >&2
  exit 1
}

require_command() {
  command -v "$1" >/dev/null 2>&1 || fail "'$1' is required but was not found on PATH"
}

stop_process() {
  local pid="$1" name="$2"
  [[ -n "${pid}" ]] || return 0
  kill -0 "${pid}" 2>/dev/null || return 0
  log "Stopping ${name} (pid ${pid})"
  kill "${pid}" 2>/dev/null || true
  for _ in $(seq 1 20); do
    kill -0 "${pid}" 2>/dev/null || return 0
    sleep 0.5
  done
  kill -9 "${pid}" 2>/dev/null || true
}

show_logs() {
  local file
  for file in "${RUN_DIR}/authelia.log" "${RUN_DIR}/rem-home.log"; do
    [[ -f "${file}" ]] || continue
    printf '[smoke] ----- last lines of %s -----\n' "${file}" >&2
    tail -n 40 "${file}" >&2 || true
  done
}

cleanup() {
  local status=$?
  [[ ${status} -eq 0 ]] || show_logs
  stop_process "${REM_HOME_PID}" "rem-home"
  stop_process "${AUTHELIA_PID}" "Authelia"
  exit "${status}"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

ensure_port_free() {
  if (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; then
    fail "port $1 is already in use (set $2 to use another one)"
  fi
}

# ---------------------------------------------------------------------------------------------------------------------
# Authelia binary
# ---------------------------------------------------------------------------------------------------------------------

authelia_arch() {
  case "$(uname -m)" in
    x86_64 | amd64) echo "amd64" ;;
    aarch64 | arm64) echo "arm64" ;;
    *) fail "unsupported architecture $(uname -m)" ;;
  esac
}

download_authelia() {
  local install_dir="${TMP_DIR}/authelia-${AUTHELIA_VERSION}"
  AUTHELIA_BIN="${install_dir}/authelia"
  if [[ -x "${AUTHELIA_BIN}" ]]; then
    return 0
  fi
  [[ "$(uname -s)" == "Linux" ]] || fail "the Authelia binary is downloaded for Linux only"
  local arch archive
  arch="$(authelia_arch)"
  archive="authelia-v${AUTHELIA_VERSION}-linux-${arch}.tar.gz"
  local base_url="https://github.com/authelia/authelia/releases/download/v${AUTHELIA_VERSION}"
  local download_dir="${TMP_DIR}/download"
  rm -rf "${download_dir}" "${install_dir}"
  mkdir -p "${download_dir}" "${install_dir}"
  log "Downloading Authelia ${AUTHELIA_VERSION} (${archive})"
  curl --fail --silent --show-error --location --output "${download_dir}/${archive}" "${base_url}/${archive}"
  curl --fail --silent --show-error --location --output "${download_dir}/checksums.sha256" \
    "${base_url}/checksums.sha256"
  local expected actual
  expected="$(awk -v name="${archive}" '$2 == name { print $1 }' "${download_dir}/checksums.sha256")"
  actual="$(sha256sum "${download_dir}/${archive}" | awk '{ print $1 }')"
  [[ -n "${expected}" && "${expected}" == "${actual}" ]] || fail "checksum mismatch for ${archive}"
  tar -xzf "${download_dir}/${archive}" -C "${install_dir}" authelia
  chmod 755 "${AUTHELIA_BIN}"
  rm -rf "${download_dir}"
}

# ---------------------------------------------------------------------------------------------------------------------
# Runtime secrets, keys and certificates
# ---------------------------------------------------------------------------------------------------------------------

# Prints the value of a "Label: value" line of the Authelia crypto commands.
crypto_value() {
  local label="$1"
  shift
  "${AUTHELIA_BIN}" crypto "$@" | sed -n "s/^${label}: //p"
}

random_value() {
  crypto_value "Random Value" rand --length "$1" --charset alphanumeric
}

password_digest() {
  crypto_value "Digest" hash generate argon2 --password "$1"
}

generate_runtime_files() {
  rm -rf "${RUN_DIR}"
  mkdir -p "${RUN_DIR}/secrets" "${RUN_DIR}/tls" "${RUN_DIR}/oidc"
  chmod 700 "${RUN_DIR}"

  local name
  for name in jwt session storage hmac; do
    random_value 64 >"${RUN_DIR}/secrets/${name}"
  done

  log "Generating the TLS certificate of ${AUTHELIA_HOST} and the OIDC signing key"
  "${AUTHELIA_BIN}" crypto certificate rsa generate --common-name "${AUTHELIA_HOST}" --sans "${AUTHELIA_HOST}" \
    --duration 1d --directory "${RUN_DIR}/tls" >/dev/null
  "${AUTHELIA_BIN}" crypto pair rsa generate --bits 2048 --directory "${RUN_DIR}/oidc" >/dev/null

  local client_secret_output
  client_secret_output="$("${AUTHELIA_BIN}" crypto hash generate pbkdf2 --variant sha512 \
    --random --random.length 64 --random.charset alphanumeric)"
  CLIENT_SECRET="$(sed -n 's/^Random Password: //p' <<<"${client_secret_output}")"
  CLIENT_SECRET_DIGEST="$(sed -n 's/^Digest: //p' <<<"${client_secret_output}")"
  [[ -n "${CLIENT_SECRET}" && -n "${CLIENT_SECRET_DIGEST}" ]] || fail "could not generate the OIDC client secret"

  log "Generating the users (alice: jellyfin_user, bob: rem_home_admin)"
  ALICE_PASSWORD="$(random_value 32)"
  BOB_PASSWORD="$(random_value 32)"
  cat >"${RUN_DIR}/users.yml" <<EOF
users:
  alice:
    disabled: false
    displayname: 'Alice'
    email: 'alice@remhome.test'
    password: '$(password_digest "${ALICE_PASSWORD}")'
    groups:
      - 'jellyfin_user'
  bob:
    disabled: false
    displayname: 'Bob'
    email: 'bob@remhome.test'
    password: '$(password_digest "${BOB_PASSWORD}")'
    groups:
      - 'rem_home_admin'
EOF

  TRUSTSTORE_PASSWORD="$(random_value 32)"
  keytool -importcert -noprompt -alias "${AUTHELIA_HOST}" -file "${RUN_DIR}/tls/public.crt" \
    -keystore "${RUN_DIR}/truststore.p12" -storetype PKCS12 -storepass "${TRUSTSTORE_PASSWORD}" >/dev/null 2>&1 ||
    fail "could not create the JVM trust store"

  # Host resolution for the JVM only (JDK 18+), instead of editing /etc/hosts.
  printf '127.0.0.1 localhost %s\n::1 localhost\n' "${AUTHELIA_HOST}" >"${RUN_DIR}/jvm-hosts"
}

# ---------------------------------------------------------------------------------------------------------------------
# Processes
# ---------------------------------------------------------------------------------------------------------------------

# Runs a command with the settings and secret files Authelia reads from the environment. 'exec' makes the command
# replace the calling (sub)shell, so the PID recorded for a background start is Authelia's own.
exec_with_authelia_environment() {
  exec env \
    SMOKE_AUTHELIA_PORT="${AUTHELIA_PORT}" \
    SMOKE_REM_HOME_PORT="${REM_HOME_PORT}" \
    SMOKE_CLIENT_SECRET_DIGEST="${CLIENT_SECRET_DIGEST}" \
    AUTHELIA_IDENTITY_VALIDATION_RESET_PASSWORD_JWT_SECRET_FILE="${RUN_DIR}/secrets/jwt" \
    AUTHELIA_SESSION_SECRET_FILE="${RUN_DIR}/secrets/session" \
    AUTHELIA_STORAGE_ENCRYPTION_KEY_FILE="${RUN_DIR}/secrets/storage" \
    AUTHELIA_IDENTITY_PROVIDERS_OIDC_HMAC_SECRET_FILE="${RUN_DIR}/secrets/hmac" \
    "$@"
}

start_authelia() {
  local config_args=(--config "${SCRIPT_DIR}/configuration.yml" --config.experimental.filters template)
  log "Validating the Authelia configuration"
  (cd "${RUN_DIR}" && exec_with_authelia_environment "${AUTHELIA_BIN}" validate-config "${config_args[@]}") >&2 ||
    fail "invalid Authelia configuration"
  log "Starting Authelia ${AUTHELIA_VERSION} on ${AUTHELIA_URL}"
  (cd "${RUN_DIR}" && exec_with_authelia_environment "${AUTHELIA_BIN}" "${config_args[@]}") \
    >"${RUN_DIR}/authelia.log" 2>&1 &
  AUTHELIA_PID=$!
  wait_until "Authelia" "${AUTHELIA_PID}" \
    smoke_curl --output /dev/null --fail "${AUTHELIA_URL}/api/health"
  END_SESSION_ENDPOINT="$(smoke_curl --fail "${AUTHELIA_URL}/.well-known/openid-configuration" |
    jq -r '.end_session_endpoint // empty')"
  log "Authelia end_session_endpoint: ${END_SESSION_ENDPOINT:-none (rem-home uses REM_HOME_LOGOUT_URL)}"
}

find_jar() {
  if [[ -n "${REM_HOME_SMOKE_JAR:-}" ]]; then
    [[ -f "${REM_HOME_SMOKE_JAR}" ]] || fail "REM_HOME_SMOKE_JAR=${REM_HOME_SMOKE_JAR} does not exist"
    REM_HOME_JAR="${REM_HOME_SMOKE_JAR}"
    return 0
  fi
  log "Building rem-home (./gradlew bootJar -PskipFrontend)"
  (cd "${REPO_ROOT}" && ./gradlew --quiet bootJar -PskipFrontend) >&2 || fail "could not build rem-home"
  REM_HOME_JAR="$(find "${REPO_ROOT}/build/libs" -maxdepth 1 -name 'rem-home-*.jar' ! -name '*-plain.jar' |
    head -n 1)"
  [[ -n "${REM_HOME_JAR}" ]] || fail "no rem-home jar in build/libs"
}

reset_database_schema() {
  log "Recreating schema ${DB_SCHEMA} in ${DB_NAME}@${DB_HOST}:${DB_PORT}"
  run_sql "drop schema if exists ${DB_SCHEMA} cascade; create schema ${DB_SCHEMA};"
}

run_sql() {
  PGPASSWORD="${DB_PASSWORD}" psql --quiet --no-psqlrc --set ON_ERROR_STOP=1 \
    --host "${DB_HOST}" --port "${DB_PORT}" --username "${DB_USER}" --dbname "${DB_NAME}" \
    --command "set client_min_messages to warning; set search_path to ${DB_SCHEMA}; $1" >/dev/null
}

start_rem_home() {
  log "Starting rem-home on ${REM_HOME_URL} (OIDC issuer ${AUTHELIA_URL})"
  # The -D options come after any JAVA_TOOL_OPTIONS and therefore win: only the generated trust store is trusted and
  # the local hosts never go through an HTTP(S) proxy.
  env \
    REM_HOME_AUTH_MODE=oidc \
    REM_HOME_AUTH_OIDC_ISSUER_URI="${AUTHELIA_URL}" \
    REM_HOME_AUTH_OIDC_CLIENT_ID=rem-home \
    REM_HOME_AUTH_OIDC_CLIENT_SECRET="${CLIENT_SECRET}" \
    REM_HOME_LOGOUT_URL="${LOGOUT_URL}" \
    SERVER_ADDRESS=127.0.0.1 \
    SERVER_PORT="${REM_HOME_PORT}" \
    SPRING_DATASOURCE_URL="jdbc:postgresql://${DB_HOST}:${DB_PORT}/${DB_NAME}?currentSchema=${DB_SCHEMA}" \
    SPRING_DATASOURCE_USERNAME="${DB_USER}" \
    SPRING_DATASOURCE_PASSWORD="${DB_PASSWORD}" \
    SPRING_FLYWAY_DEFAULT_SCHEMA="${DB_SCHEMA}" \
    java \
    -Djdk.net.hosts.file="${RUN_DIR}/jvm-hosts" \
    -Djavax.net.ssl.trustStore="${RUN_DIR}/truststore.p12" \
    -Djavax.net.ssl.trustStoreType=PKCS12 \
    -Djavax.net.ssl.trustStorePassword="${TRUSTSTORE_PASSWORD}" \
    "-Dhttp.nonProxyHosts=localhost|127.0.0.1|*.remhome.test" \
    -jar "${REM_HOME_JAR}" >"${RUN_DIR}/rem-home.log" 2>&1 &
  REM_HOME_PID=$!
  wait_until "rem-home" "${REM_HOME_PID}" \
    smoke_curl --output /dev/null --fail "${REM_HOME_URL}/actuator/health"
}

wait_until() {
  local name="$1" pid="$2"
  shift 2
  local deadline=$((SECONDS + STARTUP_TIMEOUT_SECONDS))
  until "$@" 2>/dev/null; do
    kill -0 "${pid}" 2>/dev/null || fail "${name} exited during startup"
    ((SECONDS < deadline)) || fail "${name} did not become ready within ${STARTUP_TIMEOUT_SECONDS}s"
    sleep 1
  done
  log "${name} is ready"
}

seed_apps() {
  log "Seeding apps: Public (everyone), Jellyfin (jellyfin_user), Proxmox (rem_home_admin), Paperless (paperless_user)"
  run_sql "
    delete from app_required_groups;
    delete from apps;
    insert into apps (id, name, url, sort_order) values
      ('00000000-0000-4000-8000-000000000001', 'Public', 'https://public.remhome.test', 0),
      ('00000000-0000-4000-8000-000000000002', 'Jellyfin', 'https://jellyfin.remhome.test', 10),
      ('00000000-0000-4000-8000-000000000003', 'Proxmox', 'https://proxmox.remhome.test', 20),
      ('00000000-0000-4000-8000-000000000004', 'Paperless', 'https://paperless.remhome.test', 30);
    insert into app_required_groups (app_id, group_name) values
      ('00000000-0000-4000-8000-000000000002', 'jellyfin_user'),
      ('00000000-0000-4000-8000-000000000003', 'rem_home_admin'),
      ('00000000-0000-4000-8000-000000000004', 'paperless_user');"
}

# ---------------------------------------------------------------------------------------------------------------------
# HTTP flow
# ---------------------------------------------------------------------------------------------------------------------

# curl for both hosts: never through a proxy, auth.remhome.test resolved to the loopback interface and its
# self-signed certificate trusted. COOKIE_JAR is the browser of the current user.
smoke_curl() {
  curl --silent --show-error --noproxy '*' \
    --resolve "${AUTHELIA_HOST}:${AUTHELIA_PORT}:127.0.0.1" \
    --cacert "${RUN_DIR}/tls/public.crt" \
    --cookie "${COOKIE_JAR:-/dev/null}" --cookie-jar "${COOKIE_JAR:-/dev/null}" \
    --max-time 30 "$@"
}

# GET without following redirects; prints "<status> <location>" (location empty when there is none).
http_get_status_and_location() {
  smoke_curl --output /dev/null --write-out '%{http_code} %{redirect_url}\n' "$1"
}

query_param() {
  python3 -I -c 'import sys, urllib.parse as u; print(u.parse_qs(u.urlsplit(sys.argv[1]).query).get(sys.argv[2], [""])[0])' \
    "$1" "$2"
}

# Follows the redirects one by one, like a browser, until rem-home's OIDC callback, and fails unless the callback
# accepts the authorization code (a redirect back into rem-home rather than to its login error page).
follow_redirects_to_callback() {
  local url="$1" status location hops=0
  while [[ "${url}" != "${REM_HOME_URL}/login/oauth2/code/rem-home"* ]]; do
    read -r status location < <(http_get_status_and_location "${url}")
    log "  GET ${url%%\?*} -> ${status}"
    [[ "${status}" == 30[1237] && -n "${location}" ]] ||
      fail "expected a redirect towards rem-home's OIDC callback from ${url%%\?*}, got ${status}"
    url="${location}"
    ((++hops <= 10)) || fail "too many redirects"
  done
  read -r status location < <(http_get_status_and_location "${url}")
  log "  GET ${url%%\?*} -> ${status} ${location}"
  [[ "${status}" == 302 && "${location}" == "${REM_HOME_URL}/"* && "${location}" != *error* ]] ||
    fail "rem-home's OIDC callback did not complete the login: ${status} ${location}"
}

login() {
  local username="$1" password="$2"
  log "Logging in as ${username}"
  local status location

  read -r status location < <(http_get_status_and_location "${REM_HOME_URL}/")
  [[ "${status}" == 302 && "${location}" == "${REM_HOME_URL}/oauth2/authorization/rem-home" ]] ||
    fail "GET / without a session should redirect to the OIDC login, got ${status} ${location}"

  local authorize_url
  read -r status authorize_url < <(http_get_status_and_location "${location}")
  [[ "${status}" == 302 && "${authorize_url}" == "${AUTHELIA_URL}/api/oidc/authorization?"* ]] ||
    fail "rem-home should redirect to Authelia's authorization endpoint, got ${status} ${authorize_url}"
  [[ "$(query_param "${authorize_url}" code_challenge_method)" == S256 ]] || fail "the authorization request has no PKCE"

  local portal_url
  read -r status portal_url < <(http_get_status_and_location "${authorize_url}")
  [[ "${status}" == 30[23] && "${portal_url}" == "${AUTHELIA_URL}/"* ]] ||
    fail "Authelia should send an anonymous user to its login portal, got ${status} ${portal_url}"
  log "  Authelia login portal ${portal_url%%\?*} (flow: $(query_param "${portal_url}" flow))"

  # What Authelia's login page posts: the OIDC flow id (or the target URL) from the portal URL.
  local body response
  body="$(jq --null-input --compact-output \
    --arg username "${username}" --arg password "${password}" \
    --arg targetURL "$(query_param "${portal_url}" rd)" \
    --arg flowID "$(query_param "${portal_url}" flow_id)" \
    --arg flow "$(query_param "${portal_url}" flow)" \
    --arg subflow "$(query_param "${portal_url}" subflow)" \
    '{username: $username, password: $password, keepMeLoggedIn: false}
      + (if $targetURL != "" then {targetURL: $targetURL} else {} end)
      + (if $flowID != "" then {flowID: $flowID} else {} end)
      + (if $flow != "" then {flow: $flow} else {} end)
      + (if $subflow != "" then {subflow: $subflow} else {} end)')"
  response="$(smoke_curl --fail-with-body --header 'Content-Type: application/json' --header "Origin: ${AUTHELIA_URL}" \
    --data "${body}" "${AUTHELIA_URL}/api/firstfactor")" || fail "Authelia rejected the login of ${username}: ${response}"
  [[ "$(jq -r '.status' <<<"${response}")" == OK ]] || fail "Authelia rejected the login of ${username}: ${response}"

  local next_url
  next_url="$(jq -r '.data.redirect // empty' <<<"${response}")"
  follow_redirects_to_callback "${next_url:-${authorize_url}}"
}

# GET a rem-home API; prints the body and fails unless the status is the expected one.
api_get() {
  local path="$1" expected_status="$2" output status
  output="$(smoke_curl --header 'Accept: application/json' --write-out '\n%{http_code}' "${REM_HOME_URL}${path}")"
  status="${output##*$'\n'}"
  [[ "${status}" == "${expected_status}" ]] ||
    fail "GET ${path} returned ${status} instead of ${expected_status}: ${output%$'\n'*}"
  printf '%s' "${output%$'\n'*}"
}

expect_json() {
  local description="$1" json="$2" filter="$3" expected="$4" actual
  actual="$(jq -c "${filter}" <<<"${json}")"
  [[ "${actual}" == "${expected}" ]] || fail "${description}: expected ${expected}, got ${actual}"
  log "  OK ${description}: ${actual}"
}

logout() {
  local xsrf_token response status
  xsrf_token="$(awk '$6 == "XSRF-TOKEN" { print $7 }' "${COOKIE_JAR}" | tail -n 1)"
  [[ -n "${xsrf_token}" ]] || fail "rem-home did not send the XSRF-TOKEN cookie"
  response="$(smoke_curl --request POST --header "X-XSRF-TOKEN: ${xsrf_token}" --write-out '\n%{http_code}' \
    "${REM_HOME_URL}/logout")"
  status="${response##*$'\n'}"
  response="${response%$'\n'*}"
  [[ "${status}" == 200 ]] || fail "POST /logout returned ${status}: ${response}"
  local redirect_url
  redirect_url="$(jq -r '.redirectUrl' <<<"${response}")"
  if [[ -n "${END_SESSION_ENDPOINT}" ]]; then
    [[ "${redirect_url}" == "${END_SESSION_ENDPOINT}?"* && "${redirect_url}" == *id_token_hint=* ]] ||
      fail "POST /logout should use Authelia's end_session_endpoint, got ${redirect_url}"
  else
    [[ "${redirect_url}" == "${LOGOUT_URL}" ]] ||
      fail "POST /logout should send the user to REM_HOME_LOGOUT_URL (${LOGOUT_URL}), got ${redirect_url}"
  fi
  log "  OK POST /logout -> ${redirect_url}"
  api_get /api/me 401 >/dev/null
  log "  OK GET /api/me after logout -> 401"
}

check_alice() {
  COOKIE_JAR="${RUN_DIR}/cookies-alice.txt"
  : >"${COOKIE_JAR}"
  login alice "${ALICE_PASSWORD}"
  local me home
  me="$(api_get /api/me 200)"
  expect_json "alice /api/me username" "${me}" '.username' '"alice"'
  expect_json "alice /api/me groups" "${me}" '.groups' '["jellyfin_user"]'
  expect_json "alice /api/me admin" "${me}" '.admin' 'false'
  home="$(api_get /api/home 200)"
  expect_json "alice /api/home apps" "${home}" '[.apps[].name]' '["Public","Jellyfin"]'
  api_get /api/admin/apps 403 >/dev/null
  log "  OK alice GET /api/admin/apps -> 403"
  logout
}

check_bob() {
  COOKIE_JAR="${RUN_DIR}/cookies-bob.txt"
  : >"${COOKIE_JAR}"
  login bob "${BOB_PASSWORD}"
  local me home apps
  me="$(api_get /api/me 200)"
  expect_json "bob /api/me username" "${me}" '.username' '"bob"'
  expect_json "bob /api/me groups" "${me}" '.groups' '["rem_home_admin"]'
  expect_json "bob /api/me admin" "${me}" '.admin' 'true'
  home="$(api_get /api/home 200)"
  expect_json "bob /api/home apps" "${home}" '[.apps[].name]' '["Public","Proxmox"]'
  apps="$(api_get /api/admin/apps 200)"
  expect_json "bob /api/admin/apps count" "${apps}" 'length' '4'
  logout
}

main() {
  local command
  for command in curl jq java keytool psql python3 sha256sum tar; do
    require_command "${command}"
  done
  ensure_port_free "${AUTHELIA_PORT}" REM_HOME_SMOKE_AUTHELIA_PORT
  ensure_port_free "${REM_HOME_PORT}" REM_HOME_SMOKE_PORT
  mkdir -p "${TMP_DIR}"

  download_authelia
  find_jar
  generate_runtime_files
  reset_database_schema
  start_authelia
  start_rem_home
  seed_apps
  check_alice
  check_bob
  printf 'SMOKE OK\n'
}

main "$@"
