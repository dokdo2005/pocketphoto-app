# Phase 3 — Android 진단 앱 구현 결과

## 범위

PD221을 우선 대상으로 하는 Kotlin/Compose Android 진단 앱의 모듈 구조, Classic Bluetooth 진단 동작, OBEX/SPP 제한 프로토콜 구현, 문서 및 CI를 구성했다. 앱은 페어링된 기기만 나열하며, Android 12 이상에서 `BLUETOOTH_CONNECT` 런타임 권한을 요청한다. 기기명에 PD221이 포함되면 후보로 우선 표시하지만 이름만으로 모델을 확정하지 않는다.

## 안전 범위

OPP/SPP RFCOMM 연결 확인은 연결 후 닫기만 수행한다. OBEX는 CONNECT/DISCONNECT만 수행하며 PUT은 구현하지 않았다. SPP는 명시적 확인을 받은 뒤 장치 정보 query를 한 번만 전송하며 자동 재시도하지 않는다. 인쇄, 용지/상태 변경, 펌웨어 업데이트, 초기화 기능은 없다. 진단 연결 성공은 인쇄 성공을 의미하지 않는다.

## 구현 산출물

- `app`: Compose 진단 화면, 권한/UI 상태, 확인 다이얼로그, TXT/JSON SAF 내보내기
- `core/bluetooth`: 페어링 기기, SDP UUID 새로고침, 제한 시간과 취소 시 소켓 닫기를 지원하는 RFCOMM
- `core/protocol`: OBEX 세션 및 PD221 정적 분석에서 도출한 단일 read-only SPP 정보 query/parser, fake transport 테스트
- `docs/`: 아키텍처, 빌드, PD221 사용, 로그 형식
- `.github/workflows/android-ci.yml`: Python 검사, Gradle 단위 테스트/lint/debug APK CI

## 검증 상태

Python 회귀 검사 9개와 fixture 3개는 통과했다. Gradle은 배포판 실행까지 됐으나 managed sandbox가 로컬 소켓을 차단해 Android unit test/lint/APK assemble을 시작하지 못했다. 실제 기기 실행도 하지 않았다. 상세 실행 결과는 `05-validation.md`에 기록했다. 실물 PD221 연결은 사용자 기기 가용성/테스트 승인과 실행환경에 따르며, 이번 Phase 3 작업 중 인쇄 명령은 보내지 않는다. 용지 미보유 상태로 Phase 2B-2 인쇄 검증은 계속 BLOCKED다.
