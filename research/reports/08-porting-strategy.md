# 08. 포팅 전략 비교

| 평가 | A. Smali 패치 | B. Decompiled Java 재구성 | C. 신규 앱 + 프로토콜 재구현 |
|---|---|---|---|
| 초기 난이도 | 낮음~중간 | 매우 높음 | 높음 |
| 원본 UI 보존 | 높음 | 높음 | 선택적 |
| API 36 대응 | 낮음 | 중간 | 높음 |
| 유지보수성 | 매우 낮음 | 낮음~중간 | 높음 |
| 프린터 호환성 | 높음 | 중간~높음 | 검증 전 중간, 검증 후 높음 |
| native 의존 | 그대로 | 그대로/교체 가능 | 제거 가능 |
| 주요 위험 | patch 누적, 서명/정책, 난독화 수준 Smali | JADX 오류, 오래된 support/lib, 복원 코드 불완전 | 프로토콜 corner case와 실기기 matrix |

## 권장안

**C를 주 전략으로 하고 A를 제한적 참조/진단 도구로 사용**한다. B처럼 전체 Java를 복원해 빌드 가능한 프로젝트로 만드는 것은 오래된 UI/지원 라이브러리/수명주기 결함까지 함께 떠안으며, 핵심 가치인 인쇄 프로토콜은 비교적 작은 계층에 집중되어 있어 비용 대비 효율이 낮다.

신규 앱은 다음 경계로 구성한다.

1. `PrinterTransport`: Classic RFCOMM OPP + SPP.
2. `ObexClient`: CONNECT/PUT/DISCONNECT 및 response/progress.
3. `PocketPhotoProtocol`: `55 55 ...` 32-byte command/response codec.
4. `ImagePipeline`: URI stream, baseline JPEG normalization, 10 MiB/모델 validation.
5. `PrinterRepository`: pairing, state, retry/cancel, lifecycle.
6. 현대 UI/Photo Picker/CameraX/편집 기능은 독립 모듈로 단계적 복원.

## 라이선스/배포

원본 LG 코드/리소스/상표/펌웨어의 재배포 권리는 APK의 제3자 OSS notice만으로 확보되지 않는다. 신규 구현은 clean-room 수준의 프로토콜 호환 코드와 신규 asset/UI를 권장한다. 원본 signing key가 없으므로 동일 패키지 업데이트 배포도 불가능하다. 제3자 OSS를 재사용하면 각 라이선스 고지와 소스 제공 의무를 별도 검토해야 한다.
