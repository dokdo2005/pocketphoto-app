#!/usr/bin/env bash
set -euo pipefail

apk="${1:-app/build/outputs/apk/debug/app-debug.apk}"
test -s "$apk"

if ! command -v apkanalyzer >/dev/null 2>&1; then
  sdk_root="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
  if [[ -z "$sdk_root" ]]; then
    echo 'ANDROID_SDK_ROOT or ANDROID_HOME must be set when apkanalyzer is not on PATH.' >&2
    exit 1
  fi
  analyzer="$(find "$sdk_root/cmdline-tools" -type f -name apkanalyzer -print -quit 2>/dev/null || true)"
  if [[ -z "$analyzer" ]]; then
    echo 'apkanalyzer was not found in Android SDK command-line tools.' >&2
    exit 1
  fi
  export PATH="$(dirname "$analyzer"):$PATH"
fi

for tool in aapt apksigner; do
  command -v "$tool" >/dev/null || { echo "$tool was not found on PATH." >&2; exit 1; }
done

output="$(dirname "$apk")/APK-VERIFICATION.txt"
{
  echo "file=$apk"
  echo "size_bytes=$(wc -c < "$apk" | tr -d ' ')"
  echo "application_id=$(apkanalyzer manifest application-id "$apk")"
  echo "version_name=$(apkanalyzer manifest version-name "$apk")"
  echo "version_code=$(apkanalyzer manifest version-code "$apk")"
  echo "min_sdk=$(apkanalyzer manifest min-sdk "$apk")"
  echo "target_sdk=$(apkanalyzer manifest target-sdk "$apk")"
  echo '--- Manifest permissions ---'
  apkanalyzer manifest permissions "$apk"
  echo '--- aapt badging ---'
  aapt dump badging "$apk"
  echo '--- Signature verification ---'
  apksigner verify --verbose --print-certs "$apk"
  echo '--- SHA-256 ---'
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$apk"
  else
    shasum -a 256 "$apk"
  fi
} | tee "$output"

permissions="$(apkanalyzer manifest permissions "$apk")"
grep -q 'android.permission.BLUETOOTH_CONNECT' <<< "$permissions"
if grep -Eq 'android.permission.(INTERNET|ACCESS_COARSE_LOCATION|READ_EXTERNAL_STORAGE|WRITE_EXTERNAL_STORAGE)' <<< "$permissions"; then
  echo 'Unexpected network or broad storage permission in APK.' >&2
  exit 1
fi
if grep -q 'android.permission.ACCESS_FINE_LOCATION' <<< "$permissions" && ! grep -Eq "ACCESS_FINE_LOCATION.*maxSdkVersion='30" <<< "$permissions"; then
  echo 'ACCESS_FINE_LOCATION is only permitted through API 30 for legacy Bluetooth discovery.' >&2
  exit 1
fi
