# Capture handling

1. P0 hardware target is PD221. Pair a dedicated test phone with the documented printer; record model label, firmware version, Android version, app version, and test case in a separate metadata JSON.
2. On Android developer options, enable **Bluetooth HCI snoop log** manually before the test. The scripts never enable it or change Bluetooth/device settings.
3. Perform exactly one controlled action (connect, OBEX CONNECT/DISCONNECT without PUT, or one approved read-only device-info query); avoid personal images. Do not print without explicit user approval. Export the bug report using `scripts/capture/collect-bugreport.sh --collect --output research/protocol/captures/raw/<case>.zip` after reviewing the destination.
4. Keep raw archives private and ignored. Extract the btsnoop file into an ignored raw directory, then run `extract-btsnoop.py` and `analyze-btsnoop.py`. Do not commit raw files; publish only redacted summaries and small synthetic fixtures.
5. `check-environment.sh` is read-only. On this host, `adb devices` could not start because sandbox denied its local daemon socket; no hardware capture was possible in this run.

Phase 2B-1 covers paperless connection/session and safe read-only status checks. Phase 2B-2 physical output remains BLOCKED until paper is available.
