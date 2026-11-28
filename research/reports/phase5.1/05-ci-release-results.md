# Phase 5.1 로컬 CI 및 Release 상태

## 로컬 검증

- Gradle: `:core:protocol:test`, `:core:bluetooth:testDebugUnitTest`, `:app:testDebugUnitTest`, `lintDebug`, `assembleDebug` 모두 성공.
- 테스트: protocol 28, bluetooth 1, app 14 — 총 43개, 실패/오류/skip 0.
- Python protocol tools: 9개 통과.
- fixture validator: 4개 fixture 통과.
- Lint: 0 errors, 18 warnings(분류는 `03-lint-review.md`).
- APK Manifest: `io.github.dokdo2005.pocketphoto`, versionCode 2, versionName `0.2.0-alpha.1`, minSdk 26, targetSdk 36. permissions 및 서명 검증 성공.
- Debug APK SHA-256: `2b8bb0e6151938ce5530c7bbead2a0256e9caad6d8005260b0c2c0cc5cd9017b`.
- Debug signing certificate SHA-256: `69980dfef98cce307d615a7d4bc95150c0cbfab8d2f94e0ae5524c1d4b86ee8e`.
- 로컬 경로: `app/build/outputs/apk/debug/app-debug.apk` (저장소 Release가 아님).

## GitHub 결과

이 변경의 GitHub Actions 실행 URL과 검증 commit은 아직 없다. 로컬 검증을 마쳤지만 push/Actions 실행 전이다. CI가 성공하기 전 GitHub Release APK 확보로 간주하지 않는다. workflow에는 이메일 전송 및 임의 보고서 artifact 정책이 없다.

`v0.2.0-alpha.1` Release는 고정 서명 keys 등록 및 GitHub CI 확인 후에만 배포할 수 있다. 현재 조건으로 tag를 만들지 않았다. Release에는 signed APK verification report, APK SHA, certificate SHA-256, 변경 및 하드웨어 미검증 범위를 포함할 예정이다.
