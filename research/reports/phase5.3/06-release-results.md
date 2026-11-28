# Phase 5.3 Release 결과

목표 Release: `v0.3.0-alpha.1`; versionName `0.3.0-alpha.1`; versionCode `4`; applicationId `io.github.dokdo2005.pocketphoto`.

- 검증 commit: pending
- GitHub Actions Run: pending
- Release URL: pending
- APK URL: pending
- Release APK SHA-256: pending
- 인증서 SHA-256: 기존 고정 지문 `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14` (hosted APK 서명 검증 대기)
- Release manifest/tag/signature: pending
- Debug and signed Release build: local Debug PASS; hosted signed Release pending
- v0.2.0-alpha.2 same-certificate update compatibility: signer continuity is pinned; Android device install/registration retention has not been re-tested in this phase
- Physical PUT/photo output: not tested; paper unavailable; Phase 2B-2 remains BLOCKED

기존 Release나 태그는 덮어쓰지 않는다. Release에는 `app-release.apk`와 `APK-VERIFICATION.txt`만 올리고, 이메일/별도 Actions Artifact 기능은 추가하지 않는다.
