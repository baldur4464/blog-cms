# Deployment

This guide covers running blog-cms with Docker Compose (`docker-compose.prod.yml`).
Background: ADR-023 (themes, site modes, admin under `/admin`).

## Images

| Service    | Image contents                                                     | Build context |
|------------|--------------------------------------------------------------------|---------------|
| `backend`  | Spring Boot app **plus the bundled default theme** (`themes/default`) | repository root, `backend/Dockerfile` |
| `frontend` | nginx with the admin SPA under `/admin` and the reverse proxy       | repository root, `frontend/Dockerfile` |
| `db`       | PostgreSQL                                                         | –             |

The backend image runs `npm run package` for the default theme and adds the ZIP as
`bundled-themes/*.zip`. On startup the backend installs it, or updates it when the image
contains a higher version. Installed themes and media live in the `media_storage` volume
(`/app/storage`), so uploaded themes survive image updates.

```bash
cp .env.example .env    # DB_PASSWORD, JWT_SECRET, BOOTSTRAP_ADMIN_PASSWORD, …
docker compose -f docker-compose.prod.yml up -d --build
```

## URLs (single domain, default)

```text
https://example.com/           → website (active theme)
https://example.com/admin/     → admin
https://example.com/api/…      → API
https://example.com/media/…    → media files
https://example.com/themes/…   → theme assets
```

nginx (`docker/nginx/default.conf`) serves the admin itself and proxies everything else to
the backend. The backend sets the cache headers and the Content-Security-Policy for the
website.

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

1. Use [`docker/nginx/split-domains.conf.example`](../docker/nginx/split-domains.conf.example)
   as the nginx config in the `frontend` image (copy or mount it instead of `default.conf`).
   On the website domain it blocks `/admin`, `/api/admin/` and `/api/auth/`.
2. Leave `COOKIE_DOMAIN` **empty**. The refresh cookie is then host-only and is only ever
   sent to `admin.example.com`.
3. No CORS is needed: the admin calls the API through its own domain.

### Admin calling the API on another origin (advanced)

The admin can also run on a separate origin that does not proxy the API:

| Setting                 | Where                   | Example                        |
|-------------------------|-------------------------|--------------------------------|
| `VITE_API_URL`          | build arg of `frontend` | `https://api.example.com`      |
| `CORS_ALLOWED_ORIGINS`  | backend                 | `https://admin.example.com`    |
| `COOKIE_DOMAIN`         | backend (optional)      | only if the cookie has to be shared across subdomains |

Media previews in the admin use relative `/media/…` URLs, so in this setup the admin domain
still has to proxy `/media/` to the backend. The refresh cookie is `SameSite=Strict`.
This works across subdomains of the same site, such as `admin.example.com` and
`api.example.com`, but not across different sites.

## Themes in production

* Install, update, activate and delete themes in the admin under *Appearance → Themes*.
  Only users with the ADMIN role can do this.
* Upload limit: 20 MB (`app.themes.max-upload-size`); nginx allows 21 MB request bodies.
* Extra CSP sources for themes (e.g. web fonts) go in `app.themes.csp`. The default config
  allows Google Fonts for the default theme.
* If no theme is usable, the website returns `503` with a short notice page.
