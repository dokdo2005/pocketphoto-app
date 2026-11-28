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

## GitHub CI 및 배포

- 코드 commit: `4719547b2d85985f39042060b19b46672c48d763`.
- main CI: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46158819183 — 성공.
- v0.5.0-alpha.2 Release CI: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46159286922 — 검증 및 서명 Release job 성공.
- Pre-release: https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.5.0-alpha.2.
- APK: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.5.0-alpha.2/app-release.apk.
- APK 검증 기록: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.5.0-alpha.2/APK-VERIFICATION.txt.
- Release APK: 8,503,109 bytes; applicationId `com.kimvuelle.media.pocketphoto`, versionName `0.5.0-alpha.2`, versionCode `7`; Manifest, version/tag, non-debuggable Release 및 서명 검증 통과.
- Release APK SHA-256: `ee35875bb46874f57020cdeec3123e520a42c9816df8a91c4bef82b029a3877a`.
- 고정 서명 인증서 SHA-256: `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`.

v0.5.0-alpha.1 사용자는 앱 설정과 프린터 등록 정보를 유지한 채 업데이트 설치할 수 있다. 실제 기기의 스위치 동작·화면 렌더링·TalkBack 및 시스템 내비게이션 영역 확인은 실기기 검증이 남아 있다. Release 실제 Bluetooth PUT 및 물리 인쇄 정책에는 변경이 없다.
