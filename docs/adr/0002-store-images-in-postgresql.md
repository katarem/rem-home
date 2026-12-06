# ADR-0002: Store icons and wallpapers in PostgreSQL

- Status: Accepted
- Date: 2026-12-05
- Deciders: katarem

## Context and Problem Statement

rem-home stores binary images:

- **App icons**: discovered automatically from the app URL, downloaded from dashboard-icons or an external URL, or
  uploaded by the admin. At most 1 MB each.
- **Wallpaper**: uploaded by the admin. At most 10 MB, a single one.

A typical installation has tens of apps, so the total is a few megabytes. Images must survive container restarts and
upgrades, be part of the backup, and be served quickly to every page load without rem-home contacting the apps again.
Where should these images be stored?

## Decision Drivers

- **Simple operations**: homelab users should back up and restore one thing.
- **Stateless container**: the image runs as a non-root user (uid 10001); writable volumes bring ownership and
  permission problems on many NAS and Docker setups.
- **Consistency**: an app and its icon, or the settings and the wallpaper, must change atomically; no orphan files.
- **Performance** is not critical (small files, few users), but the browser must not download the same image twice.

## Considered Options

1. **`bytea` column in PostgreSQL** (`images` table referenced by `apps` and `settings`).
2. **Files on a Docker volume** (paths stored in the database).
3. **S3-compatible object storage** (MinIO, Garage…).

## Decision Outcome

Chosen option: **1. `bytea` in PostgreSQL**, because it keeps rem-home to one stateful dependency that users already
run and back up, gives transactional consistency for free, and the data volume is tiny.

Design details:

- Images are **immutable**: replacing an icon or a wallpaper inserts a new row with a new UUID and deletes the old row
  in the same transaction.
- Each row stores the detected content type (by magic bytes, not by file name), size and SHA-256.
- `GET /api/images/{id}` serves them with `Cache-Control: private, max-age=31536000, immutable` and an `ETag` (the
  SHA-256), so browsers fetch each image once.
- Upload limits (1 MB icons, 10 MB wallpaper) are enforced by the application and by the multipart configuration.

### Consequences

- Good: `pg_dump` is a complete backup; the rem-home container has no volume and can be recreated at will.
- Good: no file permission issues with the non-root container user.
- Good: no orphan files; foreign keys (`on delete set null`) and transactions keep references valid.
- Bad: images travel through the JVM and the database connection on the first request of each browser. Mitigated
  by immutable caching; the volume is small.
- Bad: the database grows with image content and old rows produce dead tuples until autovacuum runs. Negligible at
  homelab scale.
- Neutral: if large media (for example many high-resolution wallpapers) is ever needed, revisit with option 2 or 3
  behind the existing `ImageRepository` port, without changing the domain or the API.

## Pros and Cons of the Options

### 1. `bytea` in PostgreSQL

- Good: single backup, transactional, stateless container.
- Bad: not suited to large or numerous files.

### 2. Files on a Docker volume

- Good: cheap reads, could be served by the proxy directly.
- Bad: a second thing to mount and back up, uid/gid problems with a non-root image, orphan files on failures,
  no atomicity with database changes.

### 3. S3-compatible object storage

- Good: scales to any size.
- Bad: an extra service to run and secure for a few megabytes of icons; overkill for a homelab launcher.
