#!/bin/sh
# Run verification in separate JVMs to bound Kotlin/lint metaspace on phones.
# This compiles an instrumentation APK; it never installs or runs it.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
# Lint + both Compose variants in one JVM can exhaust the 384 MiB metaspace.
# Warm each heavy phase separately; the final check still verifies the whole graph.
sh "$ROOT/scripts/build-minis.sh" lintBoundaries :architecture-tests:check "$@"
sh "$ROOT/scripts/build-minis.sh" :app:lintDebug :app:testDebugUnitTest "$@"
sh "$ROOT/scripts/build-minis.sh" :app:testReleaseUnitTest "$@"
sh "$ROOT/scripts/build-minis.sh" check assembleDebug "$@"
sh "$ROOT/scripts/build-minis.sh" assembleDebugAndroidTest "$@"
