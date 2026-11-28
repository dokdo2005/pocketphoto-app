# Phase 7.2 — UI, photo editor, and print preview

## Scope

This report combines the Phase 7.2 home/printer/settings refresh with the requested editor and print-preview improvements. It retains the Korean and English resources, Material 3, the pink accent, existing theme and printer storage, Bluetooth/NFC behavior, fixed signing policy, and the Release policy that disables real Bluetooth PUT. No paper-inventory estimate or automatic print was added.

## UI changes

- Home now uses a compact, tappable printer status card, photo-first welcome content, a tappable empty-photo target, and gallery/photo icons.
- Printer management now presents registered printers and user-friendly connection/verification labels, per-printer info, refresh, connect/disconnect, default selection, rename, revalidate, and unregister confirmation.
- Settings are grouped into screen, connection, and app-information sections; theme switches, language selection, NFC, permissions and Bluetooth settings are available.
- Transparent system bars follow the app's light/dark theme. The editor and print preview hide the bottom NavigationBar.
- The editor uses a 50:76 viewport, pinch/drag crop gestures, rotate/flip actions, tool selection, one adjustment slider at a time, accessibility sliders, reset, fixed completion action, and exit confirmation when edits are unsaved.
- Print preview displays the generated JPEG, target printer and connection, one copy, 50×76 mm, expandable file details, edit-again action, and a fixed disabled print action explaining that Release Bluetooth transfer is locked.

## Image path investigation and changes

The default edit state is `FILL_PAPER`, while the previous reuse check treated that default as unedited. This could let a baseline JPEG skip crop/rendering and make the selected paper-fill mode ineffective. Direct reuse is now limited to a neutral `ORIGINAL_ASPECT` edit when the prepared source is a baseline JPEG and EXIF orientation is 1. Fill and full-fit now render a target 50:76 JPEG. Full-fit preserves the full photo and adds white margins. EXIF orientation is applied before crop; rotation/flip and adjustments are applied by the existing renderer. The preview is decoded from the generated transmission file.

Direct source JPEG reuse remains available for a baseline JPEG only when no pixel transform is requested and the source orientation is already normalized. The generated preview and transfer continue to reference the same `PreparedImage` file. Reset restores the default paper-fill edit state.

## Tests and validation

- JVM tests cover bounded crop geometry, 50:76 output sizing, the full-fit output ratio, and the strict source-JPEG reuse gate.
- Android instrumentation tests were added for fill/full-fit output ratios and white margins, EXIF orientation, and rotate/flip/crop rendering. The test APK compiles locally; no Android device was attached to run instrumentation tests in this environment.
- Local protocol Python tests and fixture validation are recorded in `05-test-results.md`; final build and APK verification results are recorded in `06-release-results.md` after release validation.

## Unverified

- No real printer PUT, paper output, print quality, paper edge behavior, or printer-internal crop behavior was tested. 50:76 is the intended image ratio and preview guide, not a claim about printable area.
- No physical-device visual, accessibility, font-scale, gesture-navigation, or three-button-navigation review was performed here.
- Android instrumentation test cases were compiled but not executed on hardware/emulator.
