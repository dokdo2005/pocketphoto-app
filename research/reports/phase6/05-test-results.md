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

## Hosted CI

The pushed source commit `bd8be57a657a10ec427ca6bcba17fce6de697602` passed [main CI Run 46150247332](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46150247332) and [tagged Release Run 46150604361](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46150604361). The tagged run passed all three Android test modules, Python/fixture checks, Lint, Debug APK assembly/verification, fixed-key Release assembly and Release APK package/version/signature verification. The Release APK was published only after these checks passed; its SHA-256 and certificate fingerprint are in `06-release-results.md`.

## Hardware scope

No NFC scan, Android Bluetooth pairing, live SPP query, Bluetooth OBEX PUT, or physical print was performed by this build environment. NFC parser tests use synthetic data. User hardware verification should confirm that the privately parsed tag address equals the PD221's bonded address, then verify select/reconnect behavior. Live PUT remains disabled in Release. Hosted CI and Release results are reported in `06-release-results.md`.
