# Changelog

## [0.2.1](https://github.com/baldur4464/blog-cms/compare/v0.2.0...v0.2.1) (2026-12-18)


### Bug Fixes

* **admin:** accessible names for all form fields ([#40](https://github.com/baldur4464/blog-cms/issues/40)) ([ad2e2b4](https://github.com/baldur4464/blog-cms/commit/ad2e2b4f88d1ca84a5162b7114d638d896746df3))

## [0.2.0](https://github.com/baldur4464/blog-cms/compare/v0.1.0...v0.2.0) (2026-12-18)


### Upgrade notes

* `BLOGCMS_VERSION=0.1` in `.env` stays on 0.1.x. To update: run `./backup.sh`, set `BLOGCMS_VERSION=0.2` in `.env`, then `docker compose pull && docker compose up -d`.
* New setting `UPDATE_CHECK_ENABLED` (default `true`): once a day the app asks the GitHub API for the latest release and shows admins a notice. Only the request itself is sent. To turn it off, set `UPDATE_CHECK_ENABLED=false` in `.env` and use the `docker-compose.yml` of this release (keep your `.env`); older compose files do not pass the variable to the app.

### Features

* notice about new versions in the admin (ADR-025 step 6) ([f17a8ce](https://github.com/baldur4464/blog-cms/commit/f17a8ce5181a2a6d0aa5b426fa48ad289343058d))


### Bug Fixes

* **admin:** link login and change-password labels to their inputs ([8b3a13f](https://github.com/baldur4464/blog-cms/commit/8b3a13f742767af6a430268fdc181a1fb4894a92))

## 0.1.0 (2026-12-18)


### Features

* add media serving, password self-service, cover image, locale filter and full-text search ([0f60bc2](https://github.com/baldur4464/blog-cms/commit/0f60bc2cf833e3c7a88fa4209a24d8567196710c))
* **api:** complete ADR-015 error catalog and add Location headers ([ea9f0da](https://github.com/baldur4464/blog-cms/commit/ea9f0da08edef2cdaada55c03b99bec22fd38105))
* **auth:** enforce password change for bootstrap admin and admin resets ([7566147](https://github.com/baldur4464/blog-cms/commit/7566147632344bc51c7a9311a15b951be5b8dad3))
* **backend:** implement domain model, REST API and security layer ([e172b33](https://github.com/baldur4464/blog-cms/commit/e172b33f891b6988837487583768f4ae1223507e))
* **backend:** media library with metadata, image sizes and search ([9b1734d](https://github.com/baldur4464/blog-cms/commit/9b1734d6c7b586b3305635e47ba8caba298aaf2a))
* **backend:** site settings for title, tagline and logo ([fd90ced](https://github.com/baldur4464/blog-cms/commit/fd90ced51efa40c70de87229e5f8339e6489aa6e))
* **backend:** theme module with upload, activation and delivery ([b908866](https://github.com/baldur4464/blog-cms/commit/b908866b942437854a9c13cfd5a4c1802b10f764))
* backup and restore scripts, update guide (ADR-025 step 4) ([bba74d6](https://github.com/baldur4464/blog-cms/commit/bba74d6fffad8cb43164b10fbf2132d36326be99))
* **category:** move category labels into per-locale translation table (V12) ([8da70c7](https://github.com/baldur4464/blog-cms/commit/8da70c7b50c34ef0eddc30e42f95610a860a7dd3))
* compose with published images and optional HTTPS via Caddy (ADR-026 step 3) ([7a51a0c](https://github.com/baldur4464/blog-cms/commit/7a51a0c3c22e4110dae3a02883494a1a9a10475c))
* **config:** enforce ADR-014/016 startup validation and complete storage properties ([0e00223](https://github.com/baldur4464/blog-cms/commit/0e002235a55f7d48bbc1af13c6cb12525d49ce80))
* **demo-frontend:** add demo website based on the public API ([b8513fa](https://github.com/baldur4464/blog-cms/commit/b8513fad862fb010a932f12f9a902785c0e6c1a5))
* **demo-frontend:** bold redesign with theme toggle and scroll-driven header ([9970bda](https://github.com/baldur4464/blog-cms/commit/9970bdadc831a19ba4c296bb7a2a4ff085e899fa))
* **deploy:** bundled default theme in backend image, separate admin domain ([fecf7ad](https://github.com/baldur4464/blog-cms/commit/fecf7ade1fb07e709f82962b847bb6ef055014ce))
* **frontend:** add admin UI for pages and menus ([11cb976](https://github.com/baldur4464/blog-cms/commit/11cb976150a1dcf8493e2c4b1471fba66ea2905b))
* **frontend:** add admin UI i18n with language switcher and account persistence ([6d49beb](https://github.com/baldur4464/blog-cms/commit/6d49bebaa18700a59d5881b43845c5effb43016b))
* **frontend:** add line break button to the editor toolbar ([65b9f22](https://github.com/baldur4464/blog-cms/commit/65b9f222cbbf17a7b14bc3a4b20057e195bf8774))
* **frontend:** add WYSIWYG markdown editor for post content ([371cc5c](https://github.com/baldur4464/blog-cms/commit/371cc5c5b051289cdba4e3d54843873a468b8054))
* **frontend:** admin under /admin with themes page ([d06a519](https://github.com/baldur4464/blog-cms/commit/d06a51930ebe326f06e09a464ead4d80376dfe22))
* **frontend:** implement feature modules with routing, data fetching and Tailwind ([65747c0](https://github.com/baldur4464/blog-cms/commit/65747c02f19081cce8e3db571b79d3bd10371bff))
* **frontend:** localize all admin pages and switch category/tag edit to translation endpoints ([f982f2e](https://github.com/baldur4464/blog-cms/commit/f982f2e5c8e23069da08fa05b5ded46666b91430))
* **frontend:** media library page and unified media dialog ([a4ad3fd](https://github.com/baldur4464/blog-cms/commit/a4ad3fd1025acd372ade7a69e93e38e200586ff8))
* **frontend:** settings page for site title, tagline and logo ([6eeaf4d](https://github.com/baldur4464/blog-cms/commit/6eeaf4d7582016308a9fba5320f2ee8f3cb6a4b5))
* **frontend:** show article language badge and move language switcher to global footer ([2908320](https://github.com/baldur4464/blog-cms/commit/2908320422587150acdc200017fd010d66a502b5))
* **i18n:** add locale negotiation, message source and config foundation ([ca6d560](https://github.com/baldur4464/blog-cms/commit/ca6d5605791550417fc0f3a8e61e48631b56a071))
* **i18n:** initialize UI language from account preferredLocale via JWT claim ([42182db](https://github.com/baldur4464/blog-cms/commit/42182dbc6c96644cb15149ba5df058c2c038976b))
* **i18n:** localize service error messages via message keys ([2e496ca](https://github.com/baldur4464/blog-cms/commit/2e496ca561def94905b6b4c0bbed11a37fab5100))
* installer script and manual installation guide (ADR-026 step 4) ([0bba4a0](https://github.com/baldur4464/blog-cms/commit/0bba4a065d46d425c5a02efe04a4a9dbdb5896c9))
* **pages:** add pages with sections, home page setting and nested menus ([b76d399](https://github.com/baldur4464/blog-cms/commit/b76d3990c4244c9006290d7d26c688a4c3f2f9db))
* **post:** add per-language posts via translation groups (V11) ([bde5809](https://github.com/baldur4464/blog-cms/commit/bde580914ce3f7b633cc66459abb78224911eaf9))
* **post:** implement delete semantics and 403 for role/ownership violations ([aebb321](https://github.com/baldur4464/blog-cms/commit/aebb321aa21a05f6bd55579cb2ccea43d8cbdbfa))
* **seo:** inject SEO head into theme index.html with real HTTP status ([2feabe4](https://github.com/baldur4464/blog-cms/commit/2feabe4f69adb7910fca90de99f4a22823765891))
* **seo:** route patterns, public URL and RouteResolver ([3a296da](https://github.com/baldur4464/blog-cms/commit/3a296dad0d020e1cc51acd2e63cc37a7a0fcc889))
* **seo:** SEO fields on posts and pages, SEO site settings ([30f768d](https://github.com/baldur4464/blog-cms/commit/30f768d93cbfb4e2ce3e0076e94f6ebbc5f61efb))
* **seo:** SEO head API and useSeoHead in theme kit ([69b9690](https://github.com/baldur4464/blog-cms/commit/69b96905fa87e4a9164bf10130fb00e76d22a7f2))
* **seo:** sitemaps, robots.txt and RSS feeds ([28de2b7](https://github.com/baldur4464/blog-cms/commit/28de2b7a3aaeddd03763f3bb98997744a8c2f9d2))
* **seo:** slug redirects for posts, pages and categories ([fc2b2e6](https://github.com/baldur4464/blog-cms/commit/fc2b2e64fd5554026b43815d4a223fd38e04c544))
* serve the admin from the backend image (ADR-026 step 1) ([a9990d1](https://github.com/baldur4464/blog-cms/commit/a9990d1115e48032e289f6d57d95ec632ddf95d9))
* setup wizard for the first admin (ADR-026 step 2) ([a42b3f7](https://github.com/baldur4464/blog-cms/commit/a42b3f75119d0b6626f6b1ef749151be14a4bf6a))
* **slug:** stable slugs, explicit override and length-safe generation ([d711990](https://github.com/baldur4464/blog-cms/commit/d711990bfa52b586c9b83596f3ddecd0d0cf857d))
* **tag:** move tag labels into per-locale translation table (V13) ([477ddaf](https://github.com/baldur4464/blog-cms/commit/477ddaf0e255529609e37d9e2330f6ac6460d8b1))
* **themes:** split demo frontend into default theme and theme kit ([b4db25b](https://github.com/baldur4464/blog-cms/commit/b4db25b8ae53b4c4fb081bc1d6934008f371160d))
* **user:** add per-account preferred UI locale (V14) ([3d3f16a](https://github.com/baldur4464/blog-cms/commit/3d3f16abaa9218a7d2a7af40fce1022ae36eebd6))


### Bug Fixes

* **docker:** link theme-kit CLI before npm ci, keep scripts LF ([3df70e1](https://github.com/baldur4464/blog-cms/commit/3df70e1b017b4c05a8fcbbb0a9d520e460c39cc6))
* **frontend:** only proxy media files in the dev server ([706da1d](https://github.com/baldur4464/blog-cms/commit/706da1d06901f73044c8af817a8fe327b2510e04))
* **frontend:** prevent page reload when inserting media in the editor ([6a4bd83](https://github.com/baldur4464/blog-cms/commit/6a4bd83b9885b1b3eda057ea28d814dedb1dd7a2))
* **frontend:** send content locale when creating posts ([c4dc995](https://github.com/baldur4464/blog-cms/commit/c4dc9957139be1fdd9b007d355efc16ddbf3703e))
* **frontend:** separate cover image selection from inline editor images ([c55d8ad](https://github.com/baldur4464/blog-cms/commit/c55d8adaf7d04505903bc666f8b800594ee773bf))
* **gitignore:** scope upload exclusion to storage/ and add missing media modules ([86a4a94](https://github.com/baldur4464/blog-cms/commit/86a4a94e9f480001ac756eb56a85f33aa4373c2d))
* **post:** cast search parameter to avoid bytea binding on null ([27ed373](https://github.com/baldur4464/blog-cms/commit/27ed37344c417c22b1d719f8f527dbfaf6064427))
* **security:** avoid regex backtracking on request paths and zip entry names ([d9532cf](https://github.com/baldur4464/blog-cms/commit/d9532cf184b52569a964475eed8f980157497a4b))
* **security:** return 401 for expired tokens, harden refresh rotation and media uploads ([f31b4c4](https://github.com/baldur4464/blog-cms/commit/f31b4c4aaad9dd0ebebd2d4e49dc1a963c67eff7))
* **theme-kit:** mark CLI script executable ([08f214c](https://github.com/baldur4464/blog-cms/commit/08f214c50ff2fe4dea107b5eb9a42c3d015105ed))
