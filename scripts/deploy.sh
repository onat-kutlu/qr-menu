#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

read_env_value() {
  local key="$1"
  awk -F= -v key="$key" '$1 == key {sub(/^[^=]*=/, ""); gsub(/^"|"$/, ""); print; exit}' .env 2>/dev/null || true
}

export_env_for_backup() {
  export DB_NAME="${DB_NAME:-$(read_env_value DB_NAME)}"
  export DB_USER="${DB_USER:-$(read_env_value DB_USER)}"
  export DB_PASSWORD="${DB_PASSWORD:-$(read_env_value DB_PASSWORD)}"
  export DB_HOST="${DB_HOST:-$(read_env_value DB_HOST)}"
  export BACKUP_DIR="${BACKUP_DIR:-$(read_env_value BACKUP_DIR)}"
  export BACKUP_RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-$(read_env_value BACKUP_RETENTION_DAYS)}"
}

rollback_smoke() {
  local mode
  local base_url
  mode="${DEPLOY_MODE:-$(read_env_value DEPLOY_MODE)}"
  if [[ "$mode" == "tls" ]]; then
    base_url="https://${APP_DOMAIN:-$(read_env_value APP_DOMAIN)}"
  else
    base_url="${SMOKE_BASE_URL:-$(read_env_value SMOKE_BASE_URL)}"
    base_url="${base_url:-http://127.0.0.1:8081}"
  fi
  curl --fail --silent --show-error --connect-timeout 5 --max-time 15 \
    --retry 12 --retry-delay 5 --retry-all-errors \
    "${base_url%/}/health" | grep -q '^healthy$'
}

rollback_and_diagnose() {
  local line="$1"
  local status="$2"
  local previous_sha="${DEPLOY_PREVIOUS_SHA:-}"
  local target_sha
  target_sha="$(git rev-parse HEAD 2>/dev/null || true)"

  trap - ERR
  set +e
  echo "Deployment failed at line $line with status $status." >&2
  echo "Target revision: ${target_sha:-unknown}" >&2
  docker compose ps --all >&2
  docker compose logs --tail=200 --no-color >&2

  if [[ -n "$previous_sha" && "$previous_sha" != "$target_sha" ]]; then
    echo "Rolling back to $previous_sha..." >&2
    if git cat-file -e "$previous_sha^{commit}" &&
      git reset --hard "$previous_sha" &&
      docker compose config --quiet &&
      docker compose up -d --build &&
      rollback_smoke; then
      echo "Rollback to $previous_sha completed and passed smoke checks." >&2
    else
      echo "Automatic rollback failed; database backup and manual recovery are required." >&2
      docker compose ps --all >&2
      docker compose logs --tail=200 --no-color >&2
    fi
  else
    echo "No distinct previous revision was provided; no code rollback attempted." >&2
  fi
  exit "$status"
}

trap 'rollback_and_diagnose "$LINENO" "$?"' ERR

test -f .env
bash scripts/preflight.sh
docker compose config --quiet

export_env_for_backup
docker compose up -d postgres redis
bash scripts/backup-db.sh

docker compose up -d --build
docker compose ps --all
bash scripts/deploy-smoke.sh

trap - ERR
echo "Deployment and post-deploy smoke checks completed at $(git rev-parse HEAD)."
