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

- Phase 5.1 구현 검증 commit: `0b41b32ae3f2de367bd8dbdc0a4fb8fac790c8db`.
- 구현 CI: [run 46129101404](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46129101404) — 성공.
- Release 검증 workflow 변경 commit: `46f2e8c39edf9440dd1390e5692a6f1144a6bae9`.
- 최종 verifier/workflow CI: [run 46130577918](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46130577918) — 성공. Debug APK Manifest/version/signature 확인도 성공했다.
- Python 테스트, fixture 검사, Gradle 테스트, lint, debug APK 빌드, Manifest/서명 검증 단계 모두 성공.
- CI 테스트 수: protocol 28, bluetooth 1, app 14 — 총 43개, 실패/오류/skip 0.
- CI APK SHA-256: `b449874d0c7f3f54718d5f3b8d6f4b129e122d12048b583d4a9a60d581261b39`.
- 이전 구현 CI runner Debug 인증서 SHA-256: `de4f9adfa94db9f8f1ce5ef0cc781caeda5703c431acc33341a86d096a758634`. 최종 workflow CI runner Debug 인증서 SHA-256: `55a0e2663e88997cc419f7847de34f5fb707ac00f1523ceb5d6cc64555a13aec`.
- Tag workflow_dispatch 실행: [run 46131768781](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46131768781) — 성공. `Verify Android app` 및 `Publish signed release APK` 모두 성공.
- CI 테스트 수: protocol 28, bluetooth 1, app 14 — 총 43개, 실패/오류/skip 0. Python protocol tools 9개 및 fixture 4개 통과. Android Lint 성공(오류 0, 경고 내용은 Lint 보고서 참조). Debug APK 빌드와 Manifest/서명 검증 성공.
- Release tag 대상 commit: `7f80bdadc13cf0ced6638d5be95c5c0320efdd3e`.
- Release URL: https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.2.0-alpha.1
- APK: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.2.0-alpha.1/app-release.apk
- Verification report: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.2.0-alpha.1/APK-VERIFICATION.txt
- Release APK SHA-256: `a0ffeba12c48d2d3704f0ea582472448946ab08f062f3a5d9597b0921191e02e`.
- Release signing certificate SHA-256: `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14` (repository variable pin matched).
- Release Manifest/version/tag verification passed: applicationId `io.github.dokdo2005.pocketphoto`, versionName `0.2.0-alpha.1`, versionCode `2`, expected tag `v0.2.0-alpha.1`; signed, non-debuggable APK.
- workflow에는 이메일 전송 및 별도 Actions Artifact 업로드가 없다. APK와 검증 기록은 GitHub Release assets에 게시됐다.

v0.1.0-alpha.1은 임시 Debug 인증서로 서명되어 있어 이번 고정 서명 Release 설치 시 앱 제거 후 재설치가 필요할 수 있다. 실제 Bluetooth PUT 및 실기기 출력은 수행하지 않았고 검증되지 않았다.
