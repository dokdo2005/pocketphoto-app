# Phase 7.2 — Release results

- Commit: `b730f838edfd80b5cb10f0fead702bafeb4b1355`
- Main verification: [GitHub Actions #22](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46162682600) — success.
- Tag and Release verification: [GitHub Actions #23](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46163092952) — success.
- Tag: `v0.5.0-alpha.3` (GitHub Pre-release).
- Release: https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.5.0-alpha.3
- APK: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.5.0-alpha.3/app-release.apk
- Verification record: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.5.0-alpha.3/APK-VERIFICATION.txt
- Application ID: `com.kimvuelle.media.pocketphoto`.
- Version: `0.5.0-alpha.3`, versionCode `8`.
- Manifest and Release checks: PASS; application ID, version/tag, versionCode, non-debuggable Release, and pinned certificate validated by the workflow.
- Release APK size: 8,581,597 bytes.
- Release APK SHA-256: `8d03ef283c3708ca9acb4406048a417b0248448d1b361de725f89df89cd55751`.
- Signing certificate SHA-256: `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14` (unchanged).
- The release assets are `app-release.apk` and `APK-VERIFICATION.txt`. No email or Actions artifact was added.

Actual Bluetooth PUT remains locked in Release. No image was sent to a printer; paper fit/edge behavior, physical output, print quality, and completion status remain hardware-unverified. The Android instrumentation APK compiled, but its tests did not execute because no device/emulator was attached. Visual and accessibility checks on Android hardware remain outstanding.
