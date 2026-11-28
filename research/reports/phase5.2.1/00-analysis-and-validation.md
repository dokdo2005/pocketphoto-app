# Phase 5.2.1 — 자동 탐지·등록·연결 수정 결과

## 실측 근거와 원인

- 입력: `pd221-diagnostic-20261128-185440.json`, `pd221-diagnostic-20261128-185444.txt` (같은 Diagnostic ID). 실측 원본 파일은 Downloads에 두고 저장소에는 복사하지 않았다.
- Android 17 / SDK 37, 이름 후보 `unknown`, 사용자 확인 모델 PD221. SDP에서 SPP/OPP UUID 2개, OPP 및 SPP RFCOMM, OPP→SPP, OBEX CONNECT/DISCONNECT, 사용자 승인 device-info 요청이 모두 성공했다. Firmware 1.3.2, raw battery 84(단위 미확인), status 0, 유효 응답 32 bytes. 출력 및 용지 상태를 검증한 자료는 아니다.
- 동일 진단 ID 내 JSON의 `PROTOCOL_VERIFIED`와 나중 TXT의 `SERVICE_MATCHED` 차이는 새로고침이 `protocolVerified=false`, `deviceInfo=null`로 상태를 재생성했기 때문이다. 추가 원인은 기기명/목록 첫 항목에 의존한 기본 선택이었다. 페어링 목록 첫 기기가 프린터라는 근거가 없었다.

## 구현

- `refreshPairedDevices()`는 등록 기록을 먼저 복원하고, 페어링 해제된 기기의 등록 상태를 제거한다. 목록 순서 첫 Bluetooth 기기를 자동 선택하지 않는다. 마지막으로 사용한 검증 프린터, 검증 프린터 단독, 기존 사용자의 명시 선택, 미등록 후보 단독 순으로 선택한다. 검증 기기가 여러 대면 임의 선택하지 않는다.
- 이름은 약한 후보 근거만 제공한다. PD221의 OPP와 SPP 필수 UUID가 모두 있어야 `SERVICE_MATCHED`; 부분 일치는 `CANDIDATE`. 프로토콜 검증은 두 RFCOMM 연결, OBEX CONNECT/DISCONNECT, 사용자 동의 하의 단일 device-info 응답 구조 확인이 모두 있어야 한다. 이름/UUID/32-byte 길이만으로 모델 또는 인쇄 호환성을 올리지 않는다.
- 자동 SDP 조회는 이름/분류/부분 UUID가 있는 기기를 우선하고 최대 2대, 각 6초 제한으로 조회한다. 적절한 후보가 하나도 없고 서비스 UUID 캐시가 비어 있으면 미확인 기기 1대만 제한 조회한다. 기기별 자동 재시도는 24시간 간격으로 제한한다. 이 경로는 SDP만 수행하며 제조사 전용 SPP 명령이나 RFCOMM 연결을 자동 실행하지 않는다.
- 최초 등록은 단일 사용자 승인 대화상자에서 SDP, OPP/SPP RFCOMM 연결 검사, OBEX 세션, 안전한 SPP device-info 요청 1회를 연속 실행한다. 불완전 응답은 재전송하지 않고 등록 검증 완료로 저장하지 않는다. 확인 모델 PD221과 프로토콜 호환성은 별도 기록한다. 완료 후 해당 기기를 선택하고 OPP/SPP에 연결한다.
- SharedPreferences v2에 기기별 이름/사용자 별칭/모델/Profile/UUID/호환 상태/응답 근거/검증 시각/앱·프로토콜 버전/인쇄 검증/마지막 연결 시각을 저장한다. v1의 마지막 기기·사용자 모델 정보는 검증 완료 상태로 승격하지 않는 후보 마이그레이션 경로로 읽는다. 같은 기기의 refresh/SDP는 검증 상태를 보존하고 다른 기기로 바꾸면 이전 근거를 가져오지 않는다. 프로토콜 버전이 바뀌면 재검증한다.
- 포그라운드/권한 중복 이벤트를 합치고 기존 연결을 재사용한다. 등록된 검증 프린터만 자동 연결하며 실패 시 무한 재시도하지 않는다. refresh에서 소켓 단절을 확인하면 실패 상태로 전환한다. 수동 재연결은 명시 조작으로 제공한다. 백그라운드 전환/앱 종료 시 소켓을 닫는다.
- 기본 화면은 프린터 후보/등록/연결 상태 및 통합 등록 버튼을 우선 표시한다. 일반 Bluetooth 탐색과 개별 SDP/RFCOMM/SPP 진단은 Advanced diagnostics에 둔다. 별칭 편집, 등록 초기화, 모델 미확인 구분을 제공한다.
- 진단 기록에 탐지·SDP·후보 필터·등록·복원·검증 상태 변화·자동 연결 시작/성공/실패/생략·소켓 정리 이벤트를 추가했다. SAF로 내보내기 직전에 JSON/TXT 문자열을 캡처하여 파일 저장 중 상태 새로고침으로 바뀌지 않게 했다. 내보내기는 기기 주소를 포함하지 않는다.
- 실제 Bluetooth PUT/인쇄 기능은 계속 비활성화다. 자동 연결·등록 과정은 인쇄 명령이나 프린터 설정 변경을 보내지 않는다.

## 회귀 검증

- `PrinterProfilesTest`: 17개. 서비스 부분 일치/전체 일치, generic 서비스 기기와 모델 구분, 잘못된 응답, unknown 이름의 PD221 유효 응답, 마지막 검증 프린터 선택, generic 목록 첫 항목 배제, 영속 증거 복원, 다른 기기 격리, refresh/SDP 후 상태 유지, mismatch 무효화, 프로토콜 버전 변경 시 재검증, 생명주기 중복 이벤트, 자동 연결 조건을 검사한다.
- 기타 app 테스트 6개, core:protocol 28개, core:bluetooth 1개. 전체 Kotlin/Android 단위 테스트 52개.
- Python protocol tests 9개, fixture 검증 4개.
- Local CI: `:core:protocol:test`, `:core:bluetooth:testDebugUnitTest`, `:app:testDebugUnitTest`, `lintDebug`, `assembleDebug` 실행.
- Lint: 오류 0개, 경고 14개.
- Debug APK manifest: applicationId `io.github.dokdo2005.pocketphoto`, versionName `0.2.0-alpha.2`, versionCode `3`; 검증 스크립트 PASS. Debug APK SHA-256 `330ef4ae22f4ddd27343d1700933e5b6ce7a98ea2a15b75c1edb150bbd4fd303`, Debug 인증서 SHA-256 `69980dfef98cce307d615a7d4bc95150c0cbfab8d2f94e0ae5524c1d4b86ee8e`. Debug 서명은 Release 키가 아니다.

## 서명 Release

- 목표: `v0.2.0-alpha.2`, applicationId `io.github.dokdo2005.pocketphoto`, versionCode 3.
- 고정 인증서 지문을 workflow에서 v0.2.0-alpha.1의 `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`와 직접 비교한다. Release APK도 같은 지문을 검증한다.
- Release commit: `e438d483db391a6cc8a40d9458a476e87bbc0d57`.
- [GitHub Actions run 46134998401](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46134998401): verify 및 publish job 성공. Tests: protocol 28, bluetooth 1, app 23 (52 total), Python 9, fixtures 4; Lint, debug assemble 및 debug APK manifest/signature validation 통과.
- Release: https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.2.0-alpha.2
- APK: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.2.0-alpha.2/app-release.apk
- APK-VERIFICATION.txt: https://github.com/dokdo2005/pocketphoto-app/releases/download/v0.2.0-alpha.2/APK-VERIFICATION.txt
- Release Manifest/tag/signature 검증: PASS. applicationId `io.github.dokdo2005.pocketphoto`, versionName `0.2.0-alpha.2`, versionCode `3`, releaseTag `v0.2.0-alpha.2`, debuggable `false`.
- Release APK SHA-256: `a780cf0413ca73a27bfc1977a030d6b5780d4aab9b6430cdf578f678e8a27cc5`.
- 서명 인증서 SHA-256: `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14` (v0.2.0-alpha.1 pinned certificate와 일치).

## 사용자의 PD221 재검증 절차

1. 고정 인증서가 같은 v0.2.0-alpha.1 위에 v0.2.0-alpha.2를 설치한다. 같은 서명이라 업데이트 가능하도록 검사되지만, Android 실기기 업데이트 설치는 별도 확인 대상이다. v0.1 Debug 서명에서 직접 업데이트하면 제거 후 재설치가 필요할 수 있다.
2. Bluetooth와 Nearby devices 권한을 켠다. PD221이 페어링된 상태에서 앱이 자동 후보 조회를 마칠 때까지 기다린다. 분류 근거가 없는 기기만 있을 때는 안전을 위해 제한된 SDP 조회가 나뉘어 실행될 수 있으므로 화면의 Refresh를 이용할 수 있다.
3. unknown 이름이어도 OPP/SPP 후보가 나타나면 선택하고 “Check compatibility and register”를 누른다. 동의하면 SDP/RFCOMM/OBEX 검사 후 read-only device-info를 한 번 요청한다. PD221을 확인했을 때만 PD221 체크를 선택한다.
4. 결과가 Protocol verified / Connected로 바뀌는지 확인한다. 사진 선택·미리보기는 가능하지만 실제 전송/인쇄는 계속 비활성화다.
5. 성공/실패 후 고급 진단의 JSON/TXT 로그를 저장해 공유하면 자동 연결 회귀를 추가로 확인할 수 있다.

실제 PD221 자동 연결의 새 APK 실기기 성공은 아직 검증되지 않았다. Phase 5.2.1 Release 뒤 사용자의 재검증을 기다리며 Phase 5.3은 시작하지 않는다.
