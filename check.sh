#!/usr/bin/env bash
# Run the unit tests and lint, for both modules.
set -euo pipefail
cd "$(dirname "$0")"
./gradlew --quiet testDebugUnitTest lintDebug
