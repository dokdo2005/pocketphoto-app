# Printer management implementation

The app exposes registered printers with custom local name, Bluetooth name, user-confirmed model, profile, protocol/print validation, last connection time and default selection. The existing preference file/key and 13-field Base64 record format stay unchanged. A selection change isolates cached device information by Bluetooth identity. The default is represented by the store's last-printer ID; choosing one clears the former record's `lastUsed` marker.

Actions include selecting/defaulting, rename, manually connect/disconnect, one-pass revalidation, unregister, Android Bluetooth settings, and advanced diagnostics. Unregister deletes only this app's registration; it does not unpair Android Bluetooth. An Android pairing removal is reconciled on refresh and removes stale app registration.

Device info carries an observation timestamp and current-versus-cached label. Refresh repeats only after the explicit consent dialog. No polling is performed. Status/battery/firmware fields do not claim readiness or print success. Profile capability metadata differentiates observed read-only device-info support from unverified settings and firmware support and untested print validation.

The application ID migration means v0.3.0 and v0.4.0 have separate app sandboxes. This app cannot and does not read the prior package's preferences. Users must install the new app, grant Bluetooth permission and register the paired printer again.
