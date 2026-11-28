# Original APK NFC static analysis

The original APK declares `android.permission.NFC` and `NFCManager` installs a foreground NDEF dispatch filter and an NfcA technology list. `enable()`/`disable()` wrap `NfcAdapter.enableForegroundDispatch()`/`disableForegroundDispatch()`.

`NFCManager.readNFC()` reads `EXTRA_ID` and `EXTRA_NDEF_MESSAGES`, loops through every message and record, parses only TNF well-known Text and URI records, stores Text records by record ID, then stores each URI record under the literal map key `MAC`. `SettingSubMenuActivity` and `PocketPhotoActivity` retrieve `MAC` and pass it to their connection checks. This keying is ambiguous when a message contains both URI and Text records; source does not consistently establish that the text address is what the callers consume. `UriRecord.parseWellKnown()` copies only payload bytes 1–17, truncating longer URIs. `TextRecord.parse()` decodes the status byte's UTF flag and language length but does not bounds-check or validate the language. The static code's assumptions do not safely authenticate an address.

In the photo view, a selected photo and an idle Bluetooth manager allow a tag match to either open print activity for the already-connected matching address or call `checkConnectDevice(address)`. The settings flow requests device info for the same connected address or calls `checkConnectDevice`. Settings menu handling excludes various active operations. The print path is conditional on an existing selected photo and device state; the original behavior is not copied as an automatic print action.

The delivered app uses public Android reader mode and stricter standard NDEF parsing. The screenshot-derived tag facts and original source disagree/leave gaps; see `08-nfc-tag-analysis.md`. No raw bytes or actual address/UID are persisted.

Source anchors: `research/decompiled/jadx/sources/com/lge/media/lgpocketphoto/nfc/NFCManager.java`, `TextRecord.java`, `UriRecord.java`, `PocketPhotoActivity.java`, and `SettingSubMenuActivity.java`; original resources/manifest at `research/decompiled/jadx/resources/AndroidManifest.xml`.
