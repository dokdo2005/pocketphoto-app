# LG Pocket Photo 현대화 프로젝트

LG Pocket Photo PD221을 우선 지원하는 Android 사진 편집·인쇄 검토 앱 및 프로토콜 분석 프로젝트다. 현재 applicationId는 `com.kimvuelle.media.pocketphoto`이며 원본 LG 앱과 별도 패키지다. 앱은 사진 선택, 비파괴 crop/회전/반전/밝기·대비·채도 편집, 인쇄 미리보기, 등록 프린터 관리, NFC 연결, 고급 Bluetooth 진단을 제공한다. Release에서 실제 Bluetooth PUT은 잠겨 있고 물리적 사진 출력은 미검증이다. 사용자 제공 PD221 로그에서는 등록 프린터 NFC 주소 매칭 및 중복 연결 방지가 실기기에서 관측됐다.

## 주요 결과

- 원본: `original/lgpocketphoto.apk` (Git 제외)
- 패키지: `com.lge.media.lgpocketphoto`, 버전 `3.2.5-release` (`381`)
- SDK: min 16 / target 26
- 인쇄 통신: Bluetooth Classic RFCOMM, OPP/OBEX(`0x1105`) + SPP(`0x1101`)
- 진단 앱: `app/`
- 프로토콜 계층: `core/protocol/`
- Bluetooth 계층: `core/bluetooth/`
- 현재 버전: `0.5.0-alpha.4` (versionCode 9)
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

앱의 실제 printer PUT은 Release에서 계속 잠겨 있다. Bluetooth 연결, OBEX 연결 또는 전송 수락은 물리적 사진 출력 성공을 뜻하지 않는다. 사진 편집은 별도의 baseline JPEG를 만들며, 편집하지 않은 baseline JPEG는 직접 경로를 보존한다. PS2203 50×76mm는 미리보기 비율 가이드다. 용지 잔량은 장치에서 조회할 근거가 없어 추정/관리하지 않는다.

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

## Phase 7

Phase 7 adds the user photo flow and editor, English/Korean interface, theme selection, print preview, and user-facing printer management. The latest on-device report confirmed matching the PD221 NFC address to its saved registration and avoided opening a duplicate connection; new-device pairing and reconnecting a disconnected printer remain unverified. The editor keeps the source image intact and produces a separate baseline JPEG when edits are applied. Paper inventory is not supported or estimated. Actual output remains unverified and Release PUT remains locked. See `research/reports/phase7/`, `docs/user-guide.md` and `research/reports/phase7/07-paper-inventory-analysis.md`.
