# Phase 7 검증 결과

## 로컬 실행

실행 명령:

```text
./gradlew --no-daemon :core:protocol:test :core:bluetooth:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug
```

- Kotlin/JVM/Android unit tests: `:core:protocol:test` 35, `:core:bluetooth:testDebugUnitTest` 1, `:app:testDebugUnitTest` 30 — 전체 통과.
- 신규 `PhotoEditMathTest`: 5개 추가, 전체 app 단위 테스트 30개에서 통과.
- Python protocol tool tests: 9개 통과.
- Protocol fixtures: 4개 통과.
- `lintDebug`: 통과, 오류 0개, 경고 18개, 힌트 2개. 경고에는 dependency 최신 버전 권고와 기존/신규 KTX 권고가 포함되며 라이브러리를 제안만으로 올리지 않았다.
- `assembleDebug`: 통과.
- Debug APK 검증: applicationId `com.kimvuelle.media.pocketphoto`, versionName `0.5.0-alpha.1`, versionCode `6`, minSdk 26, targetSdk 36, debuggable `true`; Manifest/signature verifier PASS. Debug 인증서이며 Release 키가 아니다.
- Debug APK SHA-256: `9080595e308c9abb0507f5eb9e693d78b747fe8580996d05fdce9286d4cc72c9`.

Android 계측 테스트는 `adb devices -l` 결과 연결 기기가 없고 현재 저장소에 AndroidX instrumentation runner 설정도 없어 추가하지 않았고 실행하지 않았다. JVM 테스트는 crop geometry, paper ratio, rotation axis, bounds, fit modes와 reset을 확인하지만 Android Bitmap decoder/ColorMatrix 및 렌더 전후 픽셀 일치까지 검증하지 않는다. 사용자 실기기 NFC/Bluetooth 재검증 및 실제 출력도 수행하지 않았다.

## GitHub Actions

- 대상 commit: `f759ff285d2d18a10c70a1b767c9759c07cd4fc8`
- main CI Run 16: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46155768476 — 성공.
- Release tag CI Run 17: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46156119963 — 성공.
- 두 Run에서 Python 도구 테스트, 프로토콜 Fixture, Kotlin/JVM·Android 단위 테스트, Lint, Debug APK 빌드 및 Manifest/서명 검증이 성공했다.
- 테스트 수는 로컬 결과와 동일: protocol 35, bluetooth 1, app 30 (전체 66); Python 9; Fixture 4.
- Release job에서 고정 서명 설정, Release APK 빌드, applicationId/version/tag/certificate 검증, GitHub Pre-release 게시가 모두 성공했다.

로컬에는 Release 서명 secret이 없어 실제 서명 Release 빌드는 GitHub Actions에서만 수행했다.
