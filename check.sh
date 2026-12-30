#!/usr/bin/env bash
# Run the unit tests and lint, for both modules. The release build is compiled too, because it has its own versions of
# some functions, and nothing else would notice if they no longer matched. First, check that tests don't use seeds.
set -euo pipefail
cd "$(dirname "$0")"
./check-test-seeds.sh
./gradlew --quiet testDebugUnitTest lintDebug compileReleaseKotlin
