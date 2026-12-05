# ADR-0001: Single repository and single Docker image for backend and web UI

- Status: Accepted
- Date: 2026-12-05
- Deciders: katarem

## Context and Problem Statement

rem-home has two parts: a Spring Boot backend (REST API, authentication, icon discovery, persistence) and a
React + Vite single-page application (the launcher and the admin screens).

The approved technology stack recommends **one repository per deployable component** (backend, web app, mobile app),
each with its own CI/CD and version, using the backend's OpenAPI specification as the contract between them. Applied
literally, rem-home would be two repositories and two images (an API image and a static web server image).

rem-home is a self-hosted homelab tool. Its users deploy it with a single `docker compose` file behind a reverse proxy
and an identity provider, often on a sub-path. How should the code and the deliverable be organised?

## Decision Drivers

- **Simple installation**: one image, one container (plus PostgreSQL), one version to pin and upgrade.
- **Authentication works without extra wiring**: the OIDC login, the session cookie, CSRF protection and forward-auth
  headers must apply to the UI and the API alike. A same-origin deployment avoids CORS, cross-site cookies and
  duplicating proxy/forward-auth rules for two upstreams.
- **Reverse proxy and sub-path support**: the server must inject the base path (`<base href>`) into `index.html` so the
  same build works at `/` and at `/home/`.
- **Consistent releases**: the UI and the API change together for almost every feature; one release must contain a
  matching pair.
- **Keep the contract discipline** of the approved stack (versioned OpenAPI, generated client types).

## Considered Options

1. **Two repositories, two images** (approved stack default): backend image + static web image (for example Nginx
   serving the SPA), versioned and released independently.
2. **One repository, two images**: monorepo that still publishes an API image and a web image.
3. **One repository, one image**: the Gradle build compiles the SPA and packages it into the Spring Boot jar; the
   backend serves the SPA and the API from the same origin.

## Decision Outcome

Chosen option: **3. One repository, one image**, because it is the only option that gives homelab users a
single-container installation with same-origin authentication and sub-path support out of the box, while keeping the
API contract explicit.

How the contract discipline is preserved:

- The OpenAPI document is versioned in `openapi/rem-home.json`. A backend integration test (`OpenApiContractIT`)
  fails when the running API and the file diverge (`./gradlew test -PupdateOpenApi` rewrites it on purpose).
- The frontend generates its TypeScript types from that file (`pnpm gen:api`), without starting the backend, and
  only talks to the API through the generated client.
- The frontend remains a standalone Vite project in `frontend/` with its own lint, typecheck and tests; `./gradlew
  build` runs them (`frontendCheck`) and copies `frontend/dist` into the jar.

### Consequences

- Good: one `docker compose` service, one image tag (`ghcr.io/katarem/rem-home:X.Y.Z`), one release and changelog.
- Good: no CORS, a single session cookie and a single set of reverse proxy / forward-auth rules.
- Good: the server rewrites `<base href>` from the servlet context path, so sub-path deployments need no rebuild.
- Bad: building the jar requires Node.js and pnpm in addition to the JDK. Mitigated by a multi-stage `Dockerfile`
  (a Node stage builds the SPA; the Gradle stage uses `-PskipFrontend`) and by pinning versions (`frontend/.nvmrc`,
  `packageManager`).
- Bad: the UI and the API cannot be released or scaled independently. Acceptable for a single-user/household tool.
- Neutral: this is a documented deviation from the approved stack; it applies only to rem-home.

### Revisit when

- A second client of the API appears (for example a mobile app or third-party integrations) that needs its own
  release cadence, or
- The SPA needs to be hosted separately (CDN, different origin).

At that point split the frontend into its own repository/image and keep `openapi/rem-home.json` as the contract.
