#!/usr/bin/env bash
# The same checks CI runs: formatting, assemble, Android lint, JVM unit tests.
#   scripts/check.sh                 # everything
#   scripts/check.sh :core:network   # one module
set -euo pipefail
cd "$(dirname "$0")/.."
scripts/audit.sh
if [[ $# -gt 0 ]]; then
  tasks=(formatCheck)
  for m in "$@"; do tasks+=("$m:assembleDebug" "$m:lintDebug" "$m:testDebugUnitTest"); done
  exec ./gradlew "${tasks[@]}"
fi
exec ./gradlew formatCheck assembleDebug lintDebug testDebugUnitTest
