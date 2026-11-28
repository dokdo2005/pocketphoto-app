# Phase 5.1 Final Release 사전검증

## 적용

- Debug build 문구를 signed Release로 바꾸고 Release 본문에 기능, 실제 PUT 잠금, 출력 미검증, v0.1 재설치 가능성 및 이후 고정 키 재사용을 명시했다.
- 범용 APK 검증 스크립트가 applicationId, versionName, versionCode, tag, 서명 결과, SHA-256 및 Bluetooth 권한을 확인한다. Release APK의 debuggable 표시를 거부한다.
- Release 서명 지문은 repository variable `RELEASE_CERT_SHA256`로 pinning하며, APK 인증서 지문과 다르면 실패한다. 네 signing secrets 누락도 임시 키로 대체하지 않는다.
- `v0.2.0-alpha.1`을 제외한 tag와 기존 GitHub Release가 이미 존재하는 경우 배포를 중단한다. Workflow dispatch는 현재 선택한 tag와 같은 입력일 때만 가능하다.
- 검증 기록 `APK-VERIFICATION.txt`에 APK SHA-256, 서명 인증서 SHA-256, tag/version, manifest 값, v0.1 migration 지문/재설치 안내를 넣는다. Release 본문에도 APK 및 인증서 hash를 출력한다.
- 별도 Actions Artifact 및 email 기능은 추가하지 않았다.

## 로컬 검증

- YAML 구조 parse와 `bash -n scripts/verify-apk.sh` 통과.
- Debug APK의 applicationId/versionName/versionCode 및 서명 검사 통과.
- 잘못된 tag를 거부하는 것을 확인.
- `RELEASE_CERT_SHA256` 누락, 잘못된 certificate pin, debuggable APK를 Release로 검증하는 세 조건을 각각 거부하는 것을 확인.
- 로컬 Debug APK로 `assembleRelease`를 수행하지 않았다. 고정 keystore는 로컬에서 사용 가능하지 않으며 Release 키는 runner secrets로만 다룬다.

## 최종 CI 결과

- Workflow/verifier commit: `46f2e8c39edf9440dd1390e5692a6f1144a6bae9`.
- [GitHub Actions run 46130577918](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46130577918): 성공. 테스트 43개, Python 9개, Fixture 4개, lint 및 debug APK verification 통과.
- CI debug APK SHA-256: `2365fc22c3d884e0029f9108680a3af5a1e6cb843b393d1cafdff743d31e7855`.
- CI debug certificate SHA-256: `55a0e2663e88997cc419f7847de34f5fb707ac00f1523ceb5d6cc64555a13aec`.
- Debug APK Manifest: applicationId `io.github.dokdo2005.pocketphoto`, versionName `0.2.0-alpha.1`, versionCode `2`.

## 배포 상태

사용자가 4개 고정 서명 secrets와 `RELEASE_CERT_SHA256` repository variable 등록을 확인한 뒤 `v0.2.0-alpha.1` tag를 push하고 tag workflow_dispatch를 실행했다. [Run 46131768781](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46131768781)이 테스트, lint, debug APK 검증, signed release APK 빌드, manifest/tag/certificate pin 검증 및 Release 게시까지 성공했다.

- 검증 및 배포 대상 commit: `7f80bdadc13cf0ced6638d5be95c5c0320efdd3e`.
- Release: https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.2.0-alpha.1
- APK asset: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.2.0-alpha.1/app-release.apk
- APK-VERIFICATION.txt: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.2.0-alpha.1/APK-VERIFICATION.txt
- Release APK SHA-256: `a0ffeba12c48d2d3704f0ea582472448946ab08f062f3a5d9597b0921191e02e`.
- Signing certificate SHA-256: `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`.
- APK manifest/tag/signature 검증: 통과. `io.github.dokdo2005.pocketphoto`, version `0.2.0-alpha.1` (code 2), tag 일치, pinned certificate 일치, debuggable=false.

v0.1.0-alpha.1은 임시 Debug 인증서로 서명됐으므로 이번 고정 키 Release로 업데이트할 때 앱 제거 및 재설치가 필요할 수 있다. 실제 Bluetooth PUT과 사진 출력은 비활성화/미검증 상태다. 이메일 전송과 별도 Actions Artifact 업로드는 수행하지 않는다.
