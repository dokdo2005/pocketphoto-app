# Phase 7 Release 결과

## 배포 결과

- Commit: `f759ff285d2d18a10c70a1b767c9759c07cd4fc8`
- Tag: `v0.5.0-alpha.1` (Pre-release)
- Tag CI Run: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46156119963 — 성공
- Release: https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.5.0-alpha.1
- APK: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.5.0-alpha.1/app-release.apk
- Verification record: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.5.0-alpha.1/APK-VERIFICATION.txt
- Application ID: `com.kimvuelle.media.pocketphoto`
- Version: `0.5.0-alpha.1` (versionCode `6`)
- Release APK: 8,496,973 bytes; Manifest, version/tag, non-debuggable Release and pinned certificate checks passed in CI.
- APK SHA-256: `4e8c30e980107658cd62444d26a9068b04b520db5a75b96ca5dff87211fa0937`
- Signing certificate SHA-256: `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`
- v0.4.0-alpha.1 installations can update and retain registrations. v0.3.0-alpha.1 used another application ID; Android app-private data does not migrate from it, so re-register the printer when upgrading directly from v0.3.

GitHub Actions Release job validated the persistent signing configuration, built and verified the signed APK, refused overwriting an existing release, and published the Pre-release with `app-release.apk` and `APK-VERIFICATION.txt`. No email or Actions artifact upload was used.

Release Bluetooth PUT remains locked. No printer transfer or physical print was tested. Android instrumentation, first install, NFC pairing of an unregistered printer, and edited JPEG pixel output remain unverified on hardware.
