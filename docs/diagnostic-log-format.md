# Diagnostic log format

JSON and text exports from one active diagnostic state share the same `diagnosticId`. Exports contain app version, Android version/SDK, Bluetooth state, SDP UUIDs, OPP/SPP results, OPP→SPP result, OBEX CONNECT/DISCONNECT metadata, optional parsed SPP device-info, and ordered events.

`txHex`/`rxHex` are reserved for actual application bytes. SDP UUID lists and OBEX parsed response summaries are represented as structured values/event text, not encoded as fake packet hex. The SPP device-info response is included only after the user confirms the one-time request; MAC positions 14–19 are masked. Device address and full selected device name are not exported. The model candidate, user-confirmed model, protocol compatibility, and print validation are separate fields.

`STATIC_VERIFIED` refers to source/code inspection, `CAPTURE_VERIFIED` to a trace, and `HARDWARE_VERIFIED` to an app-level live device action. Hardware verification does not imply HCI capture or physical printing. An OBEX SUCCESS is transfer acceptance only, never `PrintCompleted`.
