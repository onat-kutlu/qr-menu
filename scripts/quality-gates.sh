#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

read_java_major() {
  "$1" -version 2>&1 | sed -n 's/.*version "\([0-9][0-9]*\).*/\1/p' | head -1
}

current_java="$(read_java_major java)"
configured_java="$(
  if [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]]; then
    read_java_major "$JAVA_HOME/bin/java"
  fi
)"
if [[ "$configured_java" != "21" ]]; then
  if [[ -n "${JAVA21_HOME:-}" && -x "$JAVA21_HOME/bin/java" &&
        "$(read_java_major "$JAVA21_HOME/bin/java")" == "21" ]]; then
    export JAVA_HOME="$JAVA21_HOME"
  elif command -v /usr/libexec/java_home >/dev/null 2>&1; then
    export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
  elif [[ "$current_java" == "21" ]]; then
    unset JAVA_HOME
  else
    echo "Java 21 is required. Set JAVA_HOME or JAVA21_HOME to a JDK 21 installation." >&2
    exit 1
  fi
fi
if [[ -n "${JAVA_HOME:-}" ]]; then
  export JAVA_HOME
  export PATH="$JAVA_HOME/bin:$PATH"
fi

java_major="$(read_java_major java)"
if [[ "$java_major" != "21" ]]; then
  echo "Java 21 is required; found Java $java_major." >&2
  exit 1
fi

echo "==> Backend: Java $java_major Maven verify"
mvn -B -Dstyle.color=never clean verify

echo "==> Frontend: deterministic install, tests, type/lint gate, production build"
cd frontend
npm ci
npm test -- --run
npm run lint
npm run build

echo "Non-Docker quality gates passed on Java 21."
