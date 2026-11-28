# 00. 분석 환경

분석일: 2026-11-28 (Asia/Seoul)

## 확인된 환경

| 항목 | 결과 |
|---|---|
| OS / CPU | macOS 27.0.1 (Build 26A434), Darwin 27.0.0, arm64 |
| Java / javac | Azul OpenJDK 17.0.13 |
| Android SDK | `$HOME/Library/Android/sdk` |
| ADB | 1.0.41 / 30.0.1-6435776 |
| AAPT / AAPT2 | Build Tools 36.0.0, 0.2-13193326 / 2.20-13193326 |
| apksigner / zipalign | Build Tools 36.0.0 / apksigner 0.9 |
| APKTool | 3.0.3 |
| JADX | 1.5.7 |
| Python | 3.13.0 |
| ELF 도구 | NDK 27.1.12297006 `llvm-objdump`, `llvm-nm` |

버전 원문은 `research/logs/tool-versions.txt`에 있다.

## 수행 결과

- JADX: 2,983 Java 파일, 전체 산출물 4,883개. 종료 코드 3과 오류 6개.
- APKTool: Smali 7,307개, 전체 산출물 9,191개. 정상 완료.
- JADX 복원 실패가 포함된 파일: `BluetoothOppObexClientSession.java`, `Code128Reader.java`, `DiffUtil.java`, `GridLayoutManager.java`. 핵심 `sendFile()`은 Smali로 분석했다.
- 최초 실행은 샌드박스가 사용자 홈의 JADX/APKTool 캐시 생성을 차단해 실패했다. `JAVA_OPTS=-Duser.home=research/tool-home`과 APKTool `-p research/tool-home/apktool-framework`로 해결했다.

## 재현 명령

```bash
./scripts/decompile-apk.sh
./scripts/analyze-apk.sh
./scripts/analyze-native.sh
```

정적 분석만 수행했다. ADB 실기기 연결과 프린터 출력은 이번 단계에서 수행하지 않았다.
