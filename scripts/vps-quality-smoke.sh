#!/usr/bin/env bash
set -Eeuo pipefail

: "${SMOKE_BASE_URL:?Set SMOKE_BASE_URL to the VPS application origin}"
BASE_URL="${SMOKE_BASE_URL%/}"
curl_args=(--fail --silent --show-error --connect-timeout 5 --max-time 20)

"${CURL_BIN:-curl}" "${curl_args[@]}" "$BASE_URL/health" | grep -q '^healthy$'
"${CURL_BIN:-curl}" "${curl_args[@]}" "$BASE_URL/" >/dev/null

protected_status="$("${CURL_BIN:-curl}" --silent --output /dev/null --write-out '%{http_code}' \
  "$BASE_URL/api/admin/dashboard")"
[[ "$protected_status" == "401" ]] || {
  echo "Protected endpoint returned $protected_status instead of 401." >&2
  exit 1
}

if [[ -n "${SMOKE_PUBLIC_SLUG:-}" ]]; then
  public_status="$("${CURL_BIN:-curl}" --silent --output /dev/null --write-out '%{http_code}' \
    "$BASE_URL/api/public/menus/${SMOKE_PUBLIC_SLUG}")"
  [[ "$public_status" == "200" || "$public_status" == "301" ]] || {
    echo "Public menu returned unexpected status $public_status." >&2
    exit 1
  }
fi

if [[ -n "${SMOKE_ADMIN_EMAIL:-}" && -n "${SMOKE_ADMIN_PASSWORD:-}" ]]; then
  login_body="$("${CURL_BIN:-curl}" "${curl_args[@]}" \
    -H 'Content-Type: application/json' \
    --data "{\"email\":\"$SMOKE_ADMIN_EMAIL\",\"password\":\"$SMOKE_ADMIN_PASSWORD\"}" \
    "$BASE_URL/api/auth/login")"
  token="$(printf '%s' "$login_body" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"
  [[ -n "$token" ]] || { echo "Login did not return a token." >&2; exit 1; }
  "${CURL_BIN:-curl}" "${curl_args[@]}" -H "Authorization: Bearer $token" \
    "$BASE_URL/api/admin/dashboard" >/dev/null
  "${CURL_BIN:-curl}" "${curl_args[@]}" -X POST -H "Authorization: Bearer $token" \
    "$BASE_URL/api/auth/logout" >/dev/null
  replay_status="$("${CURL_BIN:-curl}" --silent --output /dev/null --write-out '%{http_code}' \
    -H "Authorization: Bearer $token" "$BASE_URL/api/admin/dashboard")"
  [[ "$replay_status" == "401" ]] || {
    echo "Logged-out token replay returned $replay_status instead of 401." >&2
    exit 1
  }
fi

echo "VPS manual smoke checks passed: $BASE_URL"
