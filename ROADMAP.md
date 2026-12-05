# Roadmap

Features that are intentionally **not** part of the first release (MVP), grouped by area and prioritised.
Priorities are a statement of intent, not a commitment:

- **P1 – next**: the most requested gaps for daily use; planned for the next minor releases.
- **P2 – later**: valuable, but the launcher is usable without them.
- **P3 – ideas**: nice to have; may never happen unless someone needs them.

Ideas and votes are welcome as GitHub issues.

## Launcher experience

| Priority | Feature | Notes |
|----------|---------|-------|
| P1 | Categories / sections | Group apps under headings (Media, Infrastructure, Home…), with their own order. |
| P1 | Search and keyboard launcher | Type to filter apps; `/` or `Ctrl+K` to focus, `Enter` to open the first match. |
| P1 | Drag & drop ordering | Reorder apps in the admin screen instead of editing `sortOrder` numbers. |
| P2 | Favourites / per-user pinning | Each user pins or hides apps on their own home (stored per username). |
| P2 | App health checks | Optional periodic check per app with an up/down badge; never blocks rendering the home page. |
| P2 | Internal and external URLs | One app with a LAN URL and a remote URL; pick automatically or let the user choose. |
| P2 | Bookmarks / links | Plain links (docs, dashboards, external sites) next to the apps, also filtered by group. |
| P2 | Announcement banner | Admin message with optional start/end date (maintenance windows). |
| P3 | Widgets | Clock, weather, calendar, service stats… opt-in and server-side to keep secrets out of the browser. |
| P3 | Markdown welcome message | Limited, sanitised Markdown (links, bold) in the welcome text. |
| P3 | Localised welcome message | One welcome text per language. |

## Look and feel

| Priority | Feature | Notes |
|----------|---------|-------|
| P1 | Light/dark theme | Follow the system preference with a manual override. |
| P2 | Themes and accent colour | Admin-selectable palettes; tile size and density. |
| P2 | Wallpaper per group or per user | Fallback to the global wallpaper. |
| P3 | Custom CSS | Admin-provided stylesheet, served with a strict CSP. |
| P3 | More languages | Community translations on top of English and Spanish. |
| P3 | Installable PWA | Manifest + service worker for a home-screen shortcut on phones and tablets. |

## Icons

| Priority | Feature | Notes |
|----------|---------|-------|
| P1 | Custom CA / self-signed certificates for icon discovery | Trust a user-provided CA bundle so apps with internal certificates get their icon. |
| P2 | Periodic icon refresh | Re-run discovery for AUTO icons on a schedule (today: on save or with the refresh button). |
| P2 | Icon picker | Search dashboard-icons (and other sets such as selfh.st/icons) by name with previews. |
| P2 | Orphan image cleanup | Scheduled job that deletes images no longer referenced by any app or setting. |
| P3 | Opt-in insecure TLS for discovery | Per-app "skip TLS verification" for discovery only, clearly marked as unsafe. |
| P3 | Self-hosted icon mirror | Configure an internal mirror so no request leaves the network. |

## Access control and identity

| Priority | Feature | Notes |
|----------|---------|-------|
| P1 | Lazy OIDC discovery | Start even when the identity provider is down and retry discovery, instead of failing the startup. |
| P2 | Richer visibility rules | "All of" groups, excluded groups, and explicit user lists in addition to "any of" groups. |
| P2 | Several admin groups | `REM_HOME_ADMIN_GROUP` as a list. |
| P2 | Restrict images to visible apps | Serve an icon only to users who can see its app (today any authenticated user with the image id can load it). |
| P2 | Back-channel / front-channel logout | React to logouts initiated at the identity provider. |
| P3 | Group name mapping | Aliases between IdP group names and rem-home groups (for example LDAP DNs). |
| P3 | Local accounts | Built-in login for setups without an identity provider. Low priority: rem-home is designed to sit behind an IdP. |

## Configuration and data

| Priority | Feature | Notes |
|----------|---------|-------|
| P1 | Export / import | Download and restore apps, settings and images as one file (backup and migration). |
| P2 | Import from other dashboards | Homer, Homepage and Dashy configuration files. |
| P2 | Configuration as code | Optional YAML file with apps and settings, applied at startup (GitOps-friendly), with the admin UI read-only for managed apps. |
| P2 | Audit log | Who changed which app or setting and when. |
| P3 | Docker / Kubernetes discovery | Suggest apps from container labels or ingress resources. |

## Operations and delivery

| Priority | Feature | Notes |
|----------|---------|-------|
| P1 | Protect `main` | Ruleset that requires the CI checks and lets GitHub Actions bypass it for the `chore(release)` commit (see README, "Releases"). |
| P2 | Supply chain | Signed images (cosign), SBOM and build provenance attestations on every release. |
| P2 | Metrics | Prometheus endpoint (Micrometer) behind its own access rule. |
| P2 | Helm chart | For Kubernetes homelabs (k3s, Talos). |
| P3 | Smaller runtime image | Distroless or jlink-based runtime; optional GraalVM native image. |
| P3 | Other databases | Only if there is real demand; PostgreSQL stays the reference. |

## Quality

| Priority | Feature | Notes |
|----------|---------|-------|
| P1 | Browser end-to-end tests | Playwright tests of the home and admin flows in CI. |
| P1 | Authelia end-to-end test in CI | Run the OIDC smoke test (`e2e/authelia/run-oidc-smoke.sh`) in a GitHub Actions job. |
| P2 | Accessibility audit | Automated axe checks plus a manual keyboard and screen reader pass. |
| P2 | Screenshots and demo | Screenshots in the README and a demo compose file with a test identity provider. |
