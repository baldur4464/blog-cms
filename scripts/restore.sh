#!/bin/sh
# blog-cms restore (ADR-025 chapter 9). Run it in the installation directory:
#
#   ./restore.sh backups/2026-12-16T10-00-00Z
#   ./restore.sh --yes backups/2026-12-16T10-00-00Z     # without asking (scripts)
#
# Replaces the database and the media/theme files with the backup. The app is stopped while
# restoring and started again afterwards. Everything written since the backup is lost.
#
# Migrations only go forward: restore a backup with the same blog-cms version it was taken
# with (version.txt), or an older one. Set BLOGCMS_VERSION in .env accordingly first.
#
# Environment (all optional): BLOGCMS_DIR, COMPOSE_FILE (see backup.sh)
set -eu

die() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }
info() { printf '%s\n' "$*"; }

yes=""
source_dir=""
for arg in "$@"; do
  case "$arg" in
    -y | --yes) yes=1 ;;
    -h | --help) sed -n '2,13p' "$0"; exit 0 ;;
    -*) die "unknown option: $arg" ;;
    *) [ -z "$source_dir" ] || die "only one backup directory, please"; source_dir="$arg" ;;
  esac
done
[ -n "$source_dir" ] || die "usage: ./restore.sh [--yes] backups/<date>"

# Backup directory relative to where the command was started
case "$source_dir" in
  /*) ;;
  *) source_dir="$(pwd)/$source_dir" ;;
esac
[ -s "$source_dir/db.dump" ] || die "no db.dump in $source_dir"
[ -s "$source_dir/storage.tar.gz" ] || die "no storage.tar.gz in $source_dir"
gzip -t "$source_dir/storage.tar.gz" || die "broken storage archive in $source_dir"

# ── Installation directory (as in backup.sh) ─────────────────────────────────

has_compose() {
  if [ -n "${COMPOSE_FILE:-}" ]; then
    first="${COMPOSE_FILE%%:*}"
    case "$first" in
      /*) [ -f "$first" ] ;;
      *) [ -f "$1/$first" ] ;;
    esac
  else
    [ -f "$1/docker-compose.yml" ] || [ -f "$1/compose.yaml" ]
  fi
}
script_dir="$(cd "$(dirname "$0")" && pwd)"
if [ -n "${BLOGCMS_DIR:-}" ]; then
  cd "$BLOGCMS_DIR"
elif has_compose "$script_dir"; then
  cd "$script_dir"
fi
has_compose . || die "no compose file in $(pwd); run this in the installation directory or set BLOGCMS_DIR"
docker compose version >/dev/null 2>&1 || die "the Docker Compose plugin is missing"

# ── Versions ─────────────────────────────────────────────────────────────────

backup_version="$(sed -n 's/^version=//p' "$source_dir/version.txt" 2>/dev/null || true)"
image="$(docker compose config --images 2>/dev/null | grep -i 'blog-cms' | head -n 1 || true)"
docker image inspect "$image" >/dev/null 2>&1 || docker compose pull -q app >/dev/null 2>&1 || true
current_version="$(docker image inspect -f '{{index .Config.Labels "org.opencontainers.image.version"}}' "$image" 2>/dev/null || true)"

info "Backup:   $source_dir"
info "          blog-cms ${backup_version:-unknown}"
info "Install:  $(pwd)"
info "          blog-cms ${current_version:-unknown} ($image)"
if [ -n "$backup_version" ] && [ -n "$current_version" ] && [ "$backup_version" != "$current_version" ]; then
  # Only the release part counts (0.1.2+edge.abc → 0.1.2): newer backup = migrations the image does not know
  newer="$(printf '%s\n%s\n' "${backup_version%%+*}" "${current_version%%+*}" | sort -t. -k1,1n -k2,2n -k3,3n | tail -n 1)"
  if [ "$newer" = "${backup_version%%+*}" ] && [ "${backup_version%%+*}" != "${current_version%%+*}" ]; then
    info ""
    info "WARNING: the backup is from a newer blog-cms than the installed image. The app will not"
    info "start with its database. Set BLOGCMS_VERSION=${backup_version%%+*} in .env first."
  else
    info "Note: the backup is from an older version; the app migrates it on start."
  fi
fi

info ""
info "This replaces the database and all media and themes with the backup."
if [ -z "$yes" ]; then
  # /dev/tty can exist without a controlling terminal, so test by opening it
  (: </dev/tty) 2>/dev/null || die "no terminal to confirm; use --yes"
  printf 'Type "restore" to continue: ' >/dev/tty
  IFS= read -r answer </dev/tty || answer=""
  [ "$answer" = "restore" ] || die "cancelled, nothing changed"
fi

# ── Restore ──────────────────────────────────────────────────────────────────

info "==> Stopping the app"
docker compose stop app >/dev/null

info "==> Database"
docker compose up -d --wait db >/dev/null
# Fresh database with the same name and owner, then the dump (user/db from the db container)
docker compose exec -T db sh -c '
  set -e
  dropdb -U "$POSTGRES_USER" --if-exists --force "$POSTGRES_DB"
  createdb -U "$POSTGRES_USER" -O "$POSTGRES_USER" "$POSTGRES_DB"'
docker compose exec -T db sh -c \
  'exec pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --no-owner --role="$POSTGRES_USER" --exit-on-error' \
  <"$source_dir/db.dump"

info "==> Media and themes"
docker compose run --rm --no-deps -T --entrypoint sh app -c \
  'set -e; find /app/storage -mindepth 1 -delete; tar -xzf - -C /app/storage' \
  <"$source_dir/storage.tar.gz"

info "==> Starting blog-cms"
docker compose up -d --wait app

info ""
info "Restored from $source_dir."
