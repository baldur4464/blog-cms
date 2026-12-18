#!/bin/sh
# blog-cms backup (ADR-025 chapter 9). Run it in the installation directory:
#
#   ./backup.sh                  # writes backups/<date>/
#   BACKUP_KEEP=14 ./backup.sh   # also deletes all but the 14 newest backups (for cron)
#
# Contents of backups/<date>/:
#   db.dump         pg_dump -Fc of the database (custom format, for pg_restore)
#   storage.tar.gz  media and installed themes (volume media_storage)
#   version.txt     blog-cms version and image the backup was taken with
#
# The backup contains password hashes: the directory is only readable by its owner.
# .env (secrets) is not part of it; keep a copy of it in a safe place.
#
# Environment (all optional):
#   BLOGCMS_DIR   installation directory (default: directory of this script if it holds a
#                 compose file, otherwise the current directory)
#   BACKUP_DIR    target directory (default: backups in the installation directory)
#   BACKUP_KEEP   keep only the newest N backups (default: keep all)
#   COMPOSE_FILE  compose file, e.g. docker-compose.prod.yml in a repository checkout
set -eu

die() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }
info() { printf '%s\n' "$*"; }

# ── Installation directory ───────────────────────────────────────────────────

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

BACKUP_ROOT="${BACKUP_DIR:-backups}"
case "${BACKUP_KEEP:-0}" in
  *[!0-9]*) die "BACKUP_KEEP must be a number" ;;
esac

stamp="$(date -u +%Y-%m-%dT%H-%M-%SZ)"
target="$BACKUP_ROOT/$stamp"
[ ! -e "$target" ] || die "$target already exists"
umask 077
mkdir -p "$target"

cleanup_failed() {
  rm -rf "$target"
  die "backup failed, nothing was kept. See the messages above."
}
trap cleanup_failed EXIT

# ── Database ─────────────────────────────────────────────────────────────────

info "==> Database"
docker compose up -d --wait db >/dev/null
# User and database come from the db container itself (POSTGRES_USER, POSTGRES_DB)
docker compose exec -T db sh -c 'exec pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' >"$target/db.dump"
[ -s "$target/db.dump" ] || die "empty database dump"

# ── Media and themes ─────────────────────────────────────────────────────────

info "==> Media and themes"
# Short-lived container from the app image with the same volume; works whether the app runs or not
docker compose run --rm --no-deps -T --entrypoint tar app -czf - -C /app/storage . >"$target/storage.tar.gz"
gzip -t "$target/storage.tar.gz" || die "broken storage archive"

# ── Version ──────────────────────────────────────────────────────────────────

image="$(docker compose config --images 2>/dev/null | grep -i 'blog-cms' | head -n 1 || true)"
version="$(docker image inspect -f '{{index .Config.Labels "org.opencontainers.image.version"}}' "$image" 2>/dev/null || true)"
{
  printf 'version=%s\n' "${version:-unknown}"
  printf 'image=%s\n' "${image:-unknown}"
  printf 'created=%s\n' "$stamp"
} >"$target/version.txt"

trap - EXIT

# ── Retention ────────────────────────────────────────────────────────────────

keep="${BACKUP_KEEP:-0}"
if [ "$keep" -gt 0 ]; then
  # Directory names are UTC timestamps: the glob is sorted by name, that is oldest first
  set -- "$BACKUP_ROOT"/[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]T[0-9][0-9]-[0-9][0-9]-[0-9][0-9]Z
  if [ -d "$1" ]; then
    remove=$(($# - keep))
    while [ "$remove" -gt 0 ]; do
      rm -rf "$1"
      info "Deleted old backup ${1##*/}"
      shift
      remove=$((remove - 1))
    done
  fi
fi

info ""
info "Backup written to $(cd "$target" && pwd) (version ${version:-unknown})"
du -sh "$target" 2>/dev/null | cut -f1 | sed 's/^/Size: /' || true
info "Restore with: ./restore.sh $target"
