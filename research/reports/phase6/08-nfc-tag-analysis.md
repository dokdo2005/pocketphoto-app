# NFC Tools screenshot analysis

Evidence class: **screenshot-derived observation**. The image reports Kovio 2k, ISO 14443-3A, technologies NfcA/Ndef, NFC Forum Type 2, ATQA `0x0044`, SAK `0x00`, capacity 222 bytes with 102 used, and non-writable/read-only. It displays two records: a URI to the original Pocket Photo Play listing and a UTF-8 English Text record labelled `text/plain` whose data is Bluetooth MAC-address formatted.

The screenshot does not show raw NDEF bytes, TNF, Type, record ID, record flags/header, or whether there are additional records. NFC Tools' `text/plain` label is not treated as proof of TNF_MIME_MEDIA; standard TNF_WELL_KNOWN/RTD_TEXT is required by the parser. No raw fixture was reconstructed. Test data is synthetic and marked as such in test code. The observed Bluetooth address and tag UID are intentionally omitted from this report and Git history.

The URI and separate address text appear to provide the intended association, but the original APK parser's `MAC` key handling does not prove it consumes the text field. The new implementation therefore requires an exact URI match plus one valid, non-conflicting standard Text-record address, and still treats that address as an untrusted candidate. Tags can be cloned.

Physical NFC reading on the user's phone, exact address equality with Android's bonded device, and PD221 protocol verification remain pending. See `research/protocol/spec/nfc.md`.
