#!/usr/bin/env sh
set -eu
GRADLE_VERSION=8.7
GRADLE_HOME_DIR="${HOME}/.gradle/wrapper/dists/manual-gradle-${GRADLE_VERSION}"
GRADLE_BIN="${GRADLE_HOME_DIR}/gradle-${GRADLE_VERSION}/bin/gradle"
if [ ! -x "$GRADLE_BIN" ]; then
  mkdir -p "$GRADLE_HOME_DIR"
  ZIP="${GRADLE_HOME_DIR}/gradle-${GRADLE_VERSION}-bin.zip"
  if [ ! -f "$ZIP" ]; then
    curl -fL "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip" -o "$ZIP"
  fi
  unzip -q -o "$ZIP" -d "$GRADLE_HOME_DIR"
fi
exec "$GRADLE_BIN" "$@"
