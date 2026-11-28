# PD221 진단 가이드

## 준비 및 설치

1. Android 8.0(API 26) 이상 스마트폰에서 Android Bluetooth 설정을 엽니다.
2. PD221 전원을 켜고 시스템 설정에서 검색·페어링합니다. 프린터명에 PD221이 들어 있는 항목인지 확인합니다.
3. Actions에서 배포한 `pocketphoto-diagnostic-debug` Artifact를 내려받아 ZIP을 풀고 `app-debug.apk`를 설치합니다. APK를 신뢰할 수 있는 본 프로젝트 CI Artifact에서 받았는지 SHA-256도 확인합니다.
4. 앱을 열고 Android 12(API 31) 이상이면 Nearby devices 권한을 허용합니다. 이전에 거부한 뒤 다시 허용되지 않으면 앱 정보의 권한 화면으로 이동해 권한을 켭니다.
5. Bluetooth가 꺼져 있으면 화면의 안내 버튼으로 Android 시스템 확인창을 열어 켭니다.

## 진단 순서

1. **Refresh paired devices**를 눌러 페어링된 기기 목록을 갱신하고 PD221 후보를 선택합니다. 이름 일치는 후보 판별이며 모델 확인은 아닙니다.
2. **Query SDP**는 시스템 SDP 조회 결과의 서비스 UUID를 표시합니다. 타임아웃 시 캐시된 UUID가 표시될 수 있습니다. 빈 결과나 타임아웃만으로 OPP/SPP 미지원이라고 결론 내리지 않습니다.
3. **OPP connect** 및 **SPP connect**는 각각 RFCOMM 연결 후 닫기만 합니다. 성공 표시는 해당 서비스 소켓 연결을 뜻합니다.
4. **OPP → SPP**는 OPP 연결을 유지한 채 SPP 연결을 시험한 후 두 소켓을 닫습니다.
5. **OBEX session**은 OPP 채널에서 OBEX CONNECT/DISCONNECT만 교환합니다. 연결/세션 성공은 이미지 전송이나 인쇄 성공을 뜻하지 않습니다.
6. **Review and request once**를 누르면 SPP device-info 요청 내용과 제한을 보여주는 확인창이 열립니다. 실제 요청은 **Send once**를 누른 경우에 한해 `55 55 00 00 01 00 55` 1회 전송됩니다. 취소하면 요청하지 않습니다. 자동 재시도는 없습니다.
7. **Export JSON** 또는 **Export TXT**를 눌러 시스템 문서 선택기에서 저장 위치를 고릅니다. 저장 성공/실패가 화면에 표시됩니다.

## 정상 및 실패 결과

- 성공 결과는 해당 SDP 이벤트, RFCOMM 연결, OBEX 응답, 또는 완전한 SPP 장치 정보 응답에 대해 표시됩니다. 실제 하드웨어 응답을 얻지 못한 정보는 미확인 상태로 둡니다.
- Connect timeout 또는 connection error: 프린터 전원, Bluetooth 페어링, 거리, 다른 앱의 연결 점유를 확인하고 한 번에 하나의 진단을 실행합니다. 잠시 뒤 필요한 동작만 재시도합니다.
- SDP timeout: 결과는 stale/timeout으로 기록됩니다. 필요하면 UUID를 새로고침하고 RFCOMM 단독 진단을 별도로 실행합니다.
- OBEX 거절·응답 timeout: OPP 소켓 연결 결과와 분리해 기록합니다. 이 상태만으로 프린터 인쇄 호환성을 판정하지 않습니다.
- SPP 응답이 불완전하거나 알 수 없는 프레임이면 parser가 정보를 확정하지 않습니다. 응답을 자동 재전송하지 않습니다.
- 권한 오류: 앱 설정에서 Nearby devices 권한을 허용하고 다시 실행합니다.
- TXT/JSON 저장 실패: 저장 위치에 쓰기 권한이 있는지 확인하고 다른 폴더를 선택합니다.

## 개인정보와 안전

내보내기는 MAC 주소를 마스킹합니다. 진단 로그를 공유할 때도 기기명이나 오류 내용에 식별 정보가 없는지 확인하세요. 이 앱에는 인쇄, OBEX PUT, 펌웨어 업데이트, 초기화, 설정 변경 기능이 없습니다. 용지가 없는 상태에서 출력 검증을 시도하지 마세요.

## User-provided measurement record (2026-11-28)

The user-provided JSON and TXT show successful SDP, OPP RFCOMM, SPP RFCOMM, OPP-held SPP connection, OBEX CONNECT/DISCONNECT, and one consented device-info response on a user-confirmed PD221 whose name candidate was `unknown`. The redacted 32-byte SPP result parsed as status 0, print count 3, battery raw 89, firmware 1.3.2. No paper was loaded; status 0 is not paper-present or ready. SDP/OBEX old `rxHex` values are hex-encoded summaries, not raw packets. The JSON and TXT have different diagnostic IDs, an old exporter bug. No HCI capture or print test exists.

Current app target is 0.5.0-alpha.4 (versionCode 9), application ID `com.kimvuelle.media.pocketphoto`. It includes the Korean/English photo-first flow, non-destructive touch editing, print preview, printer management, registered-PD221 NFC selection, Material 3 navigation icons and system/light/dark theme controls. The user's Android 17 diagnostic export confirmed matching its NFC tag address to the saved printer and duplicate-connect avoidance. New NFC pairing/connection and physical photo output remain unverified. Release keeps real PUT locked. The editor and preview hide the bottom app navigation while active. The print preview uses the prepared JPEG, not the original source image.
