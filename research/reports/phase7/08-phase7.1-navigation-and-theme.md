# Phase 7.1 — 하단 내비게이션과 테마 설정

## 변경 사항

- 하단 메뉴를 홈·프린터·설정 3개로 정리하고 Material 3 `NavigationBar` / `NavigationBarItem`을 유지했다.
- 선택 상태는 채운 홈·프린터·설정 VectorDrawable, 미선택은 외곽선 아이콘으로 표시하며 크기는 24dp다. Material 3 선택 인디케이터와 기존 메뉴 라벨을 사용한다. 편집과 미리보기는 기존 홈/버튼 흐름으로 계속 접근한다.
- 앱 설정은 시스템 테마 스위치와 라이트/다크 스위치로 표시한다. 시스템 테마를 사용하면 수동 테마 스위치를 비활성화한다. 기존 SharedPreferences `KEY_THEME`와 `SYSTEM`/`LIGHT`/`DARK` 값 체계를 유지해 이전 설정을 복원한다.
- NFC 설정도 Material 3 Switch로 통일했다. 설정 화면을 화면 설정, 연결 설정, 앱 정보로 나누고 스위치 행에 56dp 최소 터치 높이를 제공했다.
- 로컬 VectorDrawable을 사용했으며 아이콘 전용 외부 라이브러리는 추가하지 않았다.

## 검증 범위

`ThemeChoiceTest`는 시스템 설정 우선과 수동 Light/Dark 매핑을 확인한다. 기존 테마 저장·복원 경로와 `isSystemInDarkTheme()` 연동은 코드 검토 및 앱 빌드로 확인한다. 실제 기기에서 시스템 테마 변경, 재실행 복원 및 내비게이션 인셋의 시각적 확인은 계측 기기 부재로 별도 미검증 항목이다.

Bluetooth, NFC 프로토콜, 등록 데이터 및 실제 Bluetooth PUT 잠금 정책은 변경하지 않았다.
