FROM --platform=$BUILDPLATFORM node:22-alpine AS builder
WORKDIR /app

ARG VITE_API_URL=""
ENV VITE_API_URL=$VITE_API_URL

COPY frontend/package*.json ./
RUN npm ci

COPY frontend/ .
RUN npm run build

FROM nginx:1.27-alpine
# Admin unter /admin (vite base), die Website liefert das Backend (ADR-023)
COPY --from=builder /app/dist /usr/share/nginx/html/admin
COPY docker/nginx/default.conf /etc/nginx/conf.d/default.conf

EXPOSE 80
