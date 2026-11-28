#!/usr/bin/env bash
set -euo pipefail
if [[ "${1:-}" != "--collect" || "${2:-}" != "--output" || -z "${3:-}" ]]; then
  echo "Usage: $0 --collect --output PATH" >&2
  echo "Bugreports may contain personal data. This script collects only when --collect is explicit." >&2
  exit 2
fi
out="$3"
if [[ -e "$out" ]]; then echo "Refusing to overwrite: $out" >&2; exit 2; fi
mkdir -p "$(dirname "$out")"
exec adb bugreport "$out"
