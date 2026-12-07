# Changelog

All notable changes to this project are documented in this file.
It is generated automatically from the commit history by [git-cliff](https://git-cliff.org); do not edit it by hand.

## [0.3.0](https://github.com/katarem/rem-home/releases/tag/v0.3.0) - 2026-12-07

### Features

- **identity:** Show the OIDC picture claim as the user avatar ([7ecc722](https://github.com/katarem/rem-home/commit/7ecc722d5ab7b83b88ccf2deebef1f1fb023fb63))

### Bug Fixes

- **identity:** Keep usernames out of avatar logs and clarify when the picture shows ([40b1afa](https://github.com/katarem/rem-home/commit/40b1afa18efafc4e733fb535ed52c70d4c05909b))

## [0.2.0](https://github.com/katarem/rem-home/releases/tag/v0.2.0) - 2026-12-07

### Features

- **settings:** Configure the favicon from the admin panel ([f25993a](https://github.com/katarem/rem-home/commit/f25993a9a2878b188290d63d9efb1acad56ea426))
- **web:** Add avatar user menu with theme and language preferences ([09ac56a](https://github.com/katarem/rem-home/commit/09ac56acd5800b2fcad7d135d7831f3f40ad8ebd))

### Bug Fixes

- **web:** Revalidate theme.js on every load and guard the packaged index ([0c2a342](https://github.com/katarem/rem-home/commit/0c2a342aa8dd94aa12ab4287aad60c252013aec8))
- **i18n:** Name the preferences "Configuración" in Spanish ([30a497a](https://github.com/katarem/rem-home/commit/30a497a00885832a89e4e18532d1bbb75ae97216))
- **web:** Keep the avatar focusable while logging out ([73cfcd8](https://github.com/katarem/rem-home/commit/73cfcd8f1cdbc6d8416bac37efabb9b08b0fee58))

## [0.1.0](https://github.com/katarem/rem-home/releases/tag/v0.1.0) - 2026-12-06

### Features

- **web:** Scaffold SPA and add launcher presentational components ([ef54d5a](https://github.com/katarem/rem-home/commit/ef54d5ad6d45be8765077dbdf2e2632eada6ab4b))
- **auth:** Add OIDC and trusted forward-auth header authentication ([d4b792e](https://github.com/katarem/rem-home/commit/d4b792ec9c3da4e0958c3d82fd62dc608f43908e))
- Serve the SPA and add apps, settings and home APIs ([18e6e4e](https://github.com/katarem/rem-home/commit/18e6e4eed8561dfaa3194bb4488675b2b0e08fbf))
- **icons:** Discover app icons automatically with overrides ([a4b80a9](https://github.com/katarem/rem-home/commit/a4b80a9fd5c48178865cbcf4784b170eb330e392))
- **web:** Wire home and admin pages to the API ([2f6e42f](https://github.com/katarem/rem-home/commit/2f6e42fb240f408bb048e724dc8e55561681e96d))

### Bug Fixes

- **upload:** Answer 413 instead of resetting the connection on large uploads ([35d06fc](https://github.com/katarem/rem-home/commit/35d06fcf38f043ecc28509dcce84507c5bf40b20))
- **icons:** Bound icon discovery and block private hosts from page links ([c1391bf](https://github.com/katarem/rem-home/commit/c1391bf80d2002ae70a6ea18e8c7b2085b5f4a39))
- **icons:** Treat NAT64 and 6to4 addresses of private hosts as non-public ([8b437b5](https://github.com/katarem/rem-home/commit/8b437b50aa972d006a67b1872eb3afdb748deaa0))

