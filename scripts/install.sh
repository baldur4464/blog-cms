#!/bin/sh
# blog-cms installer (ADR-026 chapter 5). Release asset, always matches its release:
#
#   curl -fsSL https://github.com/baldur4464/blog-cms/releases/latest/download/install.sh -o install.sh
#   sh install.sh
#
# Creates ./blog-cms with docker-compose.yml, .env (random secrets), backup.sh and
# restore.sh, starts the containers and prints the link to the setup wizard.
#
# Non-interactive (all optional, prompts are skipped for the ones that are set):
#   BLOGCMS_DOMAIN    domain for HTTPS (example.com) or address of the site (http://192.168.1.10)
#   BLOGCMS_HTTPS     yes = HTTPS via Caddy with a certificate for BLOGCMS_DOMAIN, no = plain port
#   BLOGCMS_PORT      port without HTTPS (default 80)
#   BLOGCMS_DIR       installation directory (default ./blog-cms)
#   BLOGCMS_VERSION   image tag (default: minor version of this release, e.g. 0.1)
#   BLOGCMS_SOURCE    where to get docker-compose.yml, env.example, backup.sh and restore.sh:
#                     URL or local directory
#                     (default: the assets of this release)
set -eu

RELEASE="0.0.0" # x-release-please-version
REPO="baldur4464/blog-cms"

# ── Output ───────────────────────────────────────────────────────────────────

info() { printf '%s\n' "$*"; }
step() { printf '\n==> %s\n' "$*"; }
warn() { printf 'WARNING: %s\n' "$*" >&2; }
die() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

# ── Input ────────────────────────────────────────────────────────────────────

# Prompts read from the terminal, also when the script itself comes from a pipe.
TTY=""
if [ -r /dev/tty ] && (: </dev/tty) 2>/dev/null; then
  TTY=/dev/tty
fi

# ask VAR "Question" "default": keeps VAR if already set, otherwise asks (or fails without a terminal)
ask() {
  eval "current=\${$1:-}"
  if [ -n "$current" ]; then
    return
  fi
  if [ -z "$TTY" ]; then
    if [ -n "$3" ]; then
      eval "$1=\$3"
      return
    fi
    die "no terminal to ask '$2'; set $1 (see the top of this script)"
  fi
  if [ -n "$3" ]; then
    printf '%s [%s]: ' "$2" "$3" >"$TTY"
  else
    printf '%s: ' "$2" >"$TTY"
  fi
  IFS= read -r answer <"$TTY" || answer=""
  [ -n "$answer" ] || answer="$3"
  eval "$1=\$answer"
}

is_yes() {
  case "$1" in
    y | Y | yes | YES | Yes | j | J | ja | Ja | true | 1) return 0 ;;
    *) return 1 ;;
  esac
}

# 64 random letters and digits
random() {
  LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c "${1:-64}"
}

fetch() { # fetch SOURCE-FILE TARGET
  case "$SOURCE" in
    http://* | https://*)
      if command -v curl >/dev/null 2>&1; then
        curl -fsSL "$SOURCE/$1" -o "$2"
      elif command -v wget >/dev/null 2>&1; then
        wget -q "$SOURCE/$1" -O "$2"
      else
        die "curl or wget is required"
      fi
      ;;
    *) cp "$SOURCE/$1" "$2" ;;
  esac
}

# set_env KEY VALUE: replaces KEY=… in .env (values are checked: no spaces, quotes or backslashes)
set_env() {
  awk -v key="$1" -v value="$2" '
    BEGIN { done = 0 }
    index($0, key "=") == 1 { print key "=" value; done = 1; next }
    { print }
    END { if (!done) print key "=" value }
  ' .env >.env.tmp
  cat .env.tmp >.env
  rm -f .env.tmp
}

# ── 1. Docker ────────────────────────────────────────────────────────────────

step "Checking Docker"
command -v docker >/dev/null 2>&1 || die "Docker is not installed: https://docs.docker.com/engine/install/"
docker compose version >/dev/null 2>&1 || die "the Docker Compose plugin is missing (docker compose): https://docs.docker.com/compose/install/linux/"
docker info >/dev/null 2>&1 || die "cannot reach the Docker daemon. Is it running? Without root: run with sudo or add your user to the docker group."
info "$(docker compose version)"

# ── 2. Directory ─────────────────────────────────────────────────────────────

DIR="${BLOGCMS_DIR:-./blog-cms}"
if [ -e "$DIR/.env" ]; then
  die "$DIR/.env already exists. This script only installs; to update see docs/deployment.md."
fi

if [ -n "${BLOGCMS_SOURCE:-}" ]; then
  SOURCE="${BLOGCMS_SOURCE%/}"
elif [ "$RELEASE" = "0.0.0" ]; then
  die "this install.sh is not from a release. Use the one from https://github.com/$REPO/releases or set BLOGCMS_SOURCE and BLOGCMS_VERSION."
else
  SOURCE="https://github.com/$REPO/releases/download/v$RELEASE"
fi
case "$SOURCE" in
  http://* | https://*) ;;
  *) SOURCE="$(cd "$SOURCE" && pwd)" ;;
esac

# Image tag: minor version, so docker compose pull brings bug fixes (ADR-025)
VERSION="${BLOGCMS_VERSION:-$(printf '%s' "$RELEASE" | cut -d. -f1,2)}"

# ── 3. Questions ─────────────────────────────────────────────────────────────

step "Configuration"
ask BLOGCMS_DOMAIN "Domain of the website (example.com) or its address without HTTPS (http://192.168.1.10)" ""
ADDRESS="$BLOGCMS_DOMAIN"
case "$ADDRESS" in
  *[[:space:]\"\'\\\`\$\|]*) die "invalid address: $ADDRESS" ;;
esac

case "$ADDRESS" in
  http://* | https://* | localhost*) DEFAULT_HTTPS="no" ;;
  *[!0-9.:]*) DEFAULT_HTTPS="yes" ;; # contains letters: a domain
  *) DEFAULT_HTTPS="no" ;;           # IP address
esac
ask BLOGCMS_HTTPS "HTTPS with an automatic certificate (Caddy, needs ports 80 and 443)? yes/no" "$DEFAULT_HTTPS"

PROFILES=""
if is_yes "$BLOGCMS_HTTPS"; then
  DOMAIN="${ADDRESS#http://}"
  DOMAIN="${DOMAIN#https://}"
  DOMAIN="${DOMAIN%%/*}"
  case "$DOMAIN" in
    "" | *[!A-Za-z0-9.-]*) die "HTTPS needs a domain name like example.com, got: $ADDRESS" ;;
  esac
  PORT="127.0.0.1:8080"
  PUBLIC_URL="https://$DOMAIN"
  COOKIE_SECURE="true"
  PROFILES="https"
else
  DOMAIN=""
  ask BLOGCMS_PORT "Port" "80"
  PORT="$BLOGCMS_PORT"
  case "$PORT" in
    "" | *[!0-9.:]*) die "invalid port: $PORT" ;;
  esac
  case "$ADDRESS" in
    http://* | https://*) PUBLIC_URL="${ADDRESS%/}" ;;
    *) PUBLIC_URL="http://${ADDRESS%/}" ;;
  esac
  # Plain port other than 80: part of the address, unless the address has its own port
  host_part="${PUBLIC_URL#*://}"
  case "$PUBLIC_URL:$PORT" in
    http://*:80 | https://*) ;;
    *)
      case "$host_part" in
        *:*) ;;
        *) case "$PORT" in *[!0-9]*) ;; *) PUBLIC_URL="$PUBLIC_URL:$PORT" ;; esac ;;
      esac
      ;;
  esac
  case "$PUBLIC_URL" in
    https://*) COOKIE_SECURE="true" ;; # own reverse proxy with TLS in front
    *)
      COOKIE_SECURE="false"
      warn "without HTTPS, passwords and sessions travel unencrypted. Use this only locally or for testing."
      ;;
  esac
fi

info ""
info "  Directory:  $DIR"
info "  Website:    $PUBLIC_URL"
info "  HTTPS:      $(if [ -n "$PROFILES" ]; then echo "Caddy, certificate for $DOMAIN"; else echo "no"; fi)"
info "  Image:      ghcr.io/$REPO:$VERSION"

# ── 4. Files ─────────────────────────────────────────────────────────────────

step "Downloading files"
mkdir -p "$DIR"
cd "$DIR"
fetch docker-compose.yml docker-compose.yml
fetch backup.sh backup.sh
fetch restore.sh restore.sh
chmod +x backup.sh restore.sh
umask 077
# Release asset without the leading dot: GitHub renames such assets
fetch env.example .env
chmod 600 .env
fetch env.example .env.example
umask 022

# ── 5. Secrets and settings ──────────────────────────────────────────────────

step "Writing .env (random secrets, permissions 600)"
SETUP_TOKEN="$(random 32)"
set_env BLOGCMS_VERSION "$VERSION"
set_env DB_PASSWORD "$(random 40)"
set_env JWT_SECRET "$(random 64)"
set_env SITE_PUBLIC_URL "$PUBLIC_URL"
set_env PORT "$PORT"
set_env DOMAIN "$DOMAIN"
set_env COOKIE_SECURE "$COOKIE_SECURE"
set_env SETUP_TOKEN "$SETUP_TOKEN"
# Compose reads the profiles from .env: later "docker compose up -d" includes Caddy
set_env COMPOSE_PROFILES "$PROFILES"

# ── 6. Start ─────────────────────────────────────────────────────────────────

step "Starting blog-cms (the first start downloads the images)"
docker compose up -d

info "Waiting for the app to become healthy ..."
app="$(docker compose ps -q app)"
status=""
i=0
while [ "$i" -lt 60 ]; do
  status="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$app" 2>/dev/null || true)"
  [ "$status" = "healthy" ] && break
  [ "$status" = "exited" ] && break
  i=$((i + 1))
  sleep 3
done
if [ "$status" != "healthy" ]; then
  docker compose logs --tail 40 app >&2 || true
  die "the app did not start (status: ${status:-unknown}). See the log above; directory: $(pwd)"
fi

# ── 7. Done ──────────────────────────────────────────────────────────────────

step "blog-cms is running"
info ""
info "  Open the setup wizard to create your admin account:"
info ""
info "    $PUBLIC_URL/admin/setup?token=$SETUP_TOKEN"
info ""
if [ -n "$PROFILES" ]; then
  info "  The certificate is requested on the first visit; DNS for $DOMAIN must point to this server."
fi
info "  Configuration: $(pwd)/.env"
info "  Commands (in $(pwd)):"
info "    docker compose ps | docker compose logs app"
info "    Update:  ./backup.sh && docker compose pull && docker compose up -d"
