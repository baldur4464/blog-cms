# Image ghcr.io/<owner>/blog-cms-admin: nur der Admin (nginx), um ihn getrennt vom Backend
# zu hosten (ADR-026 Kapitel 3). Im Normalfall liefert das Image blog-cms den Admin selbst aus.
#
#   API_URL   Origin der API, z. B. https://cms.example.com (im Backend CORS_ALLOWED_ORIGINS setzen)
#   SITE_URL  Adresse der Website für „Website ansehen“, z. B. https://example.com/

FROM --platform=$BUILDPLATFORM node:22-alpine AS builder
WORKDIR /app

COPY frontend/package*.json ./
RUN npm ci --no-audit --no-fund

COPY frontend/ .
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=builder /app/dist /usr/share/nginx/html/admin
COPY docker/nginx/admin.conf /etc/nginx/conf.d/default.conf
# Schreibt /admin/config.js aus API_URL und SITE_URL beim Start
COPY --chmod=755 docker/nginx/40-blog-cms-config.sh /docker-entrypoint.d/40-blog-cms-config.sh

ENV API_URL="" \
    SITE_URL=""

EXPOSE 80
