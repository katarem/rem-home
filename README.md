# rem-home

A self-hosted start page for your homelab. After you sign in with your identity provider, rem-home greets you and
shows the icons of the apps **you** are allowed to use, based on your identity provider groups.

- Works with any OpenID Connect provider, or behind any reverse proxy that does forward authentication.
  [Authelia](https://www.authelia.com/) is the reference setup.
- Ships as a single Docker image, `ghcr.io/katarem/rem-home`, plus PostgreSQL.

## Features

- **Per-group visibility, enforced on the server.** Each app lists the groups that may see it; users get only the
  apps that match at least one of their groups. Apps without groups are visible to every signed-in user. Hidden apps
  never leave the server.
- **Two authentication modes.** `oidc`: rem-home is an OpenID Connect client (authorization code + PKCE).
  `header`: your reverse proxy authenticates users (forward-auth) and passes the identity in headers, accepted only
  from trusted proxies.
- **Automatic icons.** When you add an app, rem-home looks for its icon (SVG, web manifest, apple-touch-icon,
  `<link rel="icon">`, `favicon.ico`) and falls back to [dashboard-icons](https://github.com/homarr-labs/dashboard-icons)
  by name. Icons are stored and served by rem-home, so loading the home page never contacts your apps. You can
  always upload an icon, use an external image URL or pick a dashboard-icons name. Automatic detection makes at most
  10 requests per page, and it only follows icon links to another host when that host has public addresses, so an
  app page cannot make rem-home call other services of your network.
- **Administration screen** for members of an admin group: manage apps (name, URL, description, groups, order, open in a
  new tab, icon), the welcome message (`{name}` is replaced with the user's name), the wallpaper and the favicon shown
  in the browser tab.
- **User menu** under an avatar with the user's photo from the LDAP directory (for example the LLDAP avatar) or
  picture from the identity provider (OIDC mode, [see below](#user-picture-avatar)), else their initials: *Settings* (theme and language), *Administration* (admins
  only), *Account* (when `REM_HOME_ACCOUNT_URL` is set) and *Log out*, wired to your identity provider.
- **Reverse proxy friendly**: works on a sub-path (`https://example.com/home/`), honours `X-Forwarded-*` only from
  trusted proxies.
- **English and Spanish UI**, from the browser language or chosen in the user menu (*Settings*).
- **Light and dark theme** that follows the system, or forced to light or dark per browser in *Settings*.
- No local accounts, no telemetry; one PostgreSQL database holds everything (including images).

## Contents

- [Requirements](#requirements)
- [Quick start](#quick-start)
- [First steps](#first-steps)
- [Configuration](#configuration)
- [OIDC mode with Authelia](#oidc-mode-with-authelia)
- [Forward-auth mode (Traefik, Nginx, Caddy)](#forward-auth-mode-traefik-nginx-caddy)
- [Other identity providers](#other-identity-providers)
- [Reverse proxy and sub-path deployment](#reverse-proxy-and-sub-path-deployment)
- [Backup and upgrades](#backup-and-upgrades)
- [Troubleshooting](#troubleshooting)
- [Manual verification checklist (Authelia)](#manual-verification-checklist-authelia)
- [Local development](#local-development)
- [Releases](#releases)
- [Architecture decisions and roadmap](#architecture-decisions-and-roadmap)
- [License](#license)

## Requirements

- Docker with Docker Compose (images for `linux/amd64` and `linux/arm64`).
- PostgreSQL 15 or newer (the examples use `postgres:18.7-alpine`).
- An identity provider that can put the user's groups in a claim (OIDC) or in a header (forward-auth).
- A reverse proxy with TLS in front of rem-home (recommended in every setup, required for forward-auth).

## Quick start

This example uses OIDC mode with Authelia at `https://auth.example.com` and rem-home at `https://home.example.com`.
A complete file with both modes is in [`examples/docker-compose.yml`](examples/docker-compose.yml).

1. Register rem-home as an OIDC client in your identity provider (see
   [OIDC mode with Authelia](#oidc-mode-with-authelia)).
2. Create a `.env` file next to `compose.yaml` (never commit it):

   ```dotenv
   POSTGRES_PASSWORD=change-me-to-a-long-random-value
   OIDC_CLIENT_SECRET=the-plain-text-client-secret
   ```

3. Create `compose.yaml`:

   ```yaml
   services:
     rem-home:
       # Pin a version in production, for example ghcr.io/katarem/rem-home:0.1.0
       image: ghcr.io/katarem/rem-home:latest
       restart: unless-stopped
       depends_on:
         postgres:
           condition: service_healthy
       environment:
         SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/remhome
         SPRING_DATASOURCE_USERNAME: remhome
         SPRING_DATASOURCE_PASSWORD: ${POSTGRES_PASSWORD:?set POSTGRES_PASSWORD in .env}
         REM_HOME_AUTH_MODE: oidc
         REM_HOME_PUBLIC_URL: https://home.example.com
         REM_HOME_AUTH_OIDC_ISSUER_URI: https://auth.example.com
         REM_HOME_AUTH_OIDC_CLIENT_ID: rem-home
         REM_HOME_AUTH_OIDC_CLIENT_SECRET: ${OIDC_CLIENT_SECRET:?set OIDC_CLIENT_SECRET in .env}
         REM_HOME_ACCOUNT_URL: https://auth.example.com/settings
         REM_HOME_LOGOUT_URL: https://auth.example.com/logout?rd=https://home.example.com/
       ports:
         # Only for a reverse proxy running on the host; remove it if the proxy runs in Docker.
         - "127.0.0.1:8080:8080"

     postgres:
       image: postgres:18.7-alpine
       restart: unless-stopped
       environment:
         POSTGRES_DB: remhome
         POSTGRES_USER: remhome
         POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:?set POSTGRES_PASSWORD in .env}
       volumes:
         # PostgreSQL 18+ images keep their data under /var/lib/postgresql/<major>/docker
         - postgres-data:/var/lib/postgresql
       healthcheck:
         test: ["CMD-SHELL", "pg_isready -U remhome -d remhome"]
         interval: 10s
         timeout: 5s
         retries: 5

   volumes:
     postgres-data:
   ```

4. Start it and wait until the container is `healthy`:

   ```bash
   docker compose up -d
   docker compose ps
   ```

5. Point your reverse proxy at `rem-home:8080` (or `127.0.0.1:8080`) and open `https://home.example.com`.

rem-home applies its database migrations on startup. In OIDC mode it also downloads the provider's discovery document
on startup: if the provider is unreachable, rem-home exits with an error and Docker restarts it
(`restart: unless-stopped`). Make sure the container can resolve and reach the issuer URL.

The health endpoint `/actuator/health` is public; everything else requires a signed-in user.

## First steps

1. **Create the admin group** in your identity provider. By default it is `rem_home_admin` (change it with
   `REM_HOME_ADMIN_GROUP`) and add yourself to it. With Authelia's file backend:

   ```yaml
   # users_database.yml
   users:
     bob:
       displayname: 'Bob'
       email: 'bob@example.com'
       password: '$argon2id$...'
       groups:
         - 'rem_home_admin'
   ```

   With LDAP (LLDAP, OpenLDAP, Active Directory…) create a group with that name and add your user.
2. **Sign in.** Open rem-home: you are sent to the identity provider (OIDC) or your proxy's login portal
   (forward-auth). After signing in you see the welcome message and an empty grid. Members of the admin group also
   see the **Administration** entry in the user menu (click the avatar in the top-right corner).
3. **Add apps** in *Administration → Applications*:
   - **Name** and **URL** (absolute `http`/`https` URL).
   - **Required groups**: leave empty to show the app to every signed-in user, or list groups (for example
     `jellyfin_user`). A user sees the app when they belong to **at least one** of them. Group names are matched
     exactly and are case-sensitive; they cannot contain commas or whitespace.
   - **Open in new tab**: off by default (same tab).
   - **Icon source**: *Detect automatically* (default), a dashboard-icons name (for example `jellyfin`) or an image
     URL. After saving you can also upload a file (PNG, JPEG, GIF, WebP, SVG or ICO, up to 1 MB). Detection runs in
     the background after saving; use *Refresh icon* to try again.
4. **Personalise** in *Administration → Settings*: welcome message (up to 500 characters, `{name}` is replaced with the user's
   display name; empty means the default localised greeting), wallpaper (up to 10 MB) and favicon (up to 1 MB; PNG, SVG
   or ICO recommended, square images work best). The favicon is served at `favicon` under the rem-home URL and shown in
   the tab on every page; browsers cache favicons aggressively (Safari also ignores SVG ones), so a hard reload may be
   needed on other devices.

Admins see every app in the admin screen, but their own home page follows the same group rules as everyone else.

## Configuration

rem-home is configured with environment variables. Startup fails with a message naming the property and the
variable when a required value is missing or invalid.

| Variable | Default | Description |
|----------|---------|-------------|
| `REM_HOME_AUTH_MODE` | *(required)* | `oidc` (rem-home is an OpenID Connect client) or `header` (forward-auth headers from a trusted reverse proxy). |
| `REM_HOME_ADMIN_GROUP` | `rem_home_admin` | Members of this group can use the admin screen and `/api/admin/**`. |
| `REM_HOME_ACCOUNT_URL` | *(empty)* | Link for the "Account" entry of the user menu, for example `https://auth.example.com/settings`. Hidden when empty. |
| `REM_HOME_LOGOUT_URL` | *(empty)* | Where users go after logging out of rem-home. **Required in `header` mode.** In `oidc` mode it is the fallback when the provider does not announce an `end_session_endpoint` (Authelia: `https://auth.example.com/logout?rd=https://home.example.com/`). |
| `REM_HOME_PUBLIC_URL` | *(empty)* | Public base URL of rem-home including any sub-path, without trailing slash (for example `https://home.example.com` or `https://example.com/home`). When set it fixes the OIDC `redirect_uri` and the post-logout redirect; when empty they are derived from the request (and trusted `X-Forwarded-*` headers). When it is `https://…`, the session cookie is marked `Secure` even if TLS ends at the reverse proxy; without it, set `SERVER_SERVLET_SESSION_COOKIE_SECURE=true` behind a TLS proxy. |
| `REM_HOME_TRUSTED_PROXIES` | `127.0.0.1/32,::1/128` | Comma-separated IPs/CIDR ranges of the reverse proxies. Identity headers (`header` mode) and `Forwarded`/`X-Forwarded-*` headers are ignored from any other address. See the [security warning](#security-warning-trusted-proxies). |
| `REM_HOME_AUTH_OIDC_ISSUER_URI` | *(empty)* | Issuer of the OpenID Connect provider (discovery via `/.well-known/openid-configuration`). **Required in `oidc` mode.** Must match the provider's `issuer` exactly, including any trailing slash. |
| `REM_HOME_AUTH_OIDC_CLIENT_ID` | *(empty)* | OIDC client id. **Required in `oidc` mode.** |
| `REM_HOME_AUTH_OIDC_CLIENT_SECRET` | *(empty)* | OIDC client secret (sent with `client_secret_basic`). **Required in `oidc` mode.** Pass it from a `.env` file or a Docker secret; it is never logged. |
| `REM_HOME_AUTH_OIDC_SCOPES` | `openid,profile,email,groups` | Comma-separated scopes requested at login. Must include `openid`. |
| `REM_HOME_AUTH_OIDC_GROUPS_CLAIM` | `groups` | Claim (ID token or UserInfo) with the user's groups: a JSON array of strings or a comma-separated string. |
| `REM_HOME_AUTH_OIDC_USERNAME_CLAIM` | `preferred_username` | Claim used as the username; falls back to `sub`. |
| `REM_HOME_AVATAR_ALLOWED_HOSTS` | *(empty)* | OIDC mode: comma-separated extra host names or IP addresses (no scheme, port or wildcards; any port is allowed) rem-home may download user pictures from. The identity provider's own origin and hosts with only public addresses are always allowed; list internal hosts here. See [User picture (avatar)](#user-picture-avatar). |
| `REM_HOME_LDAP_URL` | *(empty)* | OIDC mode: LDAP directory to read user photos from (`ldap://` or `ldaps://`, for example `ldap://lldap:3890`). Empty disables it. See [From the LDAP directory](#from-the-ldap-directory-lldap-avatars). |
| `REM_HOME_LDAP_BIND_DN` | *(empty)* | DN of a read-only user to bind with, for example `uid=rem-home,ou=people,dc=example,dc=com`. Required when `REM_HOME_LDAP_URL` is set. |
| `REM_HOME_LDAP_BIND_PASSWORD` | *(empty)* | Password of that user. Required when `REM_HOME_LDAP_URL` is set; pass it from a `.env` file or a secret. Never logged. |
| `REM_HOME_LDAP_USER_BASE_DN` | *(empty)* | Where users are searched (subtree), for example `ou=people,dc=example,dc=com`. Required when `REM_HOME_LDAP_URL` is set. |
| `REM_HOME_LDAP_USER_FILTER` | `(&(objectClass=person)(uid={0}))` | Search filter; `{0}` is replaced with the rem-home username (escaped), the value of `REM_HOME_AUTH_OIDC_USERNAME_CLAIM`. |
| `REM_HOME_LDAP_PHOTO_ATTRIBUTE` | `jpegPhoto` | Attribute that holds the photo bytes (Active Directory: `thumbnailPhoto`). |
| `REM_HOME_AUTH_HEADER_USER` | `Remote-User` | Header with the username (`header` mode). Requests without it get `401`. |
| `REM_HOME_AUTH_HEADER_GROUPS` | `Remote-Groups` | Header with the user's groups (`header` mode). |
| `REM_HOME_AUTH_HEADER_NAME` | `Remote-Name` | Header with the display name (`header` mode). |
| `REM_HOME_AUTH_HEADER_EMAIL` | `Remote-Email` | Header with the email address (`header` mode). |
| `REM_HOME_AUTH_HEADER_GROUPS_SEPARATOR` | `,` | Separator of the groups header. Values are trimmed and empty items ignored (`a, b ,,c` → `a`, `b`, `c`). |
| `REM_HOME_ICONS_DASHBOARD_ICONS_BASE_URL` | `https://cdn.jsdelivr.net/gh/homarr-labs/dashboard-icons` | Base URL of dashboard-icons; icons are fetched from `{base}/png/{name}.png`. Point it to a mirror if needed. |
| `REM_HOME_ICONS_TIMEOUT` | `5s` | Connect and read timeout for each icon download (Spring duration format: `500ms`, `5s`, `1m`). Fetching one icon, including the whole automatic detection on an app page, stops after three times this value. |
| `SPRING_DATASOURCE_URL` | *(required)* | JDBC URL, for example `jdbc:postgresql://postgres:5432/remhome`. |
| `SPRING_DATASOURCE_USERNAME` | *(required)* | Database user. |
| `SPRING_DATASOURCE_PASSWORD` | *(required)* | Database password. |
| `SERVER_SERVLET_CONTEXT_PATH` | *(empty)* | Sub-path to serve rem-home from, for example `/home`. See [sub-path deployment](#reverse-proxy-and-sub-path-deployment). |

Other settings:

- The image sets `SPRING_PROFILES_ACTIVE=prod` (JSON logs in ECS format) and
  `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75`. Override them if needed.
- Any other Spring Boot property can be set with its environment variable form (for example
  `LOGGING_LEVEL_IO_GITHUB_KATAREM_REMHOME=DEBUG`).
- Fixed limits: icons, favicon and user pictures up to 1 MB, wallpaper up to 10 MB, welcome message up to 500 characters.

## OIDC mode with Authelia

In `oidc` mode rem-home is a confidential OpenID Connect client: authorization code flow with PKCE (`S256`), client
authentication `client_secret_basic`, redirect URI `<public URL>/login/oauth2/code/rem-home`. The login is kept in
an HTTP session.

### 1. Generate the client secret

```bash
docker run --rm authelia/authelia:4.39.28 \
  authelia crypto hash generate pbkdf2 --variant sha512 --random --random.length 72 --random.charset rfc3986
```

Put the *Random Password* in rem-home (`REM_HOME_AUTH_OIDC_CLIENT_SECRET`) and the *Digest* in Authelia.

### 2. Register the client in Authelia

Add the client to Authelia's `configuration.yml` (the OIDC provider itself — `hmac_secret`, `jwks` — must already be
configured; see the [Authelia OpenID Connect docs](https://www.authelia.com/configuration/identity-providers/openid-connect/provider/)).
A complete snippet is in [`examples/authelia/oidc-client.yml`](examples/authelia/oidc-client.yml).

```yaml
identity_providers:
  oidc:
    clients:
      - client_id: 'rem-home'
        client_name: 'rem-home'
        client_secret: '$pbkdf2-sha512$310000$...'  # the digest from step 1
        public: false
        authorization_policy: 'two_factor'
        require_pkce: true
        pkce_challenge_method: 'S256'
        redirect_uris:
          - 'https://home.example.com/login/oauth2/code/rem-home'
        scopes: ['openid', 'profile', 'email', 'groups']
        response_types: ['code']
        grant_types: ['authorization_code']
        token_endpoint_auth_method: 'client_secret_basic'
        userinfo_signed_response_alg: 'none'
        # rem-home is a first-party app: skip the consent screen. Use 'explicit' to show it.
        consent_mode: 'implicit'
```

### 3. Configure rem-home

```yaml
REM_HOME_AUTH_MODE: oidc
REM_HOME_PUBLIC_URL: https://home.example.com
REM_HOME_AUTH_OIDC_ISSUER_URI: https://auth.example.com
REM_HOME_AUTH_OIDC_CLIENT_ID: rem-home
REM_HOME_AUTH_OIDC_CLIENT_SECRET: ${OIDC_CLIENT_SECRET}
REM_HOME_ACCOUNT_URL: https://auth.example.com/settings
REM_HOME_LOGOUT_URL: https://auth.example.com/logout?rd=https://home.example.com/
```

### Groups in the ID token (`claims_policy`)

Since Authelia 4.39, claims such as `groups` are returned by the UserInfo endpoint rather than in the ID token.
rem-home reads both: it calls UserInfo because it requests the `profile` and `email` scopes. If you remove those
scopes, or your groups do not show up (check `GET /api/me`), ask Authelia to put the claims in the ID token with a
claims policy:

```yaml
identity_providers:
  oidc:
    claims_policies:
      rem_home:
        id_token: ['groups', 'email', 'email_verified', 'preferred_username', 'name']
    clients:
      - client_id: 'rem-home'
        claims_policy: 'rem_home'
        # ...the rest of the client configuration
```

### Logout

*Log out* in rem-home invalidates the rem-home session and then:

1. if the provider announces an `end_session_endpoint`, redirects there (RP-initiated logout with `id_token_hint` and
   `post_logout_redirect_uri` = `REM_HOME_PUBLIC_URL/` or the current base URL);
2. otherwise redirects to `REM_HOME_LOGOUT_URL`;
3. otherwise back to the rem-home home page (which immediately starts a new login).

Authelia 4.39 does not announce an `end_session_endpoint`, so set `REM_HOME_LOGOUT_URL` to Authelia's logout page,
optionally with `?rd=` to come back to rem-home afterwards. If your provider supports RP-initiated logout, register
`https://home.example.com/` as an allowed post-logout redirect URI.

### User picture (avatar)

In OIDC mode the avatar of the user menu shows, in this order: the user's photo from the LDAP directory, if you
configure it ([below](#from-the-ldap-directory-lldap-avatars)); otherwise the picture sent by the identity provider;
otherwise the user's initials. In forward-auth mode there is no avatar picture.

#### From the identity provider (`picture` claim)

The provider can send the standard `picture` claim of the `profile` scope (requested by default), which Authelia
returns from its UserInfo endpoint. The claim is a **URL**: after each
login rem-home downloads the image in the background (the login never waits for it), stores it and serves it itself,
so browsers never contact the picture host. The picture shows from the next page load after the download (right after
the first login the initials may still show). Users without a picture, or whose picture cannot be downloaded, see
their initials.

Give each user a picture URL in Authelia:

- **LDAP** (LLDAP, OpenLDAP, Active Directory…): name the directory attribute that holds the URL; it is empty by
  default.

  ```yaml
  authentication_backend:
    ldap:
      attributes:
        picture: 'labeledURI'  # any attribute holding an absolute https:// URL
  ```

  Authelia only sends a URL, so binary photos such as `jpegPhoto` (the avatars you upload in LLDAP) cannot go
  through this claim: read them [from the LDAP directory](#from-the-ldap-directory-lldap-avatars) instead.
- **File backend** (`users_database.yml`): add `picture` to the user.

  ```yaml
  users:
    alice:
      displayname: 'Alice'
      picture: 'https://pictures.example.com/alice.png'
      # password, email, groups…
  ```

rem-home downloads a picture only from the identity provider's own origin (the issuer), from hosts with only public
addresses, or from the hosts listed in `REM_HOME_AVATAR_ALLOWED_HOSTS`; every redirect is checked the same way. This
stops a user who can edit their own picture URL from making rem-home call other services of your network. If your
pictures live on an internal host, list it, for example `REM_HOME_AVATAR_ALLOWED_HOSTS=pictures.lan,192.168.1.20`.

The image (PNG, JPEG, GIF, WebP, SVG or ICO, up to 1 MB) is downloaded again at login when the URL changes or after
24 hours; removing the claim removes the avatar. With `LOGGING_LEVEL_IO_GITHUB_KATAREM_REMHOME=DEBUG` the log says
why a picture was not used.

#### From the LDAP directory (LLDAP avatars)

LLDAP stores the avatar you upload for a user as a binary JPEG in `jpegPhoto`. rem-home can read it directly from the
directory after each OIDC login, in the background (the login never waits for LDAP and never fails because of it).

1. In LLDAP, create a user for rem-home (for example `rem-home`) and add it to the `lldap_strict_readonly` group.
2. Configure rem-home (the LLDAP container is reachable as `lldap` on the same Docker network):

   ```yaml
   environment:
     REM_HOME_LDAP_URL: ldap://lldap:3890
     REM_HOME_LDAP_BIND_DN: uid=rem-home,ou=people,dc=example,dc=com
     REM_HOME_LDAP_BIND_PASSWORD: ${LDAP_BIND_PASSWORD:?set LDAP_BIND_PASSWORD in .env}
     REM_HOME_LDAP_USER_BASE_DN: ou=people,dc=example,dc=com
   ```

   Replace `dc=example,dc=com` with your LLDAP base DN. The default filter `(&(objectClass=person)(uid={0}))` and
   attribute `jpegPhoto` fit LLDAP: `{0}` is the rem-home username (the `preferred_username` claim by default), which
   with Authelia on LLDAP is the LLDAP `uid`. OpenLDAP works the same way; for Active Directory use
   `(&(objectClass=user)(sAMAccountName={0}))` and `thumbnailPhoto`.

The photo is read at every login: an unchanged photo keeps its stored image, a new one replaces it (it shows from the
next page load), and a removed one falls back to the `picture` claim or the initials. When the directory cannot be
reached or the lookup fails, the current avatar is kept and the reason is logged at WARN. Photos must be images of up
to 1 MB. With `ldaps://` the server certificate is checked against the JVM trust store; for a private CA, mount a
trust store and point `JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/path/to/truststore` at it. Clearing
`REM_HOME_LDAP_URL` removes directory photos at each user's next login.

## Forward-auth mode (Traefik, Nginx, Caddy)

In `header` mode the reverse proxy asks Authelia (or another forward-auth server) whether the request is
authenticated and forwards the identity to rem-home in headers. rem-home has no login of its own and keeps no
session: every request must carry the headers.

```yaml
REM_HOME_AUTH_MODE: header
REM_HOME_TRUSTED_PROXIES: 172.30.0.10/32   # the reverse proxy, as seen by rem-home
REM_HOME_LOGOUT_URL: https://auth.example.com/logout?rd=https://home.example.com/
REM_HOME_ACCOUNT_URL: https://auth.example.com/settings
```

Authelia sends `Remote-User`, `Remote-Groups` (comma-separated), `Remote-Name` and `Remote-Email`, which are
rem-home's defaults. Protect the rem-home host with an Authelia access control rule
(see [`examples/authelia/access-control.yml`](examples/authelia/access-control.yml)):

```yaml
access_control:
  default_policy: 'deny'
  rules:
    - domain: 'home.example.com'
      policy: 'two_factor'
```

### Security warning: trusted proxies

> [!WARNING]
> In `header` mode, **whoever can send a request to rem-home from an address in `REM_HOME_TRUSTED_PROXIES` can
> impersonate any user, including admins**, simply by setting `Remote-User` and `Remote-Groups`.
>
> - Trust only the reverse proxy: prefer a single address (`/32`) over a whole Docker network or LAN range.
> - Do not publish rem-home's port; it must only be reachable through the proxy. Keep other containers off the
>   network shared by the proxy and rem-home, or give the proxy a fixed IP and trust only that IP.
> - Make sure the proxy **removes or overwrites** identity headers sent by clients (all four of them, including
>   when the forward-auth response does not contain one). The examples below do this; check it with the
>   [verification checklist](#manual-verification-checklist-authelia).
> - The default (`127.0.0.1/32,::1/128`) only fits a proxy on the same host connecting to `127.0.0.1` **without**
>   Docker port publishing. With Docker, rem-home usually sees the proxy's container IP or the Docker bridge gateway
>   (for example `172.18.0.1`), not `127.0.0.1`.
>
> The same list controls `Forwarded` / `X-Forwarded-*` headers in both modes, which affect generated URLs
> (OIDC redirects, logout) but not identity in `oidc` mode.

To give the proxy a fixed address, declare the network subnet and a static IP in compose:

```yaml
networks:
  proxy:
    ipam:
      config:
        - subnet: 172.30.0.0/24

services:
  traefik:
    networks:
      proxy:
        ipv4_address: 172.30.0.10
  rem-home:
    networks: [proxy]
    environment:
      REM_HOME_TRUSTED_PROXIES: 172.30.0.10/32
```

### Traefik

Full example: [`examples/traefik/compose.traefik.yml`](examples/traefik/compose.traefik.yml).

```yaml
services:
  authelia:
    labels:
      traefik.http.middlewares.authelia.forwardAuth.address: 'http://authelia:9091/api/authz/forward-auth'
      traefik.http.middlewares.authelia.forwardAuth.trustForwardHeader: 'true'
      traefik.http.middlewares.authelia.forwardAuth.authResponseHeaders: 'Remote-User,Remote-Groups,Remote-Name,Remote-Email'
  rem-home:
    labels:
      traefik.enable: 'true'
      traefik.http.routers.rem-home.rule: 'Host(`home.example.com`)'
      traefik.http.routers.rem-home.entrypoints: 'websecure'
      traefik.http.routers.rem-home.tls: 'true'
      traefik.http.routers.rem-home.middlewares: 'authelia@docker'
      traefik.http.services.rem-home.loadbalancer.server.port: '8080'
```

### Nginx

Full example: [`examples/nginx/rem-home.conf`](examples/nginx/rem-home.conf). The protected location copies the
identity from Authelia's `auth_request` response; `proxy_set_header` always overwrites what the client sent.

```nginx
location / {
    auth_request /internal/authelia/authz;
    auth_request_set $user $upstream_http_remote_user;
    auth_request_set $groups $upstream_http_remote_groups;
    auth_request_set $name $upstream_http_remote_name;
    auth_request_set $email $upstream_http_remote_email;
    auth_request_set $redirection_url $upstream_http_location;
    error_page 401 =302 $redirection_url;

    proxy_set_header Remote-User $user;
    proxy_set_header Remote-Groups $groups;
    proxy_set_header Remote-Name $name;
    proxy_set_header Remote-Email $email;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Host $host;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_pass http://rem-home:8080;
}

location = /internal/authelia/authz {
    internal;
    proxy_pass http://authelia:9091/api/authz/auth-request;
    proxy_set_header X-Original-Method $request_method;
    proxy_set_header X-Original-URL $scheme://$http_host$request_uri;
    proxy_set_header X-Forwarded-For $remote_addr;
    proxy_set_header Content-Length "";
    proxy_set_header Connection "";
    proxy_pass_request_body off;
}
```

### Caddy

Full example: [`examples/caddy/Caddyfile`](examples/caddy/Caddyfile).

```caddyfile
home.example.com {
	forward_auth authelia:9091 {
		uri /api/authz/forward-auth
		copy_headers Remote-User Remote-Groups Remote-Name Remote-Email
	}
	reverse_proxy rem-home:8080
}
```

Use a current Caddy 2 release and verify with the checklist that a client-supplied `Remote-Groups` header does not
reach rem-home.

### Logout in forward-auth mode

*Log out* redirects to `REM_HOME_LOGOUT_URL`; with Authelia use `https://auth.example.com/logout?rd=https://home.example.com/`
so the user signs out of the SSO session and lands on the login portal.

## Other identity providers

rem-home works with any OpenID Connect provider (or any forward-auth server that sends identity headers). General
rules:

- Create a **confidential** client with the authorization code flow, PKCE `S256` and `client_secret_basic`
  authentication.
- Redirect URI: `https://home.example.com/login/oauth2/code/rem-home` (prefix the sub-path if you use one).
- The issuer must match the `issuer` of the discovery document **exactly** (watch trailing slashes).
- Groups must arrive in a claim of the ID token or of UserInfo, as a JSON array of strings or a comma-separated
  string. Set `REM_HOME_AUTH_OIDC_GROUPS_CLAIM` if the claim is not called `groups`. Only top-level claims are
  read (not nested ones such as `realm_access.roles`).
- Group names containing whitespace or commas are ignored, because they can never match an app. Use names such as
  `jellyfin_user` or `media-users`.
- If the provider rejects the `groups` scope, set `REM_HOME_AUTH_OIDC_SCOPES=openid,profile,email` and make it send
  the groups claim in another way.

| Provider | Issuer (`REM_HOME_AUTH_OIDC_ISSUER_URI`) | Groups |
|----------|-------------------------------------------|--------|
| Authentik | `https://authentik.example.com/application/o/<application-slug>/` (with trailing slash) | The default `profile` scope mapping includes a `groups` claim with the group names. Use `REM_HOME_AUTH_OIDC_SCOPES=openid,profile,email`. Authentik's built-in groups contain spaces (for example `authentik Admins`): create rem-home groups without spaces. Forward-auth through the authentik outpost sends `X-authentik-username` and `X-authentik-groups` (separated by `\|`): set `REM_HOME_AUTH_HEADER_USER`, `REM_HOME_AUTH_HEADER_GROUPS`, `REM_HOME_AUTH_HEADER_NAME`, `REM_HOME_AUTH_HEADER_EMAIL` and `REM_HOME_AUTH_HEADER_GROUPS_SEPARATOR=\|`. |
| Keycloak | `https://keycloak.example.com/realms/<realm>` | Not sent by default. Create a client scope named `groups` with a *Group Membership* mapper (token claim name `groups`, *Full group path* off, added to the ID token and UserInfo) and assign it to the client. To use roles instead, add a *User Realm Role* mapper with claim name `roles` and set `REM_HOME_AUTH_OIDC_GROUPS_CLAIM=roles`. Enable *Client authentication* and set PKCE method `S256`. |
| Pocket ID | `https://id.example.com` | Supports the `groups` scope and claim out of the box; create user groups and an OIDC client with the callback URL above. |
| Zitadel, Kanidm, Dex, others | The provider's issuer | Map group or role membership to a top-level claim (array or comma-separated string) and set `REM_HOME_AUTH_OIDC_GROUPS_CLAIM` accordingly. |

Providers without groups (for example a plain Google login) still work: users only see apps without required groups,
and nobody can be admin.

## Reverse proxy and sub-path deployment

### Behind a reverse proxy

- Terminate TLS at the proxy and forward to rem-home on port `8080` over HTTP.
- The proxy should send `X-Forwarded-Proto` and `X-Forwarded-Host` (Traefik and Caddy do it by default; see the
  Nginx snippet above). rem-home applies them **only** when the request comes from `REM_HOME_TRUSTED_PROXIES`.
- Alternatively, or in addition, set `REM_HOME_PUBLIC_URL` so the OIDC redirect URI and the post-logout redirect
  never depend on request headers.

### Sub-path (`https://example.com/home/`)

1. Set `SERVER_SERVLET_CONTEXT_PATH=/home` (leading slash, no trailing slash).
2. Configure the proxy to forward `/home/...` to rem-home **without stripping the prefix**:
   - Traefik: rule ``Host(`example.com`) && PathPrefix(`/home`)``, no `stripPrefix` middleware.
   - Nginx: `location /home/ { proxy_pass http://rem-home:8080; ... }` (no URI part after the upstream).
   - Caddy: `handle /home/* { reverse_proxy rem-home:8080 }` (`handle`, not `handle_path`).
3. In OIDC mode, register the redirect URI `https://example.com/home/login/oauth2/code/rem-home` and, if you use it,
   set `REM_HOME_PUBLIC_URL=https://example.com/home`.

The web UI needs no rebuild: rem-home writes the context path into `<base href>` of the page, and the image health
check uses `SERVER_SERVLET_CONTEXT_PATH` automatically.

## Backup and upgrades

- **Backup**: everything (apps, settings, icons, wallpaper) is in PostgreSQL. Back it up with
  `docker compose exec postgres pg_dump -U remhome remhome > rem-home.sql`. The rem-home container is stateless and
  has no volume.
- **Upgrade**: change the image tag and run `docker compose up -d`. Database migrations (Flyway) run automatically on
  startup. Read the release notes before upgrading across major versions.

## Troubleshooting

| Symptom | Likely cause |
|---------|--------------|
| Container exits at startup mentioning `rem-home.auth.mode` or another property | A required variable is missing or invalid; the message names it. |
| OIDC mode does not start, log mentions the issuer | The container cannot reach `REM_HOME_AUTH_OIDC_ISSUER_URI` (DNS, TLS with a private CA, network) or the issuer does not match exactly. |
| The LDAP avatar does not show | Look for the WARN about the LDAP photo lookup: wrong bind DN or password, wrong `REM_HOME_LDAP_USER_BASE_DN`, or the container cannot reach the directory. A filter that matches several entries is also refused. With `LOGGING_LEVEL_IO_GITHUB_KATAREM_REMHOME=DEBUG` the log shows when the photo is larger than 1 MB or not an image. The new photo appears after the next login and a page reload. |
| Provider says the `redirect_uri` is invalid | Set `REM_HOME_PUBLIC_URL`, or add the proxy to `REM_HOME_TRUSTED_PROXIES` so `X-Forwarded-Proto/Host` are applied; register exactly `<public URL>/login/oauth2/code/rem-home`. |
| `header` mode always answers `401` | The proxy does not send `Remote-User`, or the proxy's address is not in `REM_HOME_TRUSTED_PROXIES` (with Docker it is rarely `127.0.0.1`). |
| Signed in but no apps / not admin | Check `GET /api/me` in the browser: the `groups` there are what rem-home received. Fix the groups claim/scope (OIDC) or the groups header. |
| An app has no icon | The site did not expose one, redirected to the login portal, declared it on another host with a private address, or uses a certificate the JVM does not trust. Pick a dashboard-icons name, an image URL or upload one. |
| A script calling the API gets `403` on its second `POST`/`PUT`/`DELETE` | CSRF protection: the `XSRF-TOKEN` cookie is renewed after authenticated requests. Send the current cookie value in the `X-XSRF-TOKEN` header on every mutating request (keep a cookie jar), not the first token you received. |

## Manual verification checklist (Authelia)

For an automated OIDC login check against a real Authelia instance, run `bash e2e/authelia/run-oidc-smoke.sh`
(see [`e2e/authelia/README.md`](e2e/authelia/README.md)); it prints `SMOKE OK` on success.

Use it after installing or upgrading, or to validate a change. Prepare two Authelia users: `alice` in group
`jellyfin_user` and `bob` in group `rem_home_admin`. As `bob`, create three apps: `Public` (no groups), `Jellyfin`
(group `jellyfin_user`) and `Ops` (group `ops`, *Open in new tab* checked).

**Both modes**

- [ ] `docker compose ps` shows rem-home as `healthy`; `curl -s https://home.example.com/actuator/health` returns
      `{"status":"UP"...}`.
- [ ] Opening `https://home.example.com` signed out sends you to Authelia.
- [ ] As `alice`: the home page shows the welcome message with her name and exactly `Public` and `Jellyfin`; there
      is no *Administration* entry; `https://home.example.com/admin` shows *Not authorized*; `GET /api/admin/apps` returns
      `403`.
- [ ] As `bob`: the home page shows only `Public` (not `Jellyfin`, not `Ops`, he is not in those groups); the admin
      screen lists all three apps.
- [ ] Clicking `Public` opens it in the same tab; an app with *Open in new tab* opens a new tab.
- [ ] Creating an app with an automatic icon shows its icon within a few seconds (after a page refresh); uploading
      a `.txt` file as icon is rejected.
- [ ] Changing the welcome message and the wallpaper is visible on the home page.
- [ ] Uploading a favicon in *Administration → Settings* changes the tab icon at once, and it shows on the home page
      and the admin pages after a reload; removing it brings back the browser's default icon.
- [ ] The avatar menu shows *Settings* and *Log out* to everyone, *Administration* only to admins and *Account* only
      when `REM_HOME_ACCOUNT_URL` is set.
- [ ] In *Settings*, choosing *Dark* or *Light* changes the theme at once and survives a reload without a flash of
      the other theme; *System* follows the operating system again. The chosen language also survives a reload.
- [ ] *Account* opens `REM_HOME_ACCOUNT_URL`; *Log out* ends at Authelia's logout/login page, and opening rem-home
      again asks for a login.
- [ ] With the browser language set to Spanish the UI is in Spanish (*Cerrar sesión*).

**OIDC mode**

- [ ] The authorization request to Authelia contains `code_challenge_method=S256` and the `groups` scope.
- [ ] `GET /api/me` as `alice` returns `"groups":["jellyfin_user"]` and `"admin":false`.
- [ ] With a `picture` URL for `alice` in Authelia, `GET /api/me` returns an `avatarUrl` (`api/images/…`) a few
      seconds after logging in, and her avatar shows the picture after a page reload; without it, the avatar shows her
      initials.

**Forward-auth mode**

- [ ] With the LDAP variables set and an avatar uploaded for `alice` in LLDAP, `GET /api/me` returns an `avatarUrl`
      a few seconds after logging in and the avatar shows her LLDAP photo after a page reload; changing the photo in
      LLDAP shows after the next login.
- [ ] Forged headers through the proxy are ignored: signed in as `alice`,
      `curl -H 'Remote-Groups: rem_home_admin' -b '<alice session cookie>' https://home.example.com/api/me` still
      returns `"admin":false`.
- [ ] Direct access bypassing the proxy is rejected: from another container or host,
      `curl -H 'Remote-User: bob' -H 'Remote-Groups: rem_home_admin' http://<rem-home address>:8080/api/me` returns
      `401` (or the port is not reachable at all).

**Sub-path (optional)**

- [ ] With `SERVER_SERVLET_CONTEXT_PATH=/home`, `https://example.com/home/` and a deep link such as
      `https://example.com/home/admin/apps` load correctly, and login/logout return to `/home/`.

## Local development

### Prerequisites

- JDK 25 (Gradle uses toolchains; it does not download JDKs automatically).
- Node.js 26.14 (see `frontend/.nvmrc`) and pnpm 12.26 (`corepack` is not bundled with Node 26:
  `npm install -g pnpm@12.26.0`; the version is pinned in `frontend/package.json`).
- Docker, for PostgreSQL in development and Testcontainers in tests (or a local PostgreSQL, see below).

### Build and test

```bash
./gradlew build
```

One command builds and tests everything: Spotless formatting check (Java, palantir-java-format), backend unit and
integration tests (PostgreSQL via Testcontainers), frontend lint, typecheck and tests (`pnpm run ci:check`), the
frontend production build and the executable jar `build/libs/rem-home-<version>.jar` with the SPA inside.

Useful tasks and commands:

| Command | What it does |
|---------|--------------|
| `./gradlew spotlessApply` | Formats the Java and Gradle sources. |
| `./gradlew test -PupdateOpenApi` | Regenerates `openapi/rem-home.json` from the running API (commit the result). |
| `./gradlew bootJar -PskipFrontend` | Builds the jar reusing an existing `frontend/dist` (used by the Dockerfile). |
| `pnpm --dir frontend dev` | Vite dev server with hot reload; proxies `/api`, `/logout`, `/oauth2`, `/login` and `/favicon` to `localhost:8080`. |
| `pnpm --dir frontend test` | Frontend tests (Vitest). |
| `pnpm --dir frontend lint` / `typecheck` / `format` | ESLint, TypeScript and Prettier. |

### Running the backend locally

`compose.yaml` at the repository root starts only PostgreSQL for development (credentials from `.env`, see
`.env.example`). With Docker available, Spring Boot's Docker Compose support starts it automatically when you run
the application. Then, for example in forward-auth mode:

```bash
REM_HOME_AUTH_MODE=header REM_HOME_LOGOUT_URL=https://auth.example.com/logout ./gradlew bootRun
curl -s -H 'Remote-User: alice' -H 'Remote-Groups: rem_home_admin' localhost:8080/api/me
```

### Tests without Docker

Integration tests use Testcontainers (`postgres:18.7-alpine`) by default. Without a Docker daemon, point them to an
existing, **dedicated** PostgreSQL database (its tables are truncated by the tests):

```bash
export REM_HOME_TEST_DB_URL=jdbc:postgresql://localhost:5432/remhome_test
export REM_HOME_TEST_DB_USERNAME=remhome
export REM_HOME_TEST_DB_PASSWORD=remhome
./gradlew build
```

Setting `REM_HOME_TEST_DB_URL` activates the `localdb` test profile (`src/test/resources/application-localdb.yml`).
To run the jar against a local database without Docker Compose, also set `SPRING_DOCKER_COMPOSE_ENABLED=false` and
the `SPRING_DATASOURCE_*` variables.

### Documentation check

```bash
bash scripts/check-docs.sh
```

Verifies that the required documents and README sections exist, that every `REM_HOME_*` variable used in
`src/main/resources/application.yml` is documented here, and that relative links in the docs resolve.

### Conventions

- Commits and PR titles follow [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`…);
  they drive the version number and the changelog.
- Code, comments and docs in English; UI texts live in `frontend/src/locales/{en,es}`.
- Backend: hexagonal architecture per bounded context (`domain` has no framework dependencies, enforced by ArchUnit).

## Releases

Releases are fully automated by GitHub Actions:

- Every pull request to `main` runs CI (`.github/workflows/ci.yml`): build and tests, Docker image build and smoke
  test, and a Conventional Commits check of the PR title.
- Every push to `main` runs `.github/workflows/release.yml`. If there are releasable commits since the last tag, it
  computes the next [SemVer](https://semver.org/) version (`fix`/`perf` → patch, `feat` → minor, `!`/`BREAKING CHANGE`
  → major; the first release is `0.1.0`), updates `CHANGELOG.md` in a `chore(release): X.Y.Z [skip ci]` commit, tags
  `vX.Y.Z`, creates a GitHub Release with the changelog and the jar, and publishes
  `ghcr.io/katarem/rem-home:X.Y.Z` and `:latest` for `linux/amd64` and `linux/arm64`. Commits that are only `docs`,
  `chore`, `test`, `ci`… build but publish nothing.
- `CHANGELOG.md` is generated by the pipeline ([git-cliff](https://git-cliff.org/)); do not edit it by hand.

### Branch protection

`main` is currently **not protected**: the release job pushes the `chore(release)` commit and the tag to `main` with
the default `GITHUB_TOKEN`. Later, protect `main` with a repository ruleset:

1. *Settings → Rules → Rulesets → New branch ruleset*, target the default branch, enforcement *Active*.
2. Enable *Require a pull request before merging* (squash merge), *Require status checks to pass* (`build`, `docker`,
   `pr-title`), *Block force pushes* and *Restrict deletions*.
3. Under *Bypass list*, add **GitHub Actions** (the `github-actions` app) so the release workflow can still push the
   `chore(release)` commit and the tag. If the bypass is not available for your account type, use a fine-grained
   token or a GitHub App with `contents: write` stored as a repository secret and use it as `GH_TOKEN` in the
   release job's *Push the release commit and tag* step.

### When a release fails half-way

The release job publishes nothing until the `vX.Y.Z` tag is pushed, and it stops without publishing if `main` moved
while it ran (the next queued run releases the newer commit). If the image push or the GitHub Release creation fails
*after* the tag was pushed, re-running the job does not help (it stops at *Check that main has not moved*, because
`main` now has the release commit). Recover by hand from the tag:

```bash
git fetch --tags && git switch --detach vX.Y.Z
./gradlew bootJar -Pversion=X.Y.Z
docker buildx build --platform linux/amd64,linux/arm64 --build-arg VERSION=X.Y.Z \
  -t ghcr.io/katarem/rem-home:X.Y.Z -t ghcr.io/katarem/rem-home:latest --push .
gh release create vX.Y.Z build/libs/rem-home-X.Y.Z.jar --verify-tag --title vX.Y.Z --generate-notes
```

### Making the container image public

The first image published to GHCR by a personal account is **private**. To make it public once:

1. Open your profile → *Packages* → `rem-home` (or `https://github.com/users/katarem/packages/container/package/rem-home`).
2. *Package settings* → *Danger Zone* → *Change visibility* → *Public*.
3. In *Manage Actions access*, make sure the `katarem/rem-home` repository has *Write* access, and link the package to
   the repository if it is not linked yet (the image's `org.opencontainers.image.source` label normally links it).

## Architecture decisions and roadmap

- [ADR-0001: Single repository and single Docker image](docs/adr/0001-single-repository-and-image.md)
- [ADR-0002: Store icons and wallpapers in PostgreSQL](docs/adr/0002-store-images-in-postgresql.md)
- [ROADMAP.md](ROADMAP.md): planned features (categories, search, health checks, themes, import/export…).

## License

[MIT](LICENSE) © 2026 katarem
