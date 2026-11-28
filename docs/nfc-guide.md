# NFC tag guide

Keep Pocket Photo open and scan the PD221's NFC tag. Reader Mode is active only while the app is in the foreground. The app checks for the exact original Pocket Photo app URI and one standard NDEF Text record containing a valid Bluetooth address. It compares the address privately with Android's paired printers and this app's registrations; it does not display or export the address or tag UID.

A matching verified registration can be selected and connected. A paired but unverified device needs the normal user-approved compatibility check. For an unpaired address, tap **Request Bluetooth pairing** and approve the Android system prompt; then refresh the paired list and register the printer. NFC alone never verifies the product or sends a manufacturer command.

The tag is read-only in this app. NFC scanning does not send image data or print. Release keeps live Bluetooth PUT disabled. If NFC is unsupported or switched off, pair/select the printer using Android Bluetooth settings and continue with the ordinary Bluetooth workflow.

The current tag evidence comes from an NFC Tools screenshot rather than raw NDEF bytes. The actual address and UID are not stored in this guide. Real handset-to-PD221 NFC matching still requires hardware validation.
