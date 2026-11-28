# Phase 3 — 검증 실행 결과

실행 날짜: 2026-11-28

| 검사 | 결과 | 비고 |
|---|---|---|
| Python 프로토콜 도구 단위 테스트 | PASS (9/9) | `python3 -m unittest discover -s research/protocol/tools/tests -v` |
| Fixture 검증 | PASS (3/3) | `python3 research/protocol/tools/validate_fixtures.py` |
| Gradle wrapper | 부분 성공 | Gradle 9.3.1 실행까지 확인. 기본 캐시 경로의 lock 파일 쓰기는 sandbox에서 거부됨. 임시 `GRADLE_USER_HOME`에서는 배포판을 시작했으나 `FileLockContentionHandler`의 로컬 소켓 생성이 `Operation not permitted`로 차단됨. |
| Gradle protocol unit tests | BLOCKED | Gradle이 빌드를 시작하기 전에 로컬 소켓 권한에서 차단되어 실행되지 않음 |
| Android lint | BLOCKED | 동일한 Gradle 로컬 소켓 제한 |
| Debug APK 생성/메타데이터 | BLOCKED | 동일한 Gradle 로컬 소켓 제한; APK 미생성 |
| PD221 실물기기 | 미실행 | Bluetooth 연결 상태 및 원본 앱 환경 미확인; 인쇄 명령 미전송 |
| 원본 APK 무결성 | PASS | SHA-256 `737bd11208e990b75feffaae940778c8eaec3f473021fcdebae98dcb2d4ab806` |

Gradle 검증은 개발자 로컬 또는 CI에서 다음 명령으로 이어서 수행한다: `./gradlew testDebugUnitTest lintDebug assembleDebug`. 이 제한은 소스나 Android SDK 오류 결과가 아니라 현재 실행 샌드박스의 Gradle 로컬 소켓 제한이다.
