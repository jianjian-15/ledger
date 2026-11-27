#!/bin/sh
# Optional local ARM64 Alpine helper. Does not install tools, apps, or access live app data.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk}
export ANDROID_HOME=${ANDROID_HOME:-/opt/android-sdk}
export ANDROID_SDK_ROOT=${ANDROID_SDK_ROOT:-$ANDROID_HOME}
export PATH="$JAVA_HOME/bin:$PATH"
AAPT2=${ANDROID_AAPT2:-$ANDROID_HOME/build-tools/35.0.0/aapt2}
[ -x "$JAVA_HOME/bin/java" ] || { echo 'JDK 17 is required.' >&2; exit 2; }
[ -x "$AAPT2" ] || { echo 'Configure ANDROID_AAPT2 to a verified ARM64 AAPT2.' >&2; exit 2; }
if command -v file >/dev/null 2>&1; then
  file "$AAPT2" | rg -q 'ARM aarch64|AArch64' || { echo 'Refusing non-ARM64 AAPT2.' >&2; exit 2; }
fi
# Exact matching avoids Gradle 8.2.1 forking a daemon with an Alpine-incompatible file watcher.
JVM_ARGS='-Xmx1024m -Dfile.encoding=UTF-8 -Duser.country=US -Duser.language=en -Duser.variant -XX:MaxMetaspaceSize=384m -XX:+HeapDumpOnOutOfMemoryError -Xms256m'
export GRADLE_OPTS="$JVM_ARGS"
for package in java.base/java.util java.base/java.lang java.base/java.lang.invoke java.prefs/java.util.prefs java.base/java.nio.charset java.base/java.net java.base/java.util.concurrent.atomic; do
  GRADLE_OPTS="$GRADLE_OPTS --add-opens=$package=ALL-UNNAMED"
done
export GRADLE_OPTS
cd "$ROOT"
# Fixed official local distribution if installed; otherwise use the checksum-pinned Wrapper.
if [ -x /opt/gradle/gradle-8.2.1/bin/gradle ]; then
  set -- /opt/gradle/gradle-8.2.1/bin/gradle "$@"
else
  set -- sh "$ROOT/gradlew" "$@"
fi
exec "$@" --no-daemon --no-watch-fs --max-workers=1 \
 -Dorg.gradle.vfs.watch=false "-Dorg.gradle.jvmargs=$JVM_ARGS" \
 -Pautobooking.buildToolsVersion=35.0.0 \
 -Pkotlin.compiler.execution.strategy=in-process \
 "-Pandroid.aapt2FromMavenOverride=$AAPT2"
