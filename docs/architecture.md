# Architecture

The Android application is a diagnostic client for the LG Pocket Photo PD221. `app` contains the Compose UI, permission and lifecycle handling, the view model, and privacy-preserving export. `core/bluetooth` wraps Android Classic Bluetooth bonded-device discovery, SDP UUID refresh, and bounded secure RFCOMM connections. `core/protocol` contains platform-independent OBEX CONNECT/DISCONNECT and the single read-only SPP device-information request, with an injectable transport for unit tests.

The UI deliberately has no print, OBEX PUT, firmware, reset, or state-changing SPP operation. An SPP information query is sent only after the user accepts the explicit confirmation dialog and only once per action. OPP and SPP connection checks open and close sockets without sending application data. SDP uses paired devices and does not request Bluetooth scanning or location permissions.

Protocol knowledge is separated by model under `research/protocol/spec/models/`. Static APK-derived observations are not labeled as hardware verified. Runtime records identify validation level; MAC addresses are redacted in exports.
