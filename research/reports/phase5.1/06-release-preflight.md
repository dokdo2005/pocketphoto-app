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

`v0.2.0-alpha.1` tag 및 Release는 존재하지 않는 것을 GitHub API에서 확인했다. GitHub secrets/variable 등록 여부는 조회할 수 없으므로 사용자의 확인이 필요하다. 네 secrets와 `RELEASE_CERT_SHA256`가 등록됐다는 확인 전에는 tag를 push하지 않는다. 확인 후 tag workflow가 테스트/lint/assembleRelease/검증을 모두 통과해야 Release 생성 단계로 진행한다.
