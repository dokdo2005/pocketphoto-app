# Phase 7.2 — Local verification results

Validation was run locally before using GitHub Actions, to conserve Actions runs.

- `:core:protocol:test`: 35 tests, passed.
- `:core:bluetooth:testDebugUnitTest`: 1 test, passed.
- `:app:testDebugUnitTest`: 33 tests, passed.
- Python protocol-tool tests: 9 passed.
- Protocol fixture validation: 4 fixtures passed.
- `lintDebug`: passed; 0 errors, 54 warnings, 2 hints. Warnings were not suppressed or converted to success; existing and informational recommendations remain visible in the generated lint report.
- `:app:assembleDebugAndroidTest`: passed; instrumentation test APK compiled.
- `assembleDebug`: passed.
- Debug APK verifier: passed for application ID `com.kimvuelle.media.pocketphoto`, version `0.5.0-alpha.3`, versionCode `8`, minSdk 26, targetSdk 36, debuggable true. The APK uses the debug certificate, as expected for a local debug build; this is not the fixed Release signature.
- Debug APK SHA-256: `ed2d33a6d46c1a5122ccb5f57e2be6a28da191a59795f46a8141ab5a14b159e1`.

Instrumentation tests were not executed: `adb devices -l` returned no attached device or emulator. Compose visual/accessibility checks were not performed on a device. Release signing will be verified by the tag workflow, where repository signing secrets are available.
