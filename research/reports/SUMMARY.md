# Phase 1 분석 요약

## 결론

원본 앱의 핵심 인쇄 기능은 서버가 아니라 로컬 Bluetooth Classic 프로토콜에 있다. 이미지 파일은 OPP/OBEX RFCOMM으로 보내고, 장치 상태·설정·펌웨어는 별도 SPP RFCOMM으로 처리한다. 따라서 서버 종료와 무관하게 프린터 호환 앱을 새로 만들 수 있는 기술적 근거가 확보됐다.

## 주요 발견

- APK `3.2.5-release`(381), min 16/target 26, 단일 DEX, 2012~2062 자체서명 v1.
- OPP UUID `0x1105`, SPP UUID `0x1101`; BLE 사용 증거 없음.
- JPEG는 10 MiB 미만 baseline이면 원본 bytes를 그대로 전송한다. progressive/비-JPEG만 quality 100 baseline JPEG로 변환한다.
- SPP command frame은 `55 55 00 00 CMD SUB 55 ...`; 모델 분기 PD221~PD269/PC389 확인.
- native 2종×7 ABI. arm64 LOAD align은 64 KiB라 16 KiB 정적 기준에 맞지만 runtime 검증은 필요하다.
- firmware/manual은 cleartext HTTP LG endpoint에 의존하지만 핵심 인쇄에는 필요 없다.
- API 36 포팅의 주요 차단점은 modern Bluetooth 권한, exported, PendingIntent, dynamic receiver, scoped storage/URI, Bluetooth 자동 토글, FGS/notification, edge-to-edge다.

## 권장 전략

전체 decompiled Java 복원을 제품 기반으로 삼지 말고, **신규 AndroidX 앱에서 OPP/SPP 프로토콜 계층을 clean-room 방식으로 재구현**한다. Smali/원본 앱은 packet behavior의 기준 자료로만 사용한다. native는 초기에 기준 비교용으로 쓸 수 있으나 최종적으로 제거한다.

## Phase 2 권장 순서

1. 지원 프린터 1~2대를 확보하고 원본 앱의 HCI snoop/logcat/전송 JPEG를 캡처한다.
2. JVM unit test 가능한 SPP codec과 OBEX packet codec을 작성하고 capture를 golden fixture로 고정한다.
3. API 36 최소 앱에서 `BLUETOOTH_SCAN/CONNECT`, pairing, 두 RFCOMM socket 연결만 검증한다.
4. Photo Picker URI의 baseline JPEG 한 장을 OPP로 전송하고 progress/cancel/error를 검증한다.
5. device-info/status와 print option을 모델별로 확장한다.
6. 마지막에 편집 UI, camera, QR/collage/sticker를 우선순위대로 복원한다.

## 산출물 상태

요청된 10개 세부 보고서와 본 요약, 재현 스크립트 3개, `AGENTS.md`, `README.md`, `.gitignore`를 작성했다. 원본 APK 해시는 작업 전후 동일하다. 실제 포팅 구현은 시작하지 않았다.
