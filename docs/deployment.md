# Deployment

This guide covers running blog-cms with Docker Compose (`docker-compose.prod.yml`).
Background: ADR-023 (themes, site modes, admin under `/admin`), ADR-026 (installation).

## Images

| Image                              | Contents                                                              | Build context |
|------------------------------------|-----------------------------------------------------------------------|---------------|
| `ghcr.io/baldur4464/blog-cms`       | Spring Boot app **plus the admin** (`frontend`) **and the bundled default theme** (`themes/default`) | repository root, `backend/Dockerfile` |
| `ghcr.io/baldur4464/blog-cms-admin` | Optional: nginx with only the admin, to host it apart from the backend | repository root, `frontend/Dockerfile` |
| `postgres:17-alpine`               | Database                                                              | –             |

`docker-compose.prod.yml` runs two containers: `backend` (image `blog-cms`) and `db`.

The backend image runs `npm run package` for the default theme and adds the ZIP as
`bundled-themes/*.zip`. On startup the backend installs it, or updates it when the image
contains a higher version. Installed themes and media live in the `media_storage` volume
(`/app/storage`), so uploaded themes survive image updates.

```bash
cp .env.example .env    # DB_PASSWORD, JWT_SECRET, SITE_PUBLIC_URL, …
docker compose -f docker-compose.prod.yml up -d --build
```

## First admin (setup wizard)

On the first start there is no user yet. Open `https://example.com/admin/` and the admin
leads you to the setup wizard (`/admin/setup`): setup token, admin account, website title.
After that you are signed in. The wizard closes for good as soon as the first user exists.

The wizard asks for a **setup token**, so nobody else can take over a fresh instance:

* Set `SETUP_TOKEN` in `.env` to a random value, e.g. `openssl rand -base64 24`, or
* leave it empty: the backend then creates a new token on every start and prints the full
  link in its log (`docker compose -f docker-compose.prod.yml logs backend`).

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

The backend serves all of it on port 8080, the admin included. Compose publishes it on
`PORT` (default 80). Put a reverse proxy with TLS in front of it. The backend sets the cache
headers and the Content-Security-Policy for the website, and compresses text responses.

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
