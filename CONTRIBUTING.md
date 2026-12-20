# Contributing to the Blog CMS

First of all, thank you for your interest in contributing to this project.

This project aims to build a modern, extensible, open-source blog CMS using Java (Spring Boot), React, and PostgreSQL. The goal is to keep the core simple, stable, and highly extensible through clean architecture and well-defined extension points.

---

## Project Principles

Before contributing, please understand the core principles of this project:

- **Core is minimal** – only essential CMS functionality lives in the core
- **Extensibility first** – features should be designed with future plugins and extensions in mind
- **Clear boundaries** – core must not depend on plugins or external modules
- **API-first design** – all functionality is exposed via stable REST APIs
- **Semantic HTML content** – content is stored as HTML with a fixed vocabulary ([ADR-027](docs/adr/ADR-027.md))
- **UUID-based IDs** – all entities use UUIDs
- **Auditing enabled** – all core entities track creation and update timestamps

---

## Architecture Overview

The project follows a **modular monolith** approach:

```
backend/
├── auth
├── user
├── post
├── category
├── tag
├── media
├── extension
├── common
└── config
```

Each module contains its own:

- controller
- service
- repository
- domain models

> This is a **package-by-feature** architecture, not a layered architecture.

---

## Branching Strategy

| Branch | Purpose |
|--------|---------|
| `develop` | Integration branch; target of all feature and fix PRs |
| `main` | Releases only; updated by a PR from `develop` ([ADR-025](docs/adr/ADR-025.md)) |
| `feature/*` | New features, branched from `develop` |
| `fix/*` | Bug fixes, branched from `develop` |
| `hotfix/*` | Urgent fixes for a release, branched from `main`, merged back into `develop` |

**Examples:**

```
feature/post-editor
fix/slug-generation
hotfix/login-redirect
```

PRs into `develop` and `main` need a green CI run (`.github/workflows/ci.yml`).
Versions and changelog are generated from the commit messages, so keep to the
commit convention below.

---

## Commit Convention

We use [Conventional Commits](https://www.conventionalcommits.org/):

```
feat: add post creation endpoint
fix: resolve slug uniqueness issue
refactor: simplify post service logic
docs: update API documentation
chore: update dependencies
```

---

## Releases

Versions follow SemVer and are derived from the commit messages by
[release-please](https://github.com/googleapis/release-please) ([ADR-025](docs/adr/ADR-025.md)):

1. Open a PR `develop` → `main` and merge it once CI is green.
2. release-please opens or updates the release PR (`chore: release X.Y.Z`) with
   the new version and `CHANGELOG.md`.
3. Review the changelog, add upgrade notes if needed, merge the release PR.
4. The tag `vX.Y.Z` and the GitHub release are created automatically.
5. Merge `main` back into `develop`, so both carry the new version.

Merge methods:

| Pull request | Method | Why |
|---|---|---|
| feature/fix → `develop` | **Squash** | the PR title becomes the single changelog entry |
| `develop` → `main`, release PR, `main` → `develop` | **Merge commit** | keeps the conventional commits visible to release-please and the branches in sync |

`main` only allows merge commits (repository ruleset). A squash merge of `develop` → `main`
would hide all commits behind the PR title, and release-please would find nothing to release.

`feat:` raises the minor version, `fix:` the patch version; while the version
is `0.x`, breaking changes (`feat!:`) raise the minor version.

---

## Getting Started

### Backend

**Requirements:**
- Java 21+ (Maven comes with the wrapper `./mvnw`)
- PostgreSQL (e.g. `docker compose up -d db`)
- Docker for the integration tests (Testcontainers starts its own PostgreSQL)

**Run locally:**

```bash
./mvnw spring-boot:run
```

### Frontend

**Requirements:**
- Node.js 22

**Run locally:**

```bash
npm install
npm run dev
```

---

## Testing Guidelines

- Write unit tests for service layer logic
- Use integration tests for API endpoints; they run against PostgreSQL via
  Testcontainers (`TestcontainersConfiguration`), never against your local database
- Avoid testing framework internals
- Prefer meaningful tests over high coverage

---

## Code Style Guidelines

### Java (Backend)

- Use clear, domain-driven naming
- Keep services focused and small
- Avoid business logic in controllers
- Prefer constructor injection

**Example:**

```java
@RestController
@RequiredArgsConstructor
public class PostController {
}
```

### React (Frontend)

- Use functional components only
- Prefer hooks over class components
- Keep components small and reusable
- Use TypeScript strictly

---

## Extension Philosophy

This project is designed to be **extended, not modified**.

- Core functionality should remain stable
- New features should ideally be implemented via:
  - Events
  - Service interfaces
  - Extension points (future plugin system)

> Do not modify core logic if it can be extended cleanly.

---

## What NOT to Do

- Do not introduce breaking changes to public APIs without discussion
- Do not couple features across modules
- Do not add UI-specific logic into backend core
- Do not bypass the service layer
- Do not introduce tight coupling between modules

---

## Reporting Issues

When opening an issue, please include:

- Steps to reproduce
- Expected behavior
- Actual behavior
- Environment details (if relevant)

---

## Pull Request Process

1. Create a feature branch
2. Implement changes
3. Add tests if applicable
4. Ensure code compiles and passes tests locally:
   `./mvnw verify` (backend), `npm run lint && npm run build` (admin),
   `npm run lint:themes && npm run typecheck:kit` (themes)
5. Submit a pull request against `develop`; CI must be green
6. Describe **what** and **why**, not just how

---

## Philosophy

This project is not just a CMS.

It is an attempt to build a clean, extensible, developer-friendly content platform that can evolve into a full ecosystem over time.

Keep contributions:

- clean
- minimal
- extensible
- consistent with architecture

---

*Thank you for contributing.*
