# Deployment

This guide covers running blog-cms with Docker Compose (`docker-compose.prod.yml`).
Background: ADR-023 (themes, site modes, admin under `/admin`), ADR-026 (installation).

## Images

| Image                              | Contents                                                              | Build context |
|------------------------------------|-----------------------------------------------------------------------|---------------|
| `ghcr.io/baldur4464/blog-cms`       | Spring Boot app **plus the admin** (`frontend`) **and the bundled default theme** (`themes/default`) | repository root, `backend/Dockerfile` |
| `ghcr.io/baldur4464/blog-cms-admin` | Optional: nginx with only the admin, to host it apart from the backend | repository root, `frontend/Dockerfile` |
| `postgres:17-alpine`               | Database                                                              | –             |

`docker-compose.prod.yml` runs two containers, `app` (image `blog-cms`) and `db`, plus
`caddy` for HTTPS when the `https` profile is on.

The backend image runs `npm run package` for the default theme and adds the ZIP as
`bundled-themes/*.zip`. On startup the backend installs it, or updates it when the image
contains a higher version. Installed themes and media live in the `media_storage` volume
(`/app/storage`), so uploaded themes survive image updates.

## Installation

You need Docker with the Compose plugin. Get `docker-compose.prod.yml` and `.env.example`
from the repository (or a release), then:

```bash
cp .env.example .env    # DB_PASSWORD, JWT_SECRET (e.g. openssl rand -base64 32), SITE_PUBLIC_URL, …
```

**With HTTPS** (a server with a domain): set `DOMAIN=example.com`,
`SITE_PUBLIC_URL=https://example.com` and `PORT=127.0.0.1:8080` in `.env`. The DNS record
must point to the server and ports 80 and 443 must be reachable. Caddy then gets and
renews the certificate itself.

```bash
docker compose -f docker-compose.prod.yml --profile https up -d
```

**Without HTTPS** (local, or behind your own reverse proxy): the app listens on `PORT`
(default 80).

```bash
docker compose -f docker-compose.prod.yml up -d
```

The refresh cookie is `Secure`, so browsers only keep it over HTTPS (and on `localhost`).
To try blog-cms over plain HTTP from another machine, e.g. `http://192.168.1.10`, set
`COOKIE_SECURE=false`. Otherwise you are signed out on every reload. Never do this on the
internet.

Then open `/admin/` and follow the setup wizard (next section).

### Versions

`BLOGCMS_VERSION` selects the image tag (ADR-025):

| Value    | Meaning                                                          |
|----------|------------------------------------------------------------------|
| `0.1`    | newest `0.1.x`; `docker compose … pull && docker compose … up -d` installs bug fixes |
| `0.1.2`  | exactly this version                                             |
| `edge`   | current state of `develop`, for testing only                     |

### Building from source

To run your own changes, build the image instead of pulling it:

```bash
docker compose -f docker-compose.prod.yml -f docker-compose.build.yml up -d --build
```

### Moving from the build-based setup

Older versions of `docker-compose.prod.yml` built the images locally and named the
services `backend` and `frontend`. The data stays in the volumes `blog-cms_pgdata` and
`blog-cms_media_storage`. The project name is now fixed to `blog-cms`, so if your checkout
lives in a directory called `blog-cms`, these volumes are picked up as before.

```bash
docker compose -f docker-compose.prod.yml up -d --remove-orphans
```

`--remove-orphans` removes the old `backend` and `frontend` containers. If your
directory had another name, the old volumes are called `<directory>_pgdata` and
`<directory>_media_storage`; check with `docker volume ls` and copy them before
switching.

## First admin (setup wizard)

On the first start there is no user yet. Open `https://example.com/admin/` and the admin
leads you to the setup wizard (`/admin/setup`): setup token, admin account, website title.
After that you are signed in. The wizard closes for good as soon as the first user exists.

The wizard asks for a **setup token**, so nobody else can take over a fresh instance:

* Set `SETUP_TOKEN` in `.env` to a random value, e.g. `openssl rand -base64 24`, or
* leave it empty: the backend then creates a new token on every start and prints the full
  link in its log (`docker compose -f docker-compose.prod.yml logs app`).

After 10 wrong tokens per minute and IP address the wizard answers `429`.

For automated installations, set `BOOTSTRAP_ADMIN_PASSWORD` instead (plus
`BOOTSTRAP_ADMIN_USERNAME`/`BOOTSTRAP_ADMIN_EMAIL`). The backend then creates the admin on
startup, the wizard does not appear, and the password must be changed at the first login.

## URLs (single domain, default)

```text
https://example.com/           → website (active theme)
https://example.com/admin/     → admin
https://example.com/api/…      → API
https://example.com/media/…    → media files
https://example.com/themes/…   → theme assets
```

The app serves all of it on port 8080, the admin included. The backend sets the cache
headers and the Content-Security-Policy for the website, and compresses text responses.

## Reverse proxy

Behind Caddy, nginx or a load balancer, the backend reads `X-Forwarded-For` and
`X-Forwarded-Proto` (`server.forward-headers-strategy: native`). It trusts them only from
private networks (Docker networks, `localhost`, `10.x`, `172.16–31.x`, `192.168.x`).
Your proxy must send both headers; Caddy does this by itself. Without them, links and
redirects would use `http` and the setup wizard would see the proxy's address instead of
the client's.

Allow request bodies of at least 21 MB for theme uploads (nginx: `client_max_body_size 21m`).

## Public URL

Set `SITE_PUBLIC_URL` to the address of the website, e.g. `https://example.com`.
Without it the CMS cannot build absolute URLs: no sitemap, no feeds, and no
canonical or Open Graph links for search engines and link previews (ADR-024).
The admin shows a notice under *Settings → Search engines* while it is missing.

With the admin on its own domain, this is the **website** domain, not the admin domain.

## Site mode

| `SITE_MODE`        | Effect                                                                        |
|--------------------|-------------------------------------------------------------------------------|
| `themed` (default) | The backend serves the active theme under `/`. Admin shows *Appearance → Themes*. |
| `headless`         | No website and no theme endpoints (`404`). Use your own frontend against the Public API. Menu locations come from `app.menus.locations`, URL patterns of your frontend from `app.site.routes`. |

## Admin on its own domain (recommended)

A theme is JavaScript running on the website's domain. If the admin runs on the same
origin, a malicious theme could call `POST /api/auth/refresh`, because the browser sends
the refresh cookie along with it. Running the admin on its own domain prevents this:

```text
example.com        → website + Public API
admin.example.com  → admin + Admin API
```

1. Put a reverse proxy in front of the backend that routes both domains to it, for example
   nginx with [`docker/nginx/split-domains.conf.example`](../docker/nginx/split-domains.conf.example).
   On the website domain it blocks `/admin`, `/api/admin/` and `/api/auth/`.
2. Leave `COOKIE_DOMAIN` **empty**. The refresh cookie is then host-only and is only ever
   sent to `admin.example.com`.
3. No CORS is needed: the admin calls the API through its own domain.

### Admin calling the API on another origin (advanced)

The admin can also run on a separate origin that does not proxy the API, with the image
`blog-cms-admin`. It reads its settings at startup and writes them to `/admin/config.js`:

| Setting                 | Where                          | Example                        |
|-------------------------|--------------------------------|--------------------------------|
| `API_URL`               | `blog-cms-admin` (environment) | `https://api.example.com`      |
| `SITE_URL`              | `blog-cms-admin` (environment) | `https://example.com/`         |
| `CORS_ALLOWED_ORIGINS`  | backend                        | `https://admin.example.com`    |
| `COOKIE_DOMAIN`         | backend (optional)             | only if the cookie has to be shared across subdomains |

Media previews in the admin use relative `/media/…` URLs, so in this setup the admin domain
still has to proxy `/media/` to the backend. The refresh cookie is `SameSite=Strict`.
This works across subdomains of the same site, such as `admin.example.com` and
`api.example.com`, but not across different sites.

## Themes in production

* Install, update, activate and delete themes in the admin under *Appearance → Themes*.
  Only users with the ADMIN role can do this.
* Upload limit: 20 MB (`app.themes.max-upload-size`). A reverse proxy in front must allow
  request bodies of 21 MB (nginx: `client_max_body_size 21m`).
* Extra CSP sources for themes (e.g. web fonts) go in `app.themes.csp`. The default config
  allows Google Fonts for the default theme.
* If no theme is usable, the website returns `503` with a short notice page.
