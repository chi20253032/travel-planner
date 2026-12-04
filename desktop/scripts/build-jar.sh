#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
DESKTOP_DIR="$ROOT_DIR/desktop"
BUILD_DIR="$DESKTOP_DIR/build"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/classes" "$BUILD_DIR/test-classes" "$BUILD_DIR/input"

echo "[1/4] Compiling desktop Java 21 sources..."
javac --release 21 -encoding UTF-8 -d "$BUILD_DIR/classes" "$DESKTOP_DIR"/src/com/example/desktop/*.java

echo "[2/4] Compiling & running DesktopSelfTest..."
javac --release 21 -encoding UTF-8 -cp "$BUILD_DIR/classes" -d "$BUILD_DIR/test-classes" "$DESKTOP_DIR/test/DesktopSelfTest.java"
java -Djava.awt.headless=true -cp "$BUILD_DIR/classes:$BUILD_DIR/test-classes" com.example.desktop.DesktopSelfTest

echo "[3/4] Packaging runnable JAR..."
jar --create --file "$BUILD_DIR/input/app.jar" \
  --main-class com.example.desktop.FamilyTravelDesktopApp \
  -C "$BUILD_DIR/classes" .

echo "[4/4] Running headless JAR smoke tests..."
java -Djava.awt.headless=true -jar "$BUILD_DIR/input/app.jar" --smoke-test
java -Djava.awt.headless=true -cp "$BUILD_DIR/input/app.jar" com.example.desktop.ModernSetupApp --smoke-test

echo "Desktop JAR build & tests succeeded: $BUILD_DIR/input/app.jar"
