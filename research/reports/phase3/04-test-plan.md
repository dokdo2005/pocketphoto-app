# Phase 3 — 테스트 계획

## 자동 검사

- `./gradlew testDebugUnitTest`: protocol frame/fragment/bounds, OBEX 흐름, fake RFCOMM transport의 단일 SPP read 및 실패 독립성
- `./gradlew lintDebug`: Android API, manifest 및 Compose 정적 검사
- `./gradlew assembleDebug`: 설치 가능한 debug APK 생성
- `python3 -m unittest discover -s research/protocol/tools/tests -v`와 `python3 research/protocol/tools/validate_fixtures.py`: 기존 분석도구 회귀 검사

## 수동 검사 (인쇄 제외)

페어링된 기기 목록, 권한 취소/허용, SDP 성공 및 timeout, OPP/SPP 접속/해제, OBEX CONNECT/DISCONNECT, 단일 명시 승인 SPP query, 연결 실패/취소, SAF TXT/JSON 저장을 확인한다. 실기기 테스트의 세부 순서는 `research/reports/phase2/11-pd221-hardware-test-plan.md` 참조. 실제 출력은 별도 용지 확보와 사용자 지시가 있기 전 범위 밖이다.
