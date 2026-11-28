#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
APK="$ROOT_DIR/original/lgpocketphoto.apk"
OUT="$ROOT_DIR/research"
EXPECTED_SHA256="737bd11208e990b75feffaae940778c8eaec3f473021fcdebae98dcb2d4ab806"

command -v jadx >/dev/null
command -v apktool >/dev/null
test -f "$APK"

actual_sha256="$(shasum -a 256 "$APK" | awk '{print $1}')"
if [[ "$actual_sha256" != "$EXPECTED_SHA256" ]]; then
  echo "Unexpected APK SHA-256: $actual_sha256" >&2
  exit 1
fi

mkdir -p "$OUT/decompiled" "$OUT/logs" "$OUT/tool-home/apktool-framework"
rm -rf "$OUT/decompiled/jadx" "$OUT/decompiled/apktool"

set +e
JAVA_OPTS="-Duser.home=$OUT/tool-home" jadx --show-bad-code --deobf \
  -d "$OUT/decompiled/jadx" "$APK" > "$OUT/logs/jadx.log" 2>&1
jadx_status=$?
set -e

# JADX returns 3 when individual methods fail even though the remaining output is usable.
if [[ "$jadx_status" -ne 0 && "$jadx_status" -ne 3 ]]; then
  exit "$jadx_status"
fi

apktool d -f -p "$OUT/tool-home/apktool-framework" \
  -o "$OUT/decompiled/apktool" "$APK" > "$OUT/logs/apktool.log" 2>&1

after_sha256="$(shasum -a 256 "$APK" | awk '{print $1}')"
test "$after_sha256" = "$EXPECTED_SHA256"
echo "Done. APK unchanged: $after_sha256; JADX exit: $jadx_status"
