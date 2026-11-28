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
- 두 Run 모두 main push라 Release job은 skip됐다. 최종 workflow CI debug APK SHA-256은 `2365fc22c3d884e0029f9108680a3af5a1e6cb843b393d1cafdff743d31e7855`. APK는 Actions artifact로 보존되지 않았으며, Release APK 다운로드 경로는 아직 없다. 로컬 APK는 `app/build/outputs/apk/debug/app-debug.apk`에 있다.
- workflow에는 이메일 전송 및 임의 보고서 artifact 정책이 없다.

`v0.2.0-alpha.1` Release는 네 개의 고정 서명 secrets와 `RELEASE_CERT_SHA256` repository variable을 등록한 뒤 tag를 만들어 배포할 수 있다. 등록 여부는 도구에서 확인할 수 없으므로 아직 tag를 만들지 않았다. Release workflow는 manifest/version/tag를 비교하고 debuggable APK, 기존 Release 덮어쓰기, pin과 다른 인증서를 거부한다. Release에는 서명된 APK, verification report, APK SHA 및 certificate SHA-256, 변경과 하드웨어 미검증 범위를 포함한다. 별도 Actions Artifact 업로드는 없다.
