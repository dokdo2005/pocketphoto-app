# OBEX Object Push

## APK-confirmed sender behavior

`BluetoothOppObexClientSession$ClientThread.smali`, `sendFile`, builds headers `NAME (0x01)`, `TYPE (0x42)`, and `LENGTH (0xC3)`, then invokes `ClientSession.put`. The MIME type comes from the queued file record. CONNECT negotiates a maximum packet length; the client emits body chunks within that limit. Response handling includes `Continue (0x90)` and final `Success (0xA0)`. Actual printer response sequences are not observed.

The app has a 50-second delayed timeout path around transfer progress. Treat exact timeout semantics as implementation detail. The app's share status codes are internal values.

The parser recognizes Unicode/byte-sequence headers (two-byte length including header ID and length), one-byte quantity headers, and four-byte quantity headers. Name is UTF-16BE; Type is ASCII MIME text; Length is unsigned 32-bit big-endian. The utility decodes complete packet hex, rejects inconsistent packet sizes, and does not implement socket framing or every OBEX header.

## Open items

Capture CONNECT negotiation and real PUT/Continue/Success exchange for each hardware family. Verify whether the printer requires exact MIME, filename suffix, packet ceiling, or a particular number of Continue responses.


## PD221 measured session metadata

The 2026-11-28 app diagnostic record observed OBEX CONNECT and DISCONNECT response 0xA0, remote max 65280, negotiated max 4096, and no Connection ID. The old diagnostic's `rxHex` fields were encoded summary text and are not raw packets. This verifies a diagnostic session only. PUT/image transfer and physical printing remain unverified.
