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

서명 Release 빌드/Manifest/고정 인증서 검증은 태그 GitHub CI 통과 후 이 문서와 `06-release-results.md`에 기록한다. 로컬에는 Release 서명 secret이 없다.
