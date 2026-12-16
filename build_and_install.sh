#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"

if [[ -z "${ANDROID_HOME:-}" && -d "$HOME/Library/Android/sdk" ]]; then
  export ANDROID_HOME="$HOME/Library/Android/sdk"
fi

if ! command -v adb >/dev/null 2>&1; then
  if [[ -n "${ANDROID_HOME:-}" && -x "$ANDROID_HOME/platform-tools/adb" ]]; then
    export PATH="$ANDROID_HOME/platform-tools:$PATH"
  else
    echo "Error: adb not found. Set ANDROID_HOME or add platform-tools to PATH." >&2
    exit 1
  fi
fi

if [[ -x "./gradlew" ]]; then
  GRADLE_CMD="./gradlew"
elif command -v gradle >/dev/null 2>&1; then
  GRADLE_CMD="gradle"
else
  GRADLE_CMD="$(find "$HOME/.gradle/wrapper/dists" -type f -name "gradle" 2>/dev/null | head -n 1 || true)"
fi

if [[ -z "${GRADLE_CMD:-}" ]]; then
  echo "Error: Neither ./gradlew nor gradle was found." >&2
  exit 1
fi

DEVICE_ID="${1:-adb-1518470614002885-kdzKgs._adb-tls-connect._tcp}"
APK_PATH="app/build/outputs/apk/debug/app-debug.apk"

echo "Building debug APK using: $GRADLE_CMD"
"$GRADLE_CMD" assembleDebug --no-daemon

if [[ ! -f "$APK_PATH" ]]; then
  echo "Error: APK not found at $APK_PATH" >&2
  exit 1
fi

echo "Checking target device: $DEVICE_ID"
if ! adb devices | awk 'NR>1 && $2=="device" {print $1}' | grep -Fxq "$DEVICE_ID"; then
  echo "Error: Device '$DEVICE_ID' is not connected/ready." >&2
  adb devices
  exit 1
fi

echo "Installing $APK_PATH to $DEVICE_ID..."
adb -s "$DEVICE_ID" install -r "$APK_PATH"
echo "Done."
