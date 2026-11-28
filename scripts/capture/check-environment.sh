#!/usr/bin/env bash
set -u
echo "Host: $(uname -a)"
for tool in adb python3 tshark; do
  if command -v "$tool" >/dev/null 2>&1; then echo "$tool: $(command -v "$tool")"; else echo "$tool: unavailable"; fi
done
if command -v adb >/dev/null 2>&1; then
  echo "ADB devices (read-only query):"
  adb devices -l || { echo "ADB query failed; no device availability conclusion can be made."; exit 2; }
fi
echo "No Bluetooth settings were changed."
