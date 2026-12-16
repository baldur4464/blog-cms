#!/bin/sh
# Laufzeit-Konfiguration des Admins (ADR-026 Kapitel 3), vom nginx-Entrypoint vor dem Start ausgeführt.
set -eu

target=/usr/share/nginx/html/admin/config.js

# JSON-String: Backslash und Anführungszeichen maskieren, Steuerzeichen entfernen
json() {
  printf '%s' "$1" | tr -d '\000-\037' | sed -e 's/\\/\\\\/g' -e 's/"/\\"/g'
}

if [ -z "${API_URL:-}" ]; then
  echo "blog-cms-admin: API_URL is empty, the admin calls the API on its own origin" >&2
fi

printf 'window.__BLOG_CMS_CONFIG__ = {"apiUrl":"%s","siteUrl":"%s"};\n' \
  "$(json "${API_URL:-}")" "$(json "${SITE_URL:-}")" > "$target"
