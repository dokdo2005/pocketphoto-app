# Phase 3 — UI, 권한 및 내보내기

최소 지원 API는 26이다. Android 12 이상에서만 BLUETOOTH_CONNECT 런타임 권한을 요청한다. Bluetooth scan/location 및 광범위 저장소 권한은 선언하지 않는다. 비활성화된 Bluetooth는 Android 시스템 UI로 안내한다.

장치 정보 query는 확인 대화상자의 긍정 버튼에서만 실행되며 한 번 전송 후 재시도하지 않는다. 진단 중 취소하면 활성 작업을 취소하고 socket close를 요청한다. 로그는 최대 300개를 유지한다. JSON/TXT는 SAF로 저장하며 장치 MAC을 마스킹한다.
