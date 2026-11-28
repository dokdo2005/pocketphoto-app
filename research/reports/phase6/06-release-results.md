# Phase 6 release results

Target: `v0.4.0-alpha.1`, versionName `0.4.0-alpha.1`, versionCode `5`, application ID `com.kimvuelle.media.pocketphoto`. Release uses the established signing certificate SHA-256 `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`.

Hosted verification and signed Release data are filled after the pushed commit's CI and signed APK publication. The application ID change means this is a separate Android app: it cannot update the v0.3 package or inherit its app-private printer registrations. Android system pairing may remain, but this app requires Bluetooth permission and printer registration again. Existing historical release tags/APKs are not modified.

Live Bluetooth PUT stays disabled, physical print is unverified, and NFC-to-printer address matching must be validated on hardware.
