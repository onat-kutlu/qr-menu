#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

fail() {
  echo "Preflight failed: $*" >&2
  exit 1
}

read_env_value() {
  local key="$1"
  awk -F= -v key="$key" '$1 == key {sub(/^[^=]*=/, ""); gsub(/^"|"$/, ""); print; exit}' .env 2>/dev/null || true
}

env_value() {
  local key="$1"
  local value="${!key-}"
  if [[ -n "$value" ]]; then
    printf '%s' "$value"
  else
    read_env_value "$key"
  fi
}

valid_domain() {
  local domain="$1"
  [[ "$domain" =~ ^([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?\.)+[A-Za-z]{2,63}$ ]]
}

validate_secret() {
  local name="$1"
  local value="$2"
  local minimum="$3"
  local lower
  lower="$(printf '%s' "$value" | tr '[:upper:]' '[:lower:]')"

  [[ -n "$value" ]] || fail "$name is required."
  (( ${#value} >= minimum )) || fail "$name must contain at least $minimum characters."
  case "$lower" in
    *change-me*|*replace-with*|*your-*|*example*|*password*|*secret*|\
    postgres|admin|changeme|insecure)
      fail "$name appears to be a placeholder or weak development secret."
      ;;
  esac
  [[ "$(printf '%s' "$value" | fold -w1 | sort -u | wc -l | tr -d ' ')" -ge 8 ]] ||
    fail "$name is too repetitive to be a strong secret."
}

validate_certificate_domain() {
  local certificate="$1"
  local domain="$2"
  local candidate
  local wildcard_suffix
  local san

  san="$(
    openssl x509 -in "$certificate" -noout -text 2>/dev/null |
      awk '/Subject Alternative Name/{capture=1; next} capture && /X509v3|Signature Algorithm/{exit} capture{print}'
  )"
  while IFS= read -r candidate; do
    candidate="${candidate#DNS:}"
    candidate="${candidate#"${candidate%%[![:space:]]*}"}"
    candidate="${candidate%"${candidate##*[![:space:]]}"}"
    [[ -z "$candidate" ]] && continue
    [[ "$candidate" == "$domain" ]] && return 0
    if [[ "$candidate" == \*.* && "$domain" == *.* ]]; then
      wildcard_suffix="${candidate#*.}"
      [[ "${domain#*.}" == "$wildcard_suffix" ]] && return 0
    fi
  done < <(printf '%s\n' "$san" | tr ',' '\n' | sed -n 's/.*DNS:/DNS:/p')

  return 1
}

PROFILE="$(env_value SPRING_PROFILE)"
PROFILE="${PROFILE:-local}"
DEPLOY_MODE="$(env_value DEPLOY_MODE)"
PUBLIC_SCHEME="$(env_value PUBLIC_SCHEME)"
APP_DOMAIN="$(env_value APP_DOMAIN)"
NGINX_CONFIG_FILE="$(env_value NGINX_CONFIG_FILE)"
NGINX_CONFIG_FILE="${NGINX_CONFIG_FILE:-./nginx.conf}"
TLS_CERT_DIR="$(env_value TLS_CERT_DIR)"
TLS_CERT_DIR="${TLS_CERT_DIR:-./storage/tls}"
SMOKE_BASE_URL="$(env_value SMOKE_BASE_URL)"
NGINX_HTTP_PORT="$(env_value NGINX_HTTP_PORT)"
NGINX_HTTPS_PORT="$(env_value NGINX_HTTPS_PORT)"

if [[ "$PROFILE" != "local" ]]; then
  validate_secret "JWT_SECRET_KEY" "$(env_value JWT_SECRET_KEY)" 64
  validate_secret "DB_PASSWORD" "$(env_value DB_PASSWORD)" 16
  validate_secret "ADMIN_PASSWORD" "$(env_value ADMIN_PASSWORD)" 16
fi

case "$PROFILE" in
  prod|preprod)
    [[ "$DEPLOY_MODE" == "tls" ]] ||
      fail "$PROFILE requires DEPLOY_MODE=tls; plaintext deployment is forbidden."
    [[ "$PUBLIC_SCHEME" == "https" ]] ||
      fail "$PROFILE requires PUBLIC_SCHEME=https."
    [[ "$NGINX_HTTP_PORT" == "80" && "$NGINX_HTTPS_PORT" == "443" ]] ||
      fail "$PROFILE requires NGINX_HTTP_PORT=80 and NGINX_HTTPS_PORT=443."
    valid_domain "$APP_DOMAIN" ||
      fail "$PROFILE requires APP_DOMAIN to be a valid DNS hostname, not an IP or localhost value."
    [[ "$NGINX_CONFIG_FILE" == "./nginx-tls.conf" || "$NGINX_CONFIG_FILE" == "nginx-tls.conf" ]] ||
      fail "$PROFILE requires NGINX_CONFIG_FILE=./nginx-tls.conf."
    [[ -f "$NGINX_CONFIG_FILE" ]] || fail "Nginx TLS config is missing: $NGINX_CONFIG_FILE"

    TLS_CERT_DIR="${TLS_CERT_DIR/#\~/$HOME}"
    [[ -d "$TLS_CERT_DIR" ]] || fail "TLS certificate directory is missing: $TLS_CERT_DIR"
    [[ -f "$TLS_CERT_DIR/fullchain.pem" ]] ||
      fail "TLS certificate is missing: $TLS_CERT_DIR/fullchain.pem"
    [[ -f "$TLS_CERT_DIR/privkey.pem" ]] ||
      fail "TLS private key is missing: $TLS_CERT_DIR/privkey.pem"
    openssl x509 -in "$TLS_CERT_DIR/fullchain.pem" -noout -checkend 86400 >/dev/null 2>&1 ||
      fail "TLS certificate is invalid or expires within 24 hours."
    openssl pkey -in "$TLS_CERT_DIR/privkey.pem" -noout >/dev/null 2>&1 ||
      fail "TLS private key is not a valid PEM private key."

    cert_public_key="$(
      openssl x509 -in "$TLS_CERT_DIR/fullchain.pem" -pubkey -noout |
        openssl pkey -pubin -outform DER 2>/dev/null |
        openssl dgst -sha256
    )"
    private_public_key="$(
      openssl pkey -in "$TLS_CERT_DIR/privkey.pem" -pubout -outform DER 2>/dev/null |
        openssl dgst -sha256
    )"
    [[ "$cert_public_key" == "$private_public_key" ]] ||
      fail "TLS certificate and private key do not match."
    validate_certificate_domain "$TLS_CERT_DIR/fullchain.pem" "$APP_DOMAIN" ||
      fail "TLS certificate is not valid for APP_DOMAIN=$APP_DOMAIN."

    CORS_ALLOWED_ORIGINS="$(env_value CORS_ALLOWED_ORIGINS)"
    [[ ",$CORS_ALLOWED_ORIGINS," == *",https://$APP_DOMAIN,"* ]] ||
      fail "CORS_ALLOWED_ORIGINS must include https://$APP_DOMAIN for $PROFILE."
    ;;
  mvp)
    case "$DEPLOY_MODE" in
      temporary-ip-http)
        [[ "$NGINX_CONFIG_FILE" == "./nginx.conf" || "$NGINX_CONFIG_FILE" == "nginx.conf" ]] ||
          fail "Temporary IP/HTTP mode must use ./nginx.conf."
        [[ "$PUBLIC_SCHEME" == "http" ]] ||
          fail "Temporary IP/HTTP mode requires PUBLIC_SCHEME=http."
        [[ "$SMOKE_BASE_URL" =~ ^http://(127\.0\.0\.1|localhost|[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+)(:[0-9]+)?/?$ ]] ||
          fail "Temporary IP/HTTP mode requires an HTTP localhost/IP SMOKE_BASE_URL."
        echo "WARNING: Temporary IP/HTTP MVP test mode is enabled. Do not use it for production or preprod." >&2
        ;;
      tls)
        valid_domain "$APP_DOMAIN" ||
          fail "TLS mode requires a valid APP_DOMAIN DNS hostname."
        [[ "$PUBLIC_SCHEME" == "https" ]] ||
          fail "TLS mode requires PUBLIC_SCHEME=https."
        ;;
      *)
        fail "mvp requires an explicit DEPLOY_MODE (temporary-ip-http only for the current test)."
        ;;
    esac
    ;;
  local)
    ;;
  *)
    fail "Unsupported SPRING_PROFILE: $PROFILE"
    ;;
esac

if ! command -v docker >/dev/null 2>&1 || ! docker compose version >/dev/null 2>&1; then
  fail "Docker Compose v2 is required."
fi
docker compose config --quiet

echo "Preflight checks passed for profile '$PROFILE' in mode '${DEPLOY_MODE:-local}'."
