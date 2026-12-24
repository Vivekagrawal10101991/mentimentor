#!/usr/bin/env bash
# Releases the current main branch on the production server, with a database
# backup first and an automatic return to the previous version if it is unhealthy.
#
# Started by the "Deploy to production" GitHub workflow through a locked SSH key
# (see setup-deploy-access.sh). GitHub shows its output publicly, so details go
# to the private log on the server instead.
set -Eeuo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
STATE_DIR="${DEPLOY_STATE_DIR:-$HOME/mentimentor-deploy}"
LOG="$STATE_DIR/deploy.log"
APP_SERVICES=(backend frontend)
declare -A OLD_IMAGE IMAGE_NAME

say() { echo "$*" >&3 || true; echo "[$(date -u +%FT%TZ)] $*"; }
fail() { say "FAILED: $*"; say "Details are in $LOG on the server."; exit 1; }

site_is_healthy() {
    local path
    for path in /healthz /; do
        curl -fsS --max-time 10 --retry 5 --retry-delay 3 --retry-all-errors \
            --resolve mentimentor.com:443:127.0.0.1 -o /dev/null "https://mentimentor.com$path" || return 1
    done
}

start_site() {
    docker compose up -d --no-build --wait --wait-timeout 300 "${APP_SERVICES[@]}" || return 1
    # nginx caches container addresses and mounts its config as a single file, so always recreate it.
    docker compose up -d --no-build --force-recreate --no-deps nginx || return 1
    site_is_healthy
}

roll_back() {
    say "The new version did not work. Returning to the previous version."
    local service
    for service in "${APP_SERVICES[@]}"; do
        docker tag "${OLD_IMAGE[$service]}" "${IMAGE_NAME[$service]}" || return 1
    done
    git reset --hard "$1" || return 1
    start_site
}

main() {
    # Private folder rather than a strict umask, which would also hide the released website files from nginx.
    mkdir -p "$STATE_DIR/backups"
    chmod 700 "$STATE_DIR"
    exec 3>&1 >>"$LOG" 2>&1 </dev/null
    # Finish the release even if GitHub disconnects halfway.
    trap '' HUP PIPE
    trap 'say "FAILED: unexpected error. Details are in $LOG on the server."' ERR

    exec 9>"$STATE_DIR/lock"
    flock -n 9 || fail "another release is already running."
    cd "$APP_DIR"

    # The SSH key is locked to this script; the only input is the commit to release.
    local wanted="${1:-${SSH_ORIGINAL_COMMAND:-}}"
    [[ "$wanted" =~ ^[0-9a-f]{40}$ ]] || fail "expected a full commit id."

    [[ "$(git rev-parse --abbrev-ref HEAD)" == main ]] || fail "the server is not on the main branch."
    [[ -z "$(git status --porcelain --untracked-files=no)" ]] || fail "files were edited directly on the server."
    git fetch origin main
    [[ "$(git rev-parse FETCH_HEAD)" == "$wanted" ]] || fail "that commit is not the latest main."
    local previous service container
    previous="$(git rev-parse HEAD)"
    git merge-base --is-ancestor "$previous" "$wanted" || fail "the server has commits that are not in main."

    for service in "${APP_SERVICES[@]}"; do
        container="$(docker compose ps -q "$service")"
        [[ -n "$container" ]] || fail "$service is not running."
        OLD_IMAGE[$service]="$(docker inspect -f '{{.Image}}' "$container")"
        IMAGE_NAME[$service]="$(docker inspect -f '{{.Config.Image}}' "$container")"
        # Keeps the old image from being pruned while the new one is built.
        docker tag "${OLD_IMAGE[$service]}" "mentimentor-previous:$service"
    done

    say "Backing up the database..."
    local backup
    backup="$STATE_DIR/backups/$(date -u +%Y%m%dT%H%M%SZ)-${previous:0:7}.sql.gz"
    # shellcheck disable=SC2016 # expanded inside the container
    docker compose exec -T postgres sh -c 'exec pg_dump -U "$POSTGRES_USER" "$POSTGRES_DB"' | gzip >"$backup.part" \
        || fail "database backup failed; nothing was changed."
    # No grep -q: closing the pipe early would make gunzip, and so the check, fail.
    gunzip -c "$backup.part" | tail -n 20 | grep 'PostgreSQL database dump complete' \
        || fail "database backup is incomplete; nothing was changed."
    mv "$backup.part" "$backup"

    say "Building version ${wanted:0:7}..."
    git merge --ff-only "$wanted"
    if ! docker compose build "${APP_SERVICES[@]}"; then
        git reset --hard "$previous"
        for service in "${APP_SERVICES[@]}"; do
            docker tag "${OLD_IMAGE[$service]}" "${IMAGE_NAME[$service]}"
        done
        fail "the build failed; the site is still on the previous version."
    fi

    say "Starting the new version..."
    if ! start_site; then
        docker compose logs --tail 200 backend frontend nginx || true
        if roll_back "$previous"; then
            fail "the site is back on the previous version."
        fi
        fail "THE SITE MAY BE DOWN: returning to the previous version also failed."
    fi

    # Keep the ten newest backups.
    find "$STATE_DIR/backups" -name '*.sql.gz' -printf '%f\n' | sort -r | tail -n +11 \
        | while read -r old; do rm -f -- "$STATE_DIR/backups/$old"; done
    say "Released ${wanted:0:7}. The site is healthy."
}

# Read the whole file before running, because the release replaces it.
main "$@"; exit
