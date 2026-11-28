# Phase 2 — 프로토콜 분석 및 검증 환경 결과

## 수행 결과

APK 정적 분석을 프로토콜 명세와 출처 등급이 있는 fixture로 정리하고, OBEX/SPP/JPEG 분석기 및 캡처 보조 스크립트를 추가했다. 실물 캡처가 없어 `observed/`는 비어 있으며, 이를 합성 또는 추정 데이터로 대체하지 않았다.

추가 요구사항에 따라 모델 우선순위는 P0=PD221로 변경했다. PD221 전용 명세와 용지 없는 검증 계획, 용지 확보 후 인쇄 계획은 `spec/models/pd221.md`, 보고서 10–12에 정리했다. P1은 추후 캡처로 동일 프로토콜이 확인된 모델에만 부여한다.

### 확정된 내용

- Bluetooth Classic RFCOMM을 사용한다. OPP UUID `00001105-0000-1000-8000-00805f9b34fb`는 JPEG 전송, SPP UUID `00001101-0000-1000-8000-00805f9b34fb`는 장치 제어/상태 명령에 쓰인다.
- OBEX PUT 헤더는 NAME, TYPE, LENGTH이며, CONNECT 협상 패킷 크기에 맞춰 body를 전송한다. Continue `0x90`, Success `0xA0` 경로가 확인된다.
- SPP 명령 생성기는 `55 55 00 00` 접두부와 0~6 명령 코드 계열을 만든다. 요청별 길이가 달라 고정 32바이트 프레임으로 일반화할 수 없다.
- 앱의 이미지 크기 체크는 정수 MiB 나눗셈 결과가 10보다 작은지 본다. 따라서 10 MiB 미만은 통과하고 정확히 10 MiB부터 차단된다.
- baseline JPEG는 조건에 따라 원본을 유지하며 progressive JPEG와 비-JPEG 입력은 변환한다.

## 검증 및 제한

분석 도구는 Python 표준 라이브러리만 사용한다. `python3 -m unittest discover -s research/protocol/tools/tests -v` Phase 3 구현 뒤 재실행 결과 9개 테스트가 모두 통과했다 (2026-11-28). 환경 확인 중 `adb` 구동이 관리형 샌드박스의 로컬 소켓 권한 거부로 실패했다. 따라서 전화기/프린터 연결, HCI snoop, 실제 인쇄, 모델별 호환성은 이번에 검증되지 않았다.

Phase 2B의 실기기 검증은 모델/펌웨어별 장치가 제공되면 이어야 한다. MVP는 이미지 크기/형식 검사, 한 장 인쇄, 진행/오류 보고, 장치 연결 안내까지로 제한하고 펌웨어 업데이트는 제외한다.

PD221 실기기는 사용자가 보유하지만 현재 용지가 없고, Bluetooth/원본 앱 실행 환경은 미확인이다. Phase 2B-1(용지 없는 기기·서비스·세션 및 제한된 read-only SPP 확인)은 실행 환경이 준비되면 수행한다. Phase 2B-2(실제 출력)는 용지 미보유로 BLOCKED이며, 이 상태는 Android 앱 구현 단계 진행을 막지 않는다. 승인 전 인쇄 명령은 보내지 않는다.

상세 문서: `research/protocol/spec/`, 실행 절차: `research/protocol/captures/README.md`, 위험: `09-risk-register.md`.
