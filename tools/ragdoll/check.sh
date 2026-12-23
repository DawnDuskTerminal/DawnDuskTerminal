#!/bin/bash
set -eu
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT_ROOT="${RAGDOLL_OUT:-$ROOT/tmp/ragdoll}"
mkdir -p "$OUT_ROOT"
export CHECK_OUT=$(mktemp -d "$OUT_ROOT/check-XXXXXXXX")
echo "$CHECK_OUT"
export TMPDIR=$CHECK_OUT
cd "$ROOT"
"${RAGDOLL_GRADLE:-./gradlew}" --offline --no-configuration-cache --project-cache-dir "$CHECK_OUT/cache" \
  -I "$ROOT/tools/ragdoll/check.gradle" -Pddt_ragdoll_dev=true \
  -Pgametest_directory="$CHECK_OUT/gametest" "$@" > "$CHECK_OUT/gradle.log" 2>&1
