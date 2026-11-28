# LG Pocket Photo 현대화 프로젝트

LG Pocket Photo PD221을 우선 지원하기 위한 Android 진단·프린터 관리 앱 및 프로토콜 분석 프로젝트다. 현재 applicationId는 `com.kimvuelle.media.pocketphoto`이며 원본 LG 앱과 별도 패키지다. 앱은 사용자 승인형 읽기 전용 SPP device-info 조회, 등록 프린터 관리, foreground NFC 기반 PD221 주소 매칭과 Bluetooth 연결, 이미지 준비 기능을 제공한다. Release에서 실제 Bluetooth PUT은 잠겨 있고 물리적 사진 출력 및 NFC 주소 매칭은 미검증이다.

## 주요 결과

- 원본: `original/lgpocketphoto.apk` (Git 제외)
- 패키지: `com.lge.media.lgpocketphoto`, 버전 `3.2.5-release` (`381`)
- SDK: min 16 / target 26
- 인쇄 통신: Bluetooth Classic RFCOMM, OPP/OBEX(`0x1105`) + SPP(`0x1101`)
- 진단 앱: `app/`
- 프로토콜 계층: `core/protocol/`
- Bluetooth 계층: `core/bluetooth/`
- 현재 버전: `0.4.0-alpha.1` (versionCode 5)
- 현재 패키지: `com.kimvuelle.media.pocketphoto`
- NFC 근거/규칙: `research/protocol/spec/nfc.md`, NFC Tools 스크린샷 관찰이며 raw NDEF fixture가 아님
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

## Release

`v*` 태그를 push하면 검증 workflow가 실행된다. 배포 job은 Actions secrets의 지속 서명 키와 repository variable `RELEASE_CERT_SHA256` 지문이 일치해야 진행한다. Debug APK는 개발용이며 Release APK의 업데이트 키로 사용하지 않는다. 설정 절차는 [서명 가이드](docs/signing-guide.md)를 참고한다. 이메일 알림이나 별도 Actions Artifact 업로드는 workflow에 포함하지 않는다.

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

## Phase 4/5/5.1 historical status

The PD221 app-level measurement fixture is source-hash backed under `research/protocol/fixtures/observed/`. Protocol/service compatibility, exact model identity, and print validation are independent. Phase 4/5.1 permitted local photo preparation and preview while real image transfer was unconnected. Virtual OBEX PUT tests do not establish physical print compatibility. Physical printing remains untested and Phase 2B-2 remains blocked while paper is unavailable. See the [image and printing guide](docs/print-mvp-guide.md) and `research/reports/phase5.1/` for historical validation details.

## Phase 5.3

Phase 5.3 retains the v0.2.0-alpha.2 registered-printer auto-selection and OPP/SPP auto-connect path. Its single-use approval is bound to the verified printer and prepared JPEG digest, and both are rechecked before transfer. Release always locks live PUT; the default Debug build is locked unless explicitly built with `-PenableLiveBluetoothPut=true`. CI never enables live PUT and validates only virtual transports. OBEX transfer acceptance is separate from physical print confirmation. Phase 2B-2 remains blocked pending paper. See `research/reports/phase5.3/` and `docs/pd221-print-validation-guide.md`.

## Phase 6

Phase 6 adds per-printer current/cache-aware information, registration controls, conservative raw battery/status display, and foreground NFC scan/selection. Package identity changed from `io.github.dokdo2005.pocketphoto` to `com.kimvuelle.media.pocketphoto`; Android treats v0.4 as a separate app and cannot automatically transfer prior app registrations. NFC does not authenticate the printer or trigger printing. See `research/reports/phase6/`, `research/protocol/spec/nfc.md`, `docs/printer-management-guide.md` and `docs/nfc-guide.md`.
