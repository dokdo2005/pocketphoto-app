# Phase 6 실기기 결과 반영

## 자료 범위

2026-11-28에 사용자가 제공한 PD221 diagnostic JSON/TXT를 검토했다. 실기기/Android 17 (API 37), 사용자 확인 모델 PD221, 앱 v0.4.0-alpha.1이다. 이 자료에는 MAC 주소, NFC UID 또는 페이로드 바이트가 없으며 공개 기록에 식별 주소를 추가하지 않는다.

## 사용자 제공 실기기 관측

- 등록된 프린터의 자동 선택 및 OPP/SPP 연결 복구 성공. 저장된 `PROTOCOL_VERIFIED` 상태가 복원됐다.
- NFC Reader Mode에서 두 개 NDEF 레코드를 읽고 원본 Pocket Photo URI를 식별했다. 주소 후보가 등록 프린터와 일치했고, 프린터가 이미 OPP/SPP로 연결된 상태라 중복 연결 시도 없이 종료했다. 로그에서 태그 감지부터 중복 무시까지 약 37ms다.
- SDP의 fresh `ACTION_UUID` 조회에서 SPP (`00001101-0000-1000-8000-00805f9b34fb`) 및 OPP (`00001105-0000-1000-8000-00805f9b34fb`) UUID 두 개를 확인했다. 조회 약 6.0초.
- OPP RFCOMM 연결 후 종료 162ms, SPP RFCOMM 연결 후 종료 176ms, OPP 연결 유지 중 SPP 연결 292ms로 성공했다.
- OBEX CONNECT/DISCONNECT 응답은 모두 `0xA0`; remote maximum packet은 65,280 bytes, negotiated maximum은 4,096 bytes, connection ID는 없었다. 세션은 218ms.
- 자동 연결·복구 성공 이벤트가 로그에서 7회 나타났으며 해당 작업에서 인쇄/상태 변경 명령은 보내지 않았다.

## 해석 및 제한

위 항목은 사용자가 제공한 on-device diagnostic export에 기반한 **사용자 보고 실기기 검증**이다. 이 환경에서 장치를 직접 조작하거나 Bluetooth/NFC 패킷을 별도로 캡처하지 않았다. 기존 로그의 NFC 이벤트별 validation metadata는 `STATIC_VERIFIED`로 잘못 표기되어 있었지만, 타임라인은 NFC Reader Mode의 실제 태그 감지 및 NDEF 읽기 성공을 보고한다. Phase 7 구현은 실제 Reader Mode 이벤트의 validation을 `HARDWARE_VERIFIED`로 기록한다.

이 로그에서는 SPP device-info 응답이 없고 이미지 변환, OBEX PUT, 실제 출력도 확인되지 않았다. NFC 신규 페어링, 연결되지 않은 프린터의 연결 시작, 다른 프린터 전환은 이 자료만으로 검증되지 않는다. NFC 태그 내용은 장치 진위나 인쇄 호환성을 인증하지 않는다.
