# Diagnostic log format

JSON exports contain `schemaVersion`, export timestamp, Android SDK version, selected device name, action result summary, and an ordered `events` array. Each event has timestamp, level, stage, channel, event description, optional TX/RX hex, duration, error category, and validation level. Text exports present the same event data as readable lines.

Bluetooth MAC addresses are masked. The one supported SPP query bytes may appear in TX; response bytes are included only after MAC redaction. `STATIC_VERIFIED` means derived from source/code inspection, `CAPTURE_VERIFIED` means backed by a captured trace, and `HARDWARE_VERIFIED` means observed through a live device action. A connection/session success is not evidence that a print succeeded.
