# Phase 6 release results

Target: `v0.4.0-alpha.1`, versionName `0.4.0-alpha.1`, versionCode `5`, application ID `com.kimvuelle.media.pocketphoto`. Release uses the established signing certificate SHA-256 `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`.

## Hosted verification

- Source commit and tag target: `bd8be57a657a10ec427ca6bcba17fce6de697602`
- Main branch CI: [Run 46150247332](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46150247332) — passed.
- Tagged verification and publishing CI: [Run 46150604361](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46150604361) — both `Verify Android app` and `Publish signed release APK` jobs passed.
- Test counts: `:core:protocol:test` 35; `:core:bluetooth:testDebugUnitTest` 1; `:app:testDebugUnitTest` 25; all passed. Python tests: 9 passed; protocol fixtures: 4 passed.
- Android Lint: passed, 0 errors, 14 warnings and 1 hint.
- Debug and signed Release APK builds: passed. Release workflow verified the package, version/tag, non-debuggable manifest and pinned signing certificate before publication.

## Published Release

- [GitHub Pre-release v0.4.0-alpha.1](https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.4.0-alpha.1)
- [Download app-release.apk](https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.4.0-alpha.1/app-release.apk)
- [Download APK-VERIFICATION.txt](https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.4.0-alpha.1/APK-VERIFICATION.txt)
- Release APK SHA-256: `6a3bb0c5e84561dea98aa0d3fb047e683aa878406ae81ae70364277593a1c1a9`.
- Signing certificate SHA-256: `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`.
- Release asset size: 8,389,485 bytes. Release is marked pre-release; no existing tag or Release was overwritten.

The application ID change means this is a separate Android app: it cannot update the v0.3 package or inherit its app-private printer registrations. Android system pairing may remain, but this app requires Bluetooth permission and printer registration again. Existing historical release tags/APKs were preserved.

Live Bluetooth PUT stays disabled, physical print is unverified, and NFC-to-printer address matching must be validated on hardware. No instrumentation or physical hardware tests were run.
