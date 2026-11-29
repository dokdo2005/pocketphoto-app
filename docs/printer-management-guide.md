# Printer management guide

## Add or reconnect a printer

Pair the PD221 in Android Bluetooth settings, grant the new Pocket Photo app's Nearby devices permission, and refresh paired devices. Select the candidate and run the explicitly approved compatibility registration checks. A verified registration can be selected automatically on later launches and reconnected. NFC can select a bonded registered printer when the app is open; an unregistered candidate still needs the registration checks.

## Printer information

Open Printer information and approve a single refresh when prompted. There is no automatic polling or retry. Current reads are marked separately from cached readings and include an observation time. The general printer screen shows model, connection state, raw battery reading, printer-reported print count, and printer status. Firmware, TMD, and MICOM remain available only in advanced diagnostics and diagnostic exports for compatibility analysis; the general printer screen does not display them. Battery is displayed as a raw integer because the physical unit is not confirmed. Status 0 means only that no error was reported; it does not mean paper is present or the printer is ready. Firmware update functionality is not part of the development roadmap.

## Manage registrations

Rename a printer locally, select it, make it the default, reconnect/disconnect, revalidate, or unregister it. Unregistering removes this app's record but leaves Android Bluetooth pairing in place. Use Android Bluetooth settings separately to remove pairing.

## Package identity change

Version 0.4 uses `com.kimvuelle.media.pocketphoto` and installs as a distinct application from v0.3. Android does not transfer its app-private preferences to this new package; printer registrations must be created again. The existing system Bluetooth bond may remain. Grant the new app permission and confirm the printer again.

## Safety

NFC and Bluetooth connection do not print. NFC tags can be cloned and provide only a candidate Bluetooth address. Actual Bluetooth PUT remains locked in Release. A future print action continues to require its separate explicit approval; transfer acceptance is not proof of physical output.
