# Authelia OIDC smoke test

`run-oidc-smoke.sh` checks rem-home's OIDC mode end to end against a real [Authelia](https://www.authelia.com/)
(4.39.28 by default): a real authorization code flow with PKCE, the groups of each user, the admin role and logout.

```bash
bash e2e/authelia/run-oidc-smoke.sh
```

It ends with `SMOKE OK` (exit code 0) when every check passes; otherwise it prints `FAIL: <reason>` and the last lines
of the Authelia and rem-home logs, and exits with a non-zero code.

## What it does

1. Downloads the Authelia binary for Linux (amd64 or arm64) from the GitHub release, verifies it against the release
   `checksums.sha256` and caches it in `e2e/authelia/tmp/authelia-<version>/`.
2. Builds rem-home with `./gradlew bootJar -PskipFrontend` (or uses `REM_HOME_SMOKE_JAR`).
3. Generates everything secret at runtime in `e2e/authelia/tmp/run/` (recreated on every run, git-ignored): Authelia's
   session, storage, HMAC and JWT secrets, the OIDC signing key, a self-signed TLS certificate for
   `auth.remhome.test`, the OIDC client secret and its PBKDF2 digest, random passwords for the users and a PKCS#12
   trust store with the certificate. Nothing secret is committed: [`configuration.yml`](configuration.yml) only
   references these files and environment variables (Authelia's `template` filter).
4. Starts Authelia on `https://auth.remhome.test:9091` with two file users:

   | User | Group | Expected on rem-home |
   |------|-------|----------------------|
   | `alice` | `jellyfin_user` | apps `Public, Jellyfin`; not an administrator (`/api/admin/apps` → 403) |
   | `bob` | `rem_home_admin` | apps `Public, Proxmox`; administrator (`/api/me` `admin: true`) |

   The `rem-home` client matches [`examples/authelia/oidc-client.yml`](../../examples/authelia/oidc-client.yml), with
   three test-only differences: `authorization_policy: one_factor` (no TOTP in a script), `consent_mode: implicit` and
   the loopback redirect URI `http://localhost:8080/login/oauth2/code/rem-home`.
5. Starts rem-home in OIDC mode on `http://localhost:8080` (bound to `127.0.0.1`) with
   `REM_HOME_LOGOUT_URL=https://auth.remhome.test:9091/logout?rd=…`, using the PostgreSQL schema `rem_home_smoke`
   (dropped and recreated on every run, so the data of the database is not touched), and seeds four apps with SQL.
6. For each user, with its own cookie jar, follows the browser flow with `curl`: `GET /` → `/oauth2/authorization/rem-home`
   → Authelia's authorization endpoint (PKCE `S256`) → login portal → `POST /api/firstfactor` → authorization endpoint →
   rem-home's callback, which must redirect back into rem-home. Then it checks `/api/me`, `/api/home` and
   `/api/admin/apps`, logs out with `POST /logout` (with the CSRF token) and checks that the answer points to Authelia
   (its `end_session_endpoint` if it announces one, otherwise `REM_HOME_LOGOUT_URL`) and that `/api/me` is then 401.
7. Stops Authelia and rem-home on exit, also on failure or Ctrl+C.

## Name resolution without `/etc/hosts`

The script never modifies `/etc/hosts`. `auth.remhome.test` is resolved to `127.0.0.1`:

- by `curl` with `--resolve auth.remhome.test:<port>:127.0.0.1`;
- by the rem-home JVM with a private hosts file, `-Djdk.net.hosts.file=e2e/authelia/tmp/run/jvm-hosts` (JDK 18+). With
  that option the JVM resolves *only* the names in the file, so rem-home cannot reach any other host during the test
  (icon discovery is not exercised).

`curl` always runs with `--noproxy '*'` and the JVM with `-Dhttp.nonProxyHosts=localhost|127.0.0.1|*.remhome.test`, so
the test also works behind an HTTP(S) proxy configured through `https_proxy` or `JAVA_TOOL_OPTIONS`. Only the Authelia
download goes through the proxy.

## Requirements

- Linux (amd64 or arm64), `bash`, `curl`, `jq`, `python3`, `sha256sum`, `tar`.
- JDK 25 (`java` and `keytool` on the `PATH`).
- A running PostgreSQL and `psql`. The user must be able to create a schema in the database (for example the owner of
  the database created by the root `compose.yaml`: `docker compose up -d`).
- Free ports 9091 and 8080 on `127.0.0.1`.
- Internet access to `github.com` for the first run (the binary is cached afterwards).

## Settings

| Variable | Default | Description |
|----------|---------|-------------|
| `REM_HOME_SMOKE_JAR` | *(empty)* | Use this rem-home jar instead of building one. |
| `REM_HOME_SMOKE_AUTHELIA_VERSION` | `4.39.28` | Authelia release to download. |
| `REM_HOME_SMOKE_AUTHELIA_PORT` | `9091` | Port of Authelia. |
| `REM_HOME_SMOKE_PORT` | `8080` | Port of rem-home. |
| `REM_HOME_SMOKE_DB_HOST` | `localhost` | PostgreSQL host. |
| `REM_HOME_SMOKE_DB_PORT` | `5432` | PostgreSQL port. |
| `REM_HOME_SMOKE_DB_NAME` | `remhome` | Database; the test uses its own schema `rem_home_smoke`. |
| `REM_HOME_SMOKE_DB_USER` | `remhome` | Database user. |
| `REM_HOME_SMOKE_DB_PASSWORD` | `remhome` | Database password. |
| `REM_HOME_SMOKE_STARTUP_TIMEOUT` | `120` | Seconds to wait for Authelia and for rem-home to become ready. |

Authelia's own `AUTHELIA_*` variables are passed through, for example `AUTHELIA_LOG_LEVEL=debug` to see the token and
UserInfo requests in `e2e/authelia/tmp/run/authelia.log`. That log then contains tokens: it stays in the git-ignored
run directory, which the next run deletes.

## Not covered

- Second factor (TOTP/WebAuthn): the client uses `one_factor`; the example uses `two_factor`.
- The SPA itself: the flow stops at rem-home's callback and the checks use the JSON API.
- Forward-auth (`header`) mode with Authelia behind a reverse proxy: see the README's manual verification checklist.
