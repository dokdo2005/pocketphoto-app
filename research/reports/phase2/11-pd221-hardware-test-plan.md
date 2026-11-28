# PD221 실기기 테스트 계획 — 용지 없는 단계

## 사전 조건

기기 표찰에서 PD221 확인, 전원/배터리 상태 기록, 현재 pairing 상태 확인, Android 버전 및 원본 앱 실행 가능 여부 확인. firmware 값을 UI에서 읽을 수 있으면 기록하되 추정하지 않는다. HCI snoop은 사용자가 직접 켜고, bugreport/HCI 파일은 개인정보 포함 가능성을 고려해 로컬 비공개 보관한다.

## 테스트 순서 및 안전 구분

| 순서 | 테스트 | 전송/상태 위험 | 통과 시 기록 |
|---:|---|---|---|
| 1 | Android Bluetooth 설정에서 광고명/기존 pairing 확인 | 기기 설정 UI; 프린터 protocol command 없음 | 실제 광고명, paired 여부 |
| 2 | Android 기본 UI로 pair/unpair 1회 | pairing 상태 변경 | 성공 여부 및 인증 prompt |
| 3 | SDP 조회를 지원하는 진단도구로 service UUID 조회 | 읽기 전용 SDP | OPP/SPP UUID, RFCOMM channel, service name |
| 4 | OPP socket connect/close | 연결만 수행 | connect/close 결과, 시간, 응답 오류 |
| 5 | OBEX CONNECT 후 즉시 DISCONNECT, PUT 없이 종료 | 세션 생성/종료만 | CONNECT code/max packet, DISCONNECT response |
| 6 | 앱 기능 경로로 SPP get-device-info 1회만 수행 | APK상 읽기 query로 보이나 실제 기기 의미 미검증 | TX/RX raw frame, 길이, parser 값(주소 제거) |
| 7 | 연결 해제/재연결 각 1회 | 연결 lifecycle | 재연결 시간/결과 |
| 8 | 타임아웃/연결 오류는 프린터에 명령을 반복하지 않고 Android 연결 실패/거리 이탈 등 수동 조건으로 1회 관찰 | 통제된 링크 오류 | timeout 값, 앱 상태 복귀 |

## 금지 동작

실제 print-ready, PUT/인쇄 payload, cancel, settings-write, camera, firmware/update, 공장초기화 명령은 보내지 않는다. 용지 없는 상태에서 인쇄 요청을 반복하지 않는다. 장비 안전장치/용지 감지를 우회하지 않는다. 모델 확인이나 Bluetooth 연결 성공을 인쇄 성공으로 표시하지 않는다.

용지 없음 상태 응답은 자연스러운 기존 장치 상태가 있거나, 용지 확보 후 정상적인 승인된 인쇄 테스트에서 관찰되는 경우에만 수집한다. 코드 3을 예상값으로 fixture에 기록하지 않는다. 관찰 raw 캡처에서 주소/MAC 등 식별자를 지운 후 `observed` fixture를 만든다.

## 현재 수행 결과

계획과 승인 경계만 준비했다. 이번 실행에서 macOS `system_profiler SPBluetoothDataType`은 `Bluetooth:`만 출력해 기기 목록을 제공하지 않았다. `adb devices -l`은 로컬 daemon socket 권한 거부로 실패했다. 이는 프린터가 꺼져 있거나 페어링되지 않았다는 증거가 아니며, 호스트에서 장비/앱 상태를 판정할 수 없었다는 뜻이다. 실제 연결 시험은 수행하지 않았다. Android 장비 및 PD221에 접근 가능한 환경에서 1번부터 순차 진행한다.
