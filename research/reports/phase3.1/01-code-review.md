# Phase 3.1 — 코드 검토

## Git 기준

- Repository: `dokdo2005/pocketphoto-app`
- Branch: `main`
- 검토 대상: Phase 3 commit `19bdbe2dd9f1c822568badf884743050ddce2620`
- 검토 시작 시 working tree는 clean. Wrapper scripts/JAR/properties, Gradle files, Version Catalog, manifests, app/protocol/Bluetooth sources, protocol tests, and CI workflow were tracked. Original APK is ignored.

## 발견·수정

1. **CI bootstrap failure:** 기존 `android-actions/setup-android@v3`는 더 이상 배포되지 않는 SDK `tools` package를 설치하다가 종료했다. Android SDK setup action v4로 올리고 필요한 platform-tools만 설치한 뒤 SDK Platform 36/Build Tools 36.0.0을 명시적으로 설치한다.
2. **진단 취소 경쟁:** 취소 직후 `actionJob` 참조를 지워 새 작업을 시작할 수 있었고, 취소된 이전 작업의 finally가 새 작업 상태를 덮을 수 있었다. active job이 정리될 때까지 참조와 busy 상태를 유지하도록 변경했다.
3. **OPP 유지 중 SPP 연결 취소:** 두 번째 연결 실패 처리에서 `Throwable`을 잡아 coroutine cancellation을 일반 SPP 실패로 소비할 수 있었다. `CancellationException`은 OPP 소켓을 닫고 다시 전달한다.
4. **OBEX 전체 응답 제한:** 기존 read timeout은 blocking read 한 회당 제한이라 peer가 데이터를 조금씩 보내면 전체 요청이 길어질 수 있었다. OBEX CONNECT/DISCONNECT 왕복에 전체 deadline을 두고 만료 시 실제 connection을 닫는다.
5. **내보내기 privacy/error handling:** 공통 MAC redaction helper를 순수 Kotlin protocol 모듈로 옮겨 테스트할 수 있게 했고, 내보내기 전체 문자열에도 redaction을 적용했다. SAF 저장 실패는 사용자에게 오류를 표시한다.
6. **권한 재요청과 Bluetooth 복귀:** Android 12+ 권한 거부 후 재진입은 앱 설정으로 안내하고, Activity 복귀 시 현재 permission state를 재검사한다.

## 진단 범위 확인

화면/runner는 OPP 단독, SPP 단독, OPP 연결 유지 중 SPP 연결, OBEX CONNECT/DISCONNECT를 제공한다. SPP device-info는 확인창의 affirmative action을 통해 단일 명령만 보낸다. 연결 검사·프로토콜 I/O는 IO executor에서 수행하며 cancellation/timeout은 소켓 close로 전파된다. 기능 코드에는 print, PUT, firmware, reset, settings-change 명령이 없다.

## 의존성 및 manifest

실제 버전 배포 여부와 toolchain 호환성은 `02-build-validation.md`에 공식 문서 및 로컬/CI 빌드 결과와 함께 기록한다. Manifest 검사 항목: 분리된 applicationId, min/target/compile SDK, `android:exported`, Bluetooth permissions, 불필요한 location/storage/INTERNET 권한 유무.
