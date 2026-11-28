# Phase 3.1 — 코드 검토 및 빌드 안정화

상태: 로컬 검증 통과. 변경분의 GitHub Actions 실행 및 검증된 APK Artifact 확보 전에는 실기기 검증 준비 완료로 판정하지 않는다.

Phase 3 main 커밋 `19bdbe2dd9f1c822568badf884743050ddce2620`의 Actions 실행은 SDK 준비 단계에서 실패했다. `android-actions/setup-android@v3`가 제거된 `tools` SDK package를 설치하려다 실패해 테스트, lint, APK 빌드는 하나도 실행되지 않았다. Phase 3.1에서는 Android SDK setup action을 수정하고, test/lint 결과 및 failure diagnostics 업로드, Gradle Wrapper JAR 검사, APK manifest/signature/SHA-256 확인, concurrency 제어를 추가한다.

Gradle/AGP/Kotlin/AndroidX 버전은 공식 release/compatibility 문서와 실제 로컬 빌드 결과로 검증하며, 최근 버전이라는 이유만으로 바꾸지 않는다. 로컬 CI 결과, Action run URL, test counts, lint, APK 정보와 hash는 02–04 보고서에 실행 사실만 기록한다.

로컬 검증은 JDK 17, Gradle 9.3.1, AGP 9.1.1에서 성공했다. `core:protocol` 23개, `core:bluetooth` 1개, `app` 1개 단위 테스트가 통과했고 Python 도구 테스트 9개와 fixture 3개 검사도 통과했다. `lintDebug`와 `assembleDebug`, APK 매니페스트/서명 검증도 성공했다. Lifecycle 2.11.1은 실제 AAR metadata 검사에서 compileSdk 37을 요구해 compileSdk 36을 유지하기 위해 2.10.0으로 조정했다. 상세 결과와 SHA-256은 02–04에 기록한다.
