# Phase 5.1 Android Lint 분류

검토 전 기준은 19 warnings였다. 현재 `lintDebug`는 0 errors, 18 warnings다. Manifest의 API 31 Bluetooth scan 플래그 범위, Android 12+ 데이터 추출 규칙, 앱 아이콘과 Compose deprecated Divider, wildcard CreateDocument 경고를 수정했다. 앱 데이터의 SharedPreferences/file/database는 구버전과 Android 12+의 cloud/device transfer 모두 제외한다.

| 잔여 경고 | 개수 | 우선순위 | 처리 |
|---|---:|---|---|
| Gradle 9.3.1 / AGP 9.1.1 업데이트 권고 | 3 | P3 | 빌드 성공 중. 단지 최신 버전이라는 이유로 올리지 않음. |
| Compose BOM 2026.04.01 / Lifecycle 2.10.0 업데이트 권고 | 3 | P3 | 현재 조합을 유지. |
| Kotlin 2.2.10 / Coroutines 1.10.2 업데이트 권고 | 4 | P3 | 현재 조합을 유지. |
| `UseKtx` 제안 | 8 | P3 | 기능·안전 영향이 없는 스타일 권고. KTX만을 위해 의존성을 추가하지 않음. |

이번 실행에서 P0/P1 경고는 없다. lint baseline이나 광범위한 SuppressLint를 추가하지 않았다. 최종 보고서 생성 시 경고 수가 이전 기준보다 1개 줄었지만 실행 환경/manifest warning은 먼저 고쳐졌고 새 코드에서 KTX 제안 1건이 추가되어 차감 결과다.
