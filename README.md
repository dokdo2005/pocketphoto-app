# LG Pocket Photo 현대화 연구

2019년 이후 업데이트가 중단된 LG Pocket Photo Android 앱을 최신 Android 환경으로 이식하기 위한 정적 분석 저장소다. 현재는 Phase 1만 완료했으며 포팅 구현은 포함하지 않는다.

## 주요 결과

- 원본: `original/lgpocketphoto.apk` (Git 제외)
- 패키지: `com.lge.media.lgpocketphoto`, 버전 `3.2.5-release` (`381`)
- SDK: min 16 / target 26
- 인쇄 통신: Bluetooth Classic RFCOMM, OPP/OBEX(`0x1105`) + SPP(`0x1101`)
- 분석 요약: `research/reports/SUMMARY.md`

## 재현

JDK, Android SDK Build Tools 36, JADX, APKTool이 필요하다.

```bash
./scripts/decompile-apk.sh
./scripts/analyze-apk.sh
./scripts/analyze-native.sh
```

JADX가 6개 오류를 보고한다. 주요 인쇄 메서드인 `BluetoothOppObexClientSession.ClientThread.sendFile()`의 Java 복원은 실패하지만 APKTool Smali는 완전하게 추출되어 프로토콜 분석 근거로 사용했다.

## 문서

`research/reports/00-environment.md`부터 `09-risk-register.md`까지 세부 보고서가 있고, `SUMMARY.md`가 결론과 다음 단계를 요약한다.
