# Phase 3.1 — GitHub Actions 결과

## 기존 Phase 3 실행

- Commit: `19bdbe2dd9f1c822568badf884743050ddce2620`
- Run: [Android CI #1](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46118113409)
- Result: failure at `android-actions/setup-android@v3`; requested legacy SDK package `tools` was unavailable.
- Tests, Lint, and APK build: skipped. No Artifact was produced.

## Phase 3.1 로컬 실행

- Branch: `main` (아직 수정 전 원격과 같은 기반 commit)
- Local command: `./gradlew --no-daemon clean :core:protocol:test :core:bluetooth:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
- Result: `BUILD SUCCESSFUL`; 23 protocol, 1 Bluetooth, 1 app unit tests pass.
- Python protocol tooling: 9 tests pass; 3 fixture validations pass.
- Lint: `lintDebug` success, zero errors; informational/recommendation warnings remain in `app/build/reports/lint-results-debug.html`.
- APK: `app/build/outputs/apk/debug/app-debug.apk`; applicationId `io.github.dokdo2005.pocketphoto`, minSdk 26, targetSdk 36.
- Signature: `apksigner verify --verbose --print-certs` success (debug signer, APK v2).
- SHA-256: `836fbc525999f77890ae7e3566b65042bf6fc8dceaa855c88af4c74a3b766e4e`.

## Phase 3.1 GitHub Actions 실행

수정된 workflow를 원격에 반영한 뒤 실행하고 run URL, 검증 commit SHA, job 결과, artifact URL/name 및 업로드 APK digest를 추가한다. 이 기록과 다운로드 가능한 APK를 확보하기 전에는 실기기 준비 완료로 판정하지 않는다.
