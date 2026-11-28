# LG Pocket Photo 현대화 프로젝트

LG Pocket Photo PD221을 우선 지원하기 위한 Android 진단 앱 및 프로토콜 분석 프로젝트다. 원본 LG 앱과 별도 applicationId를 사용한다. Phase 3 앱은 인쇄 명령을 보내지 않고 Bluetooth/SDP/OBEX 세션 및 승인된 SPP device-info query만 진단한다.

## 주요 결과

- 원본: `original/lgpocketphoto.apk` (Git 제외)
- 패키지: `com.lge.media.lgpocketphoto`, 버전 `3.2.5-release` (`381`)
- SDK: min 16 / target 26
- 인쇄 통신: Bluetooth Classic RFCOMM, OPP/OBEX(`0x1105`) + SPP(`0x1101`)
- 진단 앱: `app/`
- 프로토콜 계층: `core/protocol/`
- Bluetooth 계층: `core/bluetooth/`
- 분석 요약: `research/reports/SUMMARY.md`
- Phase 2/3 보고서: `research/reports/phase2/`, `research/reports/phase3/`

## 빌드 및 테스트

JDK 17 및 Android SDK 36이 필요하다.

```bash
./gradlew clean testDebugUnitTest lintDebug assembleDebug
python3 -m unittest discover -s research/protocol/tools/tests -v
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

앱 진단은 사용자가 Android 스마트폰에서 수행한다. Bluetooth 연결 또는 OBEX 세션 성공은 인쇄 성공을 뜻하지 않는다. 이번 버전은 실제 인쇄를 구현하지 않는다.

## Release 및 CI 이메일

`v*` 태그를 push하면 unit tests, Android Lint, APK 빌드와 manifest/signature 검증이 성공한 뒤 GitHub Release에 디버그 APK와 `APK-VERIFICATION.txt`를 올린다. 예:

```bash
git tag v0.1.0-alpha.1
git push origin v0.1.0-alpha.1
```

CI 결과를 메일로 받으려면 저장소 Actions variable `PHASE3_REPORT_EMAIL_ENABLED`를 `true`로 설정하고, `REPORTS_EMAIL_USERNAME` 및 `REPORTS_EMAIL_APP_PASSWORD` secrets를 추가한다. Gmail은 일반 계정 비밀번호 대신 2단계 인증용 App Password를 사용한다. 이메일은 선택 기능이며 전송 실패나 미설정은 테스트/Release 게시를 실패 처리하지 않는다. Pull request에서는 이메일을 보내지 않는다.

## APK 분석 재현

JDK, Android SDK Build Tools 36, JADX, APKTool이 필요하다.

```bash
./scripts/decompile-apk.sh
./scripts/analyze-apk.sh
./scripts/analyze-native.sh
```

JADX가 6개 오류를 보고한다. 주요 인쇄 메서드인 `BluetoothOppObexClientSession.ClientThread.sendFile()`의 Java 복원은 실패하지만 APKTool Smali는 완전하게 추출되어 프로토콜 분석 근거로 사용했다.

## 문서

`research/reports/00-environment.md`부터 `09-risk-register.md`까지 Phase 1 보고서가 있고, `research/reports/phase2/`와 `phase3/`에 다음 단계 기록을 둔다.

## Phase 4/5 status

The PD221 app-level measurement fixture is source-hash backed under `research/protocol/fixtures/observed/`. Protocol/service compatibility, exact model identity, and print validation are independent. The current app permits local photo preparation and preview; actual printer image transfer remains locked and unconnected. Virtual OBEX PUT tests do not establish physical print compatibility. Physical printing remains untested and Phase 2B-2 remains blocked while paper is unavailable.
