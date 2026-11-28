#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
NATIVE="$ROOT_DIR/research/native"
LOG="$ROOT_DIR/research/logs/native-analysis.txt"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Library/Android/sdk}}"
NDK_VERSION="${NDK_VERSION:-27.1.12297006}"
LLVM_BIN="$SDK_ROOT/ndk/$NDK_VERSION/toolchains/llvm/prebuilt/darwin-x86_64/bin"

test -x "$LLVM_BIN/llvm-objdump"
test -x "$LLVM_BIN/llvm-nm"
mkdir -p "$(dirname "$LOG")"
: > "$LOG"

while IFS= read -r file; do
  {
    echo "=== ${file#$ROOT_DIR/} ==="
    file "$file"
    "$LLVM_BIN/llvm-objdump" -p "$file" | grep -E 'LOAD|NEEDED|SONAME' || true
    "$LLVM_BIN/llvm-nm" -D --defined-only "$file" || true
  } >> "$LOG"
done < <(find "$NATIVE" -type f -name '*.so' | sort)

echo "Wrote ${LOG#$ROOT_DIR/}"
