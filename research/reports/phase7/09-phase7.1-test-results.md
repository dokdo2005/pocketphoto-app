# Phase 7.1 테스트 결과

## 로컬 검증

수행 명령:

```text
./gradlew --no-daemon :core:protocol:test :core:bluetooth:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug
python3 -m unittest discover -s research/protocol/tools/tests -v
python3 research/protocol/tools/validate_fixtures.py
bash scripts/verify-apk.sh --apk app/build/outputs/apk/debug/app-debug.apk --expected-version-name 0.5.0-alpha.2 --expected-version-code 7
```

- `core:protocol`: 35 passed, 0 failed.
- `core:bluetooth`: 1 passed, 0 failed.
- `app`: 32 passed, 0 failed. `ThemeChoiceTest` covers system-theme precedence and manual Light/Dark selection.
- Python protocol tools: 9 passed.
- Protocol fixtures: 4 passed.
- Android Lint: 0 errors, 18 warnings, 2 hints. Warnings are existing dependency-version/KTX recommendations; no dependency was added for icons.
- `assembleDebug`: passed.
- APK verification: PASS; applicationId `com.kimvuelle.media.pocketphoto`, versionName `0.5.0-alpha.2`, versionCode `7`, minSdk 26, targetSdk 36, debuggable `true`.
- Debug APK SHA-256: `805f56aa5e5387b9a725edf9bdb7e7b1e78bb2e77aaceab9646728a8c1497dcd`.
- Debug certificate SHA-256: `69980dfef98cce307d615a7d4bc95150c0cbfab8d2f94e0ae5524c1d4b86ee8e`; this is the local debug certificate, not the fixed release certificate.

The prior enum preference values remain `SYSTEM`, `LIGHT`, and `DARK`, so stored theme settings are retained. Switch persistence and system theme observation use the existing activity preferences and `isSystemInDarkTheme()` path. Automated JVM tests verify the theme selection mapping, not Android UI rendering. No emulator/device was attached for visual or TalkBack testing.

GitHub CI and the fixed-signature Release run will be added after publication. The established release certificate fingerprint remains `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`.
