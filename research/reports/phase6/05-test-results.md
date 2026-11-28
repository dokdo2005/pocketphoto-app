# Phase 6 test results

## Local verification

Local verification on the Phase 6 implementation passed:

| Check | Result |
|---|---|
| `:core:protocol:test` | 35 tests; 0 failures/errors/skips |
| `:core:bluetooth:testDebugUnitTest` | 1 test; 0 failures/errors/skips |
| `:app:testDebugUnitTest` | 25 tests; 0 failures/errors/skips |
| Python protocol tool tests | 9 passed |
| Protocol fixture validator | 4 fixtures passed |
| `lintDebug` | PASS; 0 errors, 14 warnings, 1 hint |
| `assembleDebug` | PASS |
| Debug APK manifest/signature verification | PASS; `com.kimvuelle.media.pocketphoto`, `0.4.0-alpha.1` / code 5, `debuggable=true` |

Debug APK SHA-256: `5727947c7e3cfda15faeadfd0aa4128912594ddd687c8dad9d6825c17ea2aef1`. It is signed by the Android Debug certificate and is not a Release build. Lint warnings are advisory dependency-version and existing KTX recommendations; no dependency was upgraded merely to silence version suggestions.

The successful command was `./gradlew --no-daemon :core:protocol:test :core:bluetooth:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug --stacktrace`. The verifier also confirmed NFC permission is present and no broad network/storage permission was introduced.

## Hardware scope

No NFC scan, Android Bluetooth pairing, live SPP query, Bluetooth OBEX PUT, or physical print was performed by this build environment. NFC parser tests use synthetic data. User hardware verification should confirm that the privately parsed tag address equals the PD221's bonded address, then verify select/reconnect behavior. Live PUT remains disabled in Release. Hosted CI is pending the pushed commit and is reported in `06-release-results.md`.
