#!/usr/bin/env bash
set -euo pipefail

apk=""
expected_application_id="com.kimvuelle.media.pocketphoto"
expected_version_name="0.5.0-alpha.3"
expected_version_code="8"
expected_tag=""
expected_certificate_sha256="${RELEASE_CERT_SHA256:-}"
release_build=false
legacy_certificate_sha256=""

while (($#)); do
  case "$1" in
    --apk) apk="$2"; shift 2 ;;
    --expected-application-id) expected_application_id="$2"; shift 2 ;;
    --expected-version-name) expected_version_name="$2"; shift 2 ;;
    --expected-version-code) expected_version_code="$2"; shift 2 ;;
    --expected-tag) expected_tag="$2"; shift 2 ;;
    --expected-certificate-sha256) expected_certificate_sha256="$2"; shift 2 ;;
    --legacy-certificate-sha256) legacy_certificate_sha256="$2"; shift 2 ;;
    --release) release_build=true; shift ;;
    *) echo "Unknown argument: $1" >&2; exit 2 ;;
  esac
done

if [[ -z "$apk" ]]; then
  echo 'Usage: verify-apk.sh --apk <file> [--expected-version-name <name>] [--expected-version-code <code>] [--expected-tag <tag>] [--expected-certificate-sha256 <sha256>] [--release]' >&2
  exit 2
fi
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

application_id="$(apkanalyzer manifest application-id "$apk")"
version_name="$(apkanalyzer manifest version-name "$apk")"
version_code="$(apkanalyzer manifest version-code "$apk")"
min_sdk="$(apkanalyzer manifest min-sdk "$apk")"
target_sdk="$(apkanalyzer manifest target-sdk "$apk")"
[[ "$application_id" == "$expected_application_id" ]] || { echo "Unexpected applicationId: $application_id" >&2; exit 1; }
[[ "$version_name" == "$expected_version_name" ]] || { echo "Unexpected versionName: $version_name" >&2; exit 1; }
[[ "$version_code" == "$expected_version_code" ]] || { echo "Unexpected versionCode: $version_code" >&2; exit 1; }

if [[ -n "$expected_tag" ]]; then
  tag_version="${expected_tag#v}"
  [[ "$tag_version" == "$version_name" ]] || { echo "Release tag $expected_tag does not match APK versionName $version_name" >&2; exit 1; }
fi
if [[ "$release_build" == true && -z "$expected_tag" ]]; then
  echo 'Release APK verification requires an expected tag.' >&2
  exit 1
fi

apksigner verify --verbose "$apk" >/dev/null
signature_report="$(apksigner verify --verbose --print-certs "$apk")"
certificate_sha256="$(awk -F': ' '/Signer #1 certificate SHA-256 digest:/ {print $2; exit}' <<< "$signature_report" | tr '[:upper:]' '[:lower:]' | tr -d ':')"
[[ "$certificate_sha256" =~ ^[0-9a-f]{64}$ ]] || { echo 'Unable to read a valid signer certificate SHA-256 fingerprint.' >&2; exit 1; }

if [[ "$release_build" == true ]]; then
  if [[ -z "$expected_certificate_sha256" ]]; then
    echo 'Missing repository Actions variable RELEASE_CERT_SHA256; refusing to publish an unpinned release certificate.' >&2
    exit 1
  fi
  expected_certificate_sha256="$(tr '[:upper:]' '[:lower:]' <<< "$expected_certificate_sha256" | tr -d ':[:space:]')"
  [[ "$expected_certificate_sha256" =~ ^[0-9a-f]{64}$ ]] || { echo 'RELEASE_CERT_SHA256 must be a 64-digit SHA-256 fingerprint.' >&2; exit 1; }
  [[ "$certificate_sha256" == "$expected_certificate_sha256" ]] || { echo 'Release signing certificate does not match the pinned RELEASE_CERT_SHA256.' >&2; exit 1; }
  badging="$(aapt dump badging "$apk")"
  if grep -q 'application-debuggable' <<< "$badging"; then
    echo 'Release APK is marked debuggable.' >&2
    exit 1
  fi
fi
debuggable=false
if grep -q 'application-debuggable' <<< "$(aapt dump badging "$apk")"; then
  debuggable=true
fi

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

if command -v sha256sum >/dev/null 2>&1; then
  apk_sha256="$(sha256sum "$apk" | awk '{print $1}')"
else
  apk_sha256="$(shasum -a 256 "$apk" | awk '{print $1}')"
fi
output="$(dirname "$apk")/APK-VERIFICATION.txt"
{
  echo 'verification=PASS'
  echo "file=$(basename "$apk")"
  echo "size_bytes=$(wc -c < "$apk" | tr -d ' ')"
  echo "application_id=$application_id"
  echo "version_name=$version_name"
  echo "version_code=$version_code"
  echo "release_tag=${expected_tag:-not-applicable}"
  echo "min_sdk=$min_sdk"
  echo "target_sdk=$target_sdk"
  echo "debuggable=$debuggable"
  echo "certificate_sha256=$certificate_sha256"
  if [[ -n "$legacy_certificate_sha256" ]]; then
    echo "legacy_v0_1_certificate_sha256=$legacy_certificate_sha256"
    echo 'v0_1_update_compatibility=REINSTALL_MAY_BE_REQUIRED'
  fi
  echo "apk_sha256=$apk_sha256"
  echo '--- Manifest permissions ---'
  printf '%s\n' "$permissions"
  echo '--- Signature verification ---'
  printf '%s\n' "$signature_report"
} | tee "$output"
if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
  {
    printf 'apk_sha256=%s\n' "$apk_sha256"
    printf 'certificate_sha256=%s\n' "$certificate_sha256"
  } >> "$GITHUB_OUTPUT"
fi
