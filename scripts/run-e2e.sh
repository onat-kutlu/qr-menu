#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

run_playwright() {
  cd "$ROOT_DIR/frontend"
  E2E_BASE_URL="$1" npx playwright test
}

if [[ -n "${E2E_BASE_URL:-}" ]]; then
  run_playwright "$E2E_BASE_URL"
  exit 0
fi

if ! command -v docker >/dev/null 2>&1; then
  echo "E2E SKIPPED (not passed): Docker CLI is not installed."
  exit 0
fi
if ! docker info >/dev/null 2>&1; then
  echo "E2E SKIPPED (not passed): Docker daemon is unavailable."
  echo "Start Docker, then rerun 'npm run test:e2e' from frontend."
  exit 0
fi

COMPOSE=(docker compose -f docker-compose.e2e.yml)
cleanup() {
  if [[ "${E2E_KEEP_STACK:-0}" != "1" ]]; then
    "${COMPOSE[@]}" down -v --remove-orphans >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

"${COMPOSE[@]}" down -v --remove-orphans >/dev/null 2>&1 || true
"${COMPOSE[@]}" up -d --build --wait
"${COMPOSE[@]}" exec -T postgres \
  psql -v ON_ERROR_STOP=1 -U qrmenu_e2e -d qrmenu_e2e < scripts/seed-local-users.sql

cd frontend
npx playwright install chromium
E2E_BASE_URL=http://127.0.0.1:18081 npx playwright test
