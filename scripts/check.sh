#!/usr/bin/env bash
# Runs everything that CI runs before a release: all tests of Android and the desktop, and the release build.
# Usage: scripts/check.sh [tests|release|all]
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
GRADLE="$(command -v gradle || echo ./gradlew)"

case "${1:-all}" in
  tests) set -- :shared:desktopTest :desktopApp:test :app:testDebugUnitTest ;;
  release) set -- :app:assembleRelease ;;
  all) set -- :shared:desktopTest :desktopApp:test :app:testDebugUnitTest :app:assembleRelease ;;
  *) echo "usage: $0 [tests|release|all]" >&2; exit 2 ;;
esac
if [[ " $* " == *" :app:assembleRelease "* && -z "${KEYSTORE_PATH:-}" ]]; then
  echo "No KEYSTORE_PATH set: signing with a throwaway key that cannot update an installed app."
  KEYS="$(mktemp -d)"
  trap 'rm -rf "$KEYS"' EXIT
  export KEYSTORE_PATH="$KEYS/upload.jks" STORE_PASSWORD=android KEY_PASSWORD=android
  keytool -genkeypair -keystore "$KEYSTORE_PATH" -storepass android -keypass android -alias upload \
    -keyalg RSA -keysize 2048 -validity 1 -dname "CN=Local check" 2>/dev/null
fi
"$GRADLE" --continue --console=plain "$@"
