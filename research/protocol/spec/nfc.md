# PD221 NFC tag and connection protocol

## Evidence

The 2026-11-28 NFC Tools screenshot is a **screenshot-derived observation**, not a raw NDEF dump. It reports a Kovio 2k, ISO 14443-3A tag with NfcA and Ndef technologies, NFC Forum Type 2, ATQA `0x0044`, SAK `0x00`, 102/222 bytes used/capacity, and non-writable status. The screenshot shows a URI record for the original LG Pocket Photo Play listing and an English UTF-8 text record whose displayed value has Bluetooth MAC-address form. The actual Bluetooth address and tag UID are deliberately omitted from this repository.

The screenshot does not reveal TNF, record type bytes, record IDs, raw payload bytes, or whether undisplayed records exist. The app recognizes only public Android `NdefRecord` structures that satisfy the strict checks below; tests use synthetic records and do not claim to reproduce raw hardware bytes.

## Recognition rules

- Iterate through every NDEF record.
- Require a well-known URI record that expands to exactly `https://play.google.com/store/apps/details?id=com.lge.media.lgpocketphoto`.
- Require one unique value matching `XX:XX:XX:XX:XX:XX` in a standard well-known Text record. Decode the NDEF status byte, language length, UTF-8/UTF-16 flag, language bytes and text using strict decoders.
- Reject truncated records, invalid language metadata, invalid Bluetooth addresses, unrelated tags, and conflicting address records. `BluetoothAdapter.checkBluetoothAddress` is also applied before matching a device.
- A tag is cloneable and does not prove device authenticity, PD221 identity, or protocol compatibility. It only supplies a private local address candidate.

`text/plain` in NFC Tools is a display label and is not treated as proof of an NDEF MIME record. Record TNF/type are read from Android's public API and validated as a standard NDEF Text record.

## Matching and actions

The app compares the address privately with currently bonded Android devices and the local `PrinterRegistrationStore`. A verified matching registration is selected and the existing Bluetooth connection manager may connect it. Existing live sockets are reused; partial/dead sessions are closed before reconnect. An unregistered bonded printer is selected for the existing user-approved registration flow. An unbonded address can only start Android's public `createBond()` flow after the user taps Pair; system confirmation remains in control. NFC alone never sets protocol verification.

NFC never issues SPP commands, OBEX PUT, or print. A prepared image still requires the existing separate approval; Release live PUT remains disabled.

## Reader lifecycle

The app uses `NfcAdapter.enableReaderMode()` only while its Activity is resumed. Reader mode requests NfcA/B/F/V polling without `FLAG_READER_SKIP_NDEF_CHECK`, then reads the cached NDEF message and closes the `Ndef` technology connection. There is no NFC write or format operation and no Google Play URL intent filter.

Android documentation notes that Android 16 dispatches HTTP(S) NFC links through `ACTION_VIEW`; Android 17 presents an open-link notification before launching the link. Foreground Reader Mode avoids depending on that background link dispatch and only operates while this app is already foregrounded. NFC is an optional feature; NFC-less/disabled devices retain the existing Bluetooth path.

## Original APK comparison

The original APK declares NFC permission and an NDEF foreground-dispatch filter. `NFCManager.readNFC()` iterates well-known Text and URI records. It keys Text records by record ID but unconditionally assigns URI records the key `MAC`; callers then retrieve `MAC` and pass that string to connection checks. `UriRecord.parseWellKnown()` also truncates its suffix to a fixed 17 bytes. This static implementation does not align unambiguously with the screenshot showing a Play Store URI plus a separate text MAC. The new parser follows the supplied screenshot facts and standard NDEF record semantics, while requiring both records and failing closed.

## Validation status

Parser unit tests use synthetic NDEF records. No raw tag bytes, live NFC-to-Bluetooth address comparison, pairing, or hardware connection result is claimed until the user validates the new build on the PD221 and Android handset.
