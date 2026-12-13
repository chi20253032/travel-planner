#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
DESKTOP_BUILD_DIR="$ROOT_DIR/desktop/build"

rm -rf "$DESKTOP_BUILD_DIR/input"
mkdir -p "$DESKTOP_BUILD_DIR/input"

echo "[1/3] Running Kotlin Multiplatform shared & desktop Compose tests..."
GRADLE_BIN="gradle"
if [[ -x "$ROOT_DIR/gradlew" ]]; then
  GRADLE_BIN="$ROOT_DIR/gradlew"
fi
(cd "$ROOT_DIR" && "$GRADLE_BIN" --no-daemon :shared:desktopTest :desktopApp:test :desktopApp:packageUberJarForCurrentOS --console=plain)

UBER_JAR="$(find "$ROOT_DIR/desktopApp/build/compose/jars" -maxdepth 1 -name 'FamilyTravelPlanner-*.jar' | head -n 1)"
if [[ -z "$UBER_JAR" || ! -f "$UBER_JAR" ]]; then
  echo "ERROR: Compose Multiplatform UberJar was not produced under desktopApp/build/compose/jars" >&2
  exit 1
fi

cp "$UBER_JAR" "$DESKTOP_BUILD_DIR/input/app.jar"

echo "[2/3] Running headless Compose Multiplatform Desktop smoke tests..."
java -Djava.awt.headless=true -jar "$DESKTOP_BUILD_DIR/input/app.jar" --smoke-test
java -Djava.awt.headless=true -jar "$DESKTOP_BUILD_DIR/input/app.jar" --setup --smoke-test
java -Djava.awt.headless=true -cp "$DESKTOP_BUILD_DIR/input/app.jar" com.example.desktop.SetupMainKt --smoke-test

echo "[3/3] Desktop CMP UberJar build & tests succeeded: $DESKTOP_BUILD_DIR/input/app.jar"
