#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
APK="$ROOT_DIR/original/lgpocketphoto.apk"
OUT="$ROOT_DIR/research"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Library/Android/sdk}}"
BUILD_TOOLS_VERSION="${BUILD_TOOLS_VERSION:-36.0.0}"
BT="$SDK_ROOT/build-tools/$BUILD_TOOLS_VERSION"

mkdir -p "$OUT/logs" "$OUT/native"
"$BT/aapt" dump badging "$APK" > "$OUT/logs/aapt-badging.txt"
"$BT/aapt" dump permissions "$APK" > "$OUT/logs/aapt-permissions.txt"
"$BT/aapt" dump xmltree "$APK" AndroidManifest.xml > "$OUT/logs/aapt-manifest-tree.txt"
"$BT/apksigner" verify --verbose --print-certs "$APK" > "$OUT/logs/apksigner.txt" 2>&1
"$BT/zipalign" -c -P 16 -v 4 "$APK" > "$OUT/logs/zipalign-16k.txt" 2>&1
unzip -l "$APK" > "$OUT/logs/unzip-list.txt"
keytool -printcert -jarfile "$APK" > "$OUT/logs/certificate.txt" 2>&1

if [[ -d "$OUT/decompiled/apktool/lib" ]]; then
  cp -R "$OUT/decompiled/apktool/lib/." "$OUT/native/"
fi

echo "SHA-256: $(shasum -a 256 "$APK" | awk '{print $1}')"
echo "See research/logs/ for machine-readable evidence."
