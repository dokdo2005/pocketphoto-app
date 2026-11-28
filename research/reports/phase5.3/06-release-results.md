# Phase 5.3 Release 결과

목표 Release: `v0.3.0-alpha.1`; versionName `0.3.0-alpha.1`; versionCode `4`; applicationId `io.github.dokdo2005.pocketphoto`.

- 검증 및 태그 대상 commit: `a234e0b8c37d1e804de433a2f3b9fc82feb20107`
- Main CI Run: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46139744689 (success)
- Tag/Release CI Run: https://github.com/dokdo2005/pocketphoto-app/actions/runs/46140073335 (success)
- Release URL: https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.3.0-alpha.1
- APK URL: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.3.0-alpha.1/app-release.apk
- Verification record: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.3.0-alpha.1/APK-VERIFICATION.txt
- Release APK SHA-256: `5e9b7a006182fc1b351d47792146e0af8c650feb8927503c818b0764334a3a60`
- `APK-VERIFICATION.txt` asset SHA-256: `9cc3de779a62deb13ef45782be5d452b9a37c022189be9b0520afbca73166a96`
- 인증서 SHA-256: 기존 고정 지문 `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14` (hosted APK와 일치)
- Release manifest/tag/signature: PASS — `io.github.dokdo2005.pocketphoto`, `0.3.0-alpha.1` / code 4, tag 일치, `debuggable=false`, 서명 검증 PASS
- Debug build: local PASS, Debug APK SHA-256 `0ce59919ee6296875d86d851c36445d6f6954642a46c619284dcc63e2621bce6`
- Signed Release build: hosted `assembleRelease` PASS
- v0.2.0-alpha.2 same-certificate update compatibility: signer continuity is pinned; Android device install/registration retention has not been re-tested in this phase
- Physical PUT/photo output: not tested; paper unavailable; Phase 2B-2 remains BLOCKED

기존 Release나 태그는 덮어쓰지 않았다. Release에는 `app-release.apk`와 `APK-VERIFICATION.txt`만 올렸고, 이메일/별도 Actions Artifact 기능은 추가하지 않았다.
