# blog-cms

A modern, self-hostable, open-source Blog CMS built with Java Spring Boot and React.

Designed to work as a classic blog platform or as a headless CMS — clean REST API, role-based access control, and an extensible open-core architecture.

---

## Features

- **Content management** – create, edit, publish, and archive posts with a full status lifecycle (Draft → Review → Published → Archived)
- **Semantic HTML content** – posts are stored as sanitized HTML with a fixed vocabulary, styling is up to the theme
- **Categories & Tags** – organize content with a flexible taxonomy
- **Media uploads** – upload and manage images and files
- **Role-based access** – three roles out of the box: `ADMIN`, `EDITOR`, `AUTHOR`
- **JWT Authentication** – stateless auth with access + refresh token flow
- **Public REST API** – consume content from any frontend or external client
- **Admin REST API** – fully authenticated management endpoints
- **Self-hostable** – one-command install with Docker, automatic HTTPS, backups and update notices

---

## Installation

On a Linux server with Docker and a domain pointing to it:

```bash
curl -fsSL https://github.com/baldur4464/blog-cms/releases/latest/download/install.sh -o install.sh
sh install.sh
```

The installer asks for your domain, sets up HTTPS with Caddy, generates the secrets and
prints the link to the setup wizard, where you create your admin account.

- **Step by step**, from preparing the server to the first steps in the admin, with
  troubleshooting: [`docs/installation.md`](docs/installation.md)
- **Reference** for operators: manual installation, versions, backups (`backup.sh`/`restore.sh`),
  updates, reverse proxies, site modes and running the admin on its own domain:
  [`docs/deployment.md`](docs/deployment.md)

---

## Tech Stack

**Backend**
- Java 21
- Spring Boot 4
- Spring Security
- Spring Data JPA
- PostgreSQL
- Flyway
- Maven

**Frontend**
- React 19
- TypeScript
- Vite
- React Router
- TanStack Query
- Tiptap (rich-text editor, HTML storage)
- react-i18next

---

## Development

To work on blog-cms itself. To run it, see [Installation](#installation).

### Prerequisites

- Java 21+
- Maven
- PostgreSQL
- Node.js 18+

---

### Backend

1. Clone the repository

```bash
git clone https://github.com/your-username/blog-cms.git
cd blog-cms/backend
```

2. Copy the example environment file and configure it

```bash
cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
```

3. Set your database connection in `application-local.yml`

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/blogcms
    username: your_user
    password: your_password

app:
  bootstrap:
    enabled: true
    admin:
      username: admin
      email: admin@example.com
      password: changeme
```

4. Start the backend with the `local` profile

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Without a profile providing `app.security.jwt.secret` (or the `JWT_SECRET` environment variable), the application refuses to start.

The API is available at `http://localhost:8080`.
An initial admin user will be created automatically on first start.

---

### Frontend

```bash
cd blog-cms/frontend
npm install
npm run dev
```

The admin is available at `http://localhost:5173/admin/`. In production it is served under `/admin`, while `/` shows the website (active theme, ADR-023). Set `VITE_SITE_URL` to change where "View website" points (dev default: `http://localhost:8080/`).

### Default theme (website)

The public website is a theme (ADR-023): a single-page app built only on the Public API – pages from sections, menus, blog and language switching. Themes and the shared [`blog-cms-theme-kit`](packages/theme-kit/README.md) live in an npm workspace at the repository root. A new theme outside the repository starts with `npm create blog-cms-theme@latest my-theme`. See [`themes/default/README.md`](themes/default/README.md).

```bash
cd blog-cms
npm install
npm run dev:theme       # http://localhost:5174 – proxies /api and /media to :8080
npm run package:theme   # themes/default/release/default-<version>.zip
```

---

## Project Structure

```
blog-cms/
├── backend/
│   └── src/main/java/de/patrick/schmidt/blogcms/
│       ├── auth/
│       ├── user/
│       ├── post/
│       ├── category/
│       ├── tag/
│       ├── media/
│       ├── common/
│       └── config/
├── frontend/             # Admin UI
│   └── src/
├── packages/
│   ├── theme-kit/        # blog-cms-theme-kit – SDK for themes and headless frontends (npm)
│   └── create-blog-cms-theme/  # npm create blog-cms-theme – new theme from the default theme
├── themes/
│   └── default/          # Default theme (website, Public API only)
├── docs/
│   ├── installation.md   # Installation guide
│   ├── deployment.md     # Operations reference
│   └── adr/              # Architecture Decision Records
└── CONTRIBUTING.md
```

The backend follows a **package-by-feature** architecture, not a layered architecture. Each module owns its controller, service, repository, and domain models.

---

## API Overview

```
Public API  →  /api/public/v1/...   (no auth required)
Admin API   →  /api/admin/v1/...    (JWT required)
Auth        →  /api/auth/...
```

Full API documentation is available via the Swagger UI at:

```
http://localhost:8080/swagger-ui.html
```

The raw OpenAPI 3.1 document is served at `/api-docs`. To call Admin API endpoints from the Swagger UI, log in via `POST /api/auth/login`, copy the `accessToken` and enter it under **Authorize**.

---

## Architecture Decisions

All significant design decisions are documented as Architecture Decision Records (ADRs) under [`docs/adr/`](docs/adr/).

| ADR | Topic |
|-----|-------|
| [ADR-001](docs/adr/ADR-001.md) | Project vision & scope |
| [ADR-002](docs/adr/ADR-002.md) | Identifiers & auditing |
| [ADR-003](docs/adr/ADR-003.md) | Domain model & post lifecycle |
| [ADR-004](docs/adr/ADR-004.md) | REST API contract |
| [ADR-005](docs/adr/ADR-005.md) | Authentication & authorization |
| [ADR-006](docs/adr/ADR-006.md) | Open core strategy |
| [ADR-007](docs/adr/ADR-007.md) | Content/presentation separation |
| [ADR-008](docs/adr/ADR-008.md) | Media storage strategy |
| [ADR-009](docs/adr/ADR-009.md) | System bootstrap & initial admin |
| [ADR-010](docs/adr/ADR-010.md) | Database schema & Flyway conventions |
| [ADR-011](docs/adr/ADR-011.md) | Slug generation & uniqueness |
| [ADR-012](docs/adr/ADR-012.md) | DTO & mapping strategy |
| [ADR-013](docs/adr/ADR-013.md) | Post status transitions & permissions |
| [ADR-014](docs/adr/ADR-014.md) | JWT details & refresh token persistence |
| [ADR-015](docs/adr/ADR-015.md) | Error & validation catalog |
| [ADR-016](docs/adr/ADR-016.md) | Configuration & Spring profiles |
| [ADR-017](docs/adr/ADR-017.md) | Package structure: package by feature |
| [ADR-018](docs/adr/ADR-018.md) | Internationalization (content, API & UI) |
| [ADR-019](docs/adr/ADR-019.md) | Rich-text editor with Markdown storage *(partly superseded by ADR-027)* |
| [ADR-020](docs/adr/ADR-020.md) | Pages (one-pagers), home page & menus |
| [ADR-021](docs/adr/ADR-021.md) | Media library: metadata, image sizes & picker |
| [ADR-022](docs/adr/ADR-022.md) | Site settings: title, tagline, logo & locales |
| [ADR-023](docs/adr/ADR-023.md) | Theme system: site modes, theme packages & hosting *(proposed)* |
| [ADR-024](docs/adr/ADR-024.md) | SEO: metadata, head injection, sitemap, feeds & redirects *(proposed)* |
| [ADR-025](docs/adr/ADR-025.md) | CI/CD, releases & updates *(proposed)* |
| [ADR-026](docs/adr/ADR-026.md) | Installation & first-run setup *(proposed)* |
| [ADR-027](docs/adr/ADR-027.md) | HTML content format & extended rich-text editor |
| [ADR-028](docs/adr/ADR-028.md) | Theme kit and theme generator on npm |

---

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

The short version:
- Branch: `feature/*` or `fix/*`
- Commits: [Conventional Commits](https://www.conventionalcommits.org/)
- Core must not depend on plugins or external modules
- No breaking changes to public APIs without prior discussion

---

## License

The core of this project is open source. See [LICENSE](LICENSE) for details.
