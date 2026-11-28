# Phase 7.3 — Release verification

## Release

- Tag: `v0.5.0-alpha.4` (GitHub Pre-release)
- Commit: `8f1d4340dfbf6eb2b6218a44c9bb3bb321b73860`
- Application ID: `com.kimvuelle.media.pocketphoto`
- Version: `0.5.0-alpha.4` (`versionCode` 9)
- `debuggable`: false
- Fixed signing certificate SHA-256: `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`
- Release APK SHA-256: `42d99c4c8e333c9f0e473460a5fc2863ad4472dd1059364bb1ba0122b3275ce7`
- Release: https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.5.0-alpha.4
- APK: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.5.0-alpha.4/app-release.apk
- Verification record: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.5.0-alpha.4/APK-VERIFICATION.txt

## CI

- Main push run: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46165829997 — success.
- Tagged release run: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46166244466 — success, including signed Release APK build, verification and upload.
- `:core:protocol:test`: 35 passed.
- `:core:bluetooth:testDebugUnitTest`: 1 passed.
- `:app:testDebugUnitTest`: 33 passed.
- Python protocol tools: 9 passed; fixture validation: 4 passed.
- Android Lint: passed, 0 errors, 21 warnings and 2 hints.
- Android instrumentation APK compilation and Debug APK build: passed in CI.
- Emulator instrumentation execution: 2 passed, 0 failures, 0 skipped (Pixel XL API 30 AVD; local run).
- Release manifest and fixed signing certificate validation: passed.

## Lint comparison

Phase 7.1 had 18 warnings and 2 hints. Phase 7.2 had 54 warnings and 2 hints. Review attributed the increase of 36 to 33 unused legacy string resources and 3 AndroidX test dependency update recommendations. Phase 7.3 removed the 33 unused resources without adding suppressions or changing dependency versions; the final result is 21 warnings and 2 hints. The remaining recommendations are documented in [13-phase7.3-test-results.md](13-phase7.3-test-results.md).

## Scope and remaining verification

The editor and UI improvements preserve the existing photo registration/settings formats. Bluetooth and NFC protocol code was not changed. Release Bluetooth PUT remains locked. This work does not claim physical print verification. Emulator rendering tests passed, but an on-device visual and accessibility walkthrough, NFC hardware validation, PD221 behavior, and physical printing remain unverified.
