#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

read_env_value() {
  local key="$1"
  awk -F= -v key="$key" '$1 == key {sub(/^[^=]*=/, ""); gsub(/^"|"$/, ""); print; exit}' .env 2>/dev/null || true
}

env_value() {
  local key="$1"
  local value="${!key-}"
  [[ -n "$value" ]] && printf '%s' "$value" || read_env_value "$key"
}

PROFILE="$(env_value SPRING_PROFILE)"
MODE="$(env_value DEPLOY_MODE)"
if [[ "$MODE" == "tls" ]]; then
  BASE_URL="https://$(env_value APP_DOMAIN)"
else
  BASE_URL="$(env_value SMOKE_BASE_URL)"
  BASE_URL="${BASE_URL:-http://127.0.0.1:8081}"
fi
BASE_URL="${BASE_URL%/}"

wait_for_nginx_health() {
  local container_id
  local status
  local attempt

  container_id="$(docker compose ps -q nginx)"
  [[ -n "$container_id" ]] || {
    echo "Nginx container is not present; smoke test cannot continue." >&2
    exit 1
  }

  for attempt in $(seq 1 60); do
    status="$(
      docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' \
        "$container_id"
    )"
    case "$status" in
      healthy)
        return 0
        ;;
      unhealthy|exited|dead)
        echo "Nginx did not become healthy (status: $status)." >&2
        docker compose logs --tail=120 --no-color nginx >&2
        exit 1
        ;;
    esac
    sleep 2
  done

  echo "Timed out waiting for Nginx to become healthy." >&2
  docker compose logs --tail=120 --no-color nginx >&2
  exit 1
}

wait_for_nginx_health

curl_options=(--fail --silent --show-error --connect-timeout 5 --max-time 15 --retry 12 --retry-delay 5 --retry-all-errors)

curl "${curl_options[@]}" "$BASE_URL/health" | grep -q '^healthy$' ||
  { echo "Nginx health smoke test failed." >&2; exit 1; }
curl "${curl_options[@]}" --output /dev/null "$BASE_URL/" ||
  { echo "Frontend smoke test failed." >&2; exit 1; }

if [[ "$PROFILE" == "prod" || "$PROFILE" == "preprod" ]]; then
  redirect_output="$(
    curl --silent --show-error --connect-timeout 5 --max-time 15 \
      --dump-header - --output /dev/null --write-out '%{http_code}' \
      "http://$(env_value APP_DOMAIN)/"
  )"
  redirect_code="${redirect_output##*$'\n'}"
  [[ "$redirect_code" == "301" || "$redirect_code" == "308" ]] ||
    { echo "HTTP-to-HTTPS redirect smoke test failed (status $redirect_code)." >&2; exit 1; }
  grep -qi '^location: https://' <<<"$redirect_output" ||
    { echo "HTTPS redirect Location header is missing." >&2; exit 1; }

  curl --silent --show-error --connect-timeout 5 --max-time 15 \
    --dump-header - --output /dev/null "$BASE_URL/health" |
    grep -qi '^strict-transport-security: max-age=31536000' ||
    { echo "HSTS header smoke test failed." >&2; exit 1; }
fi

echo "Post-deploy smoke checks passed: $BASE_URL"
