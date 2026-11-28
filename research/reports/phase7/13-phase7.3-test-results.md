# Phase 7.3 — UI stabilization and local test results

## Changes

- The editor allocates preview and controls relative to available height. Its scrollable control panel stays separate from the fixed Done button, so crop, zoom, pan and adjustment controls remain reachable on compact displays and with larger text.
- Crop modes are horizontal icon chips for paper fill, full-image fit, original ratio and custom crop. Rotation and both flip actions have labels below their icons; crop, brightness, contrast and saturation share the same labeled icon-button treatment.
- The 50:76 paper-ratio note sits outside the photo. The visible photo boundary follows the currently generated JPEG's dimensions, including original-aspect output. Pinch/drag, accessibility sliders, edit confirmation and hidden bottom app navigation remain.
- NFC state now distinguishes unsupported hardware, Android NFC disabled, app NFC paused, reader waiting, tag reading/match, pairing request, invalid tag and read failure. Active Reader Mode shows waiting feedback in place of a generic NFC connect button. The printer screen no longer has a duplicate advanced-diagnostics entry; diagnostics are in Settings.
- Home and printer connection states consistently use primary, tertiary and error colors. Last connection time occupies a separate row. Settings icons share 24 dp sizing and 12 dp spacing; the theme, NFC and diagnostics icons were refreshed. Preference formats were unchanged.
- No Bluetooth or NFC protocol, registration storage, image render/reuse, paper-estimate or actual PUT behavior was changed. Release PUT remains disabled.

## Lint review

| Stage | Warnings | Hints | Result |
|---|---:|---:|---|
| Phase 7.1 baseline | 18 | 2 | Existing dependency/KTX recommendations |
| Phase 7.2 | 54 | 2 | 33 unreferenced legacy strings plus 3 AndroidX test dependency update recommendations raised the warning count by 36 |
| Phase 7.3 | 21 | 2 | The 33 unreferenced string warnings were removed; 3 test dependency update recommendations remain in addition to the prior recommendations |

Phase 7.3 warning categories: 3 Android Gradle/Gradle version suggestions, 6 dependency update suggestions, 4 Kotlin/coroutines version suggestions, and 8 KTX migration suggestions. The remaining 3 test dependency suggestions are informational; no compatibility issue was reported by compilation or tests. No lint suppression or dependency upgrade was introduced to reduce the count. Current Lint result: 0 errors, 21 warnings, 2 hints.

## Local verification

- `:core:protocol:test`: 35 passed.
- `:core:bluetooth:testDebugUnitTest`: 1 passed.
- `:app:testDebugUnitTest`: 33 passed.
- Android instrumentation on Pixel XL API 30 AVD: 2 passed, 0 failed, 0 skipped. Covers fill/full-fit output ratio and white margins, EXIF orientation, and rotated/flipped crop rendering. This was an emulator run, not a PD221 hardware check.
- Python protocol tools: 9 passed.
- Protocol fixture validator: 4 fixtures passed.
- `lintDebug`: passed; 0 errors, 21 warnings, 2 hints.
- `:app:assembleDebugAndroidTest` and `assembleDebug`: passed.
- Debug APK verification: PASS; `com.kimvuelle.media.pocketphoto`, version `0.5.0-alpha.4`, versionCode `9`, minSdk 26, targetSdk 36, debuggable true.
- Local debug APK SHA-256: `f4c83821d0520e2af7672f4a514a382f5079b47c847bfa64f134c2d2d409b50e`.

The emulator test validates local image decoding/rendering only. Visual review on a phone, TalkBack/accessibility walkthrough, NFC hardware behavior, PD221 connection, actual Bluetooth PUT and physical printing were not performed.
