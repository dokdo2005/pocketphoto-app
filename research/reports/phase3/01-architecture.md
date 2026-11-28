# Phase 3 — 구조 및 경계

Android UI와 진단 상태 관리는 `app`, OS Bluetooth 접근은 `core/bluetooth`, 바이트 수준 프로토콜과 fake transport 테스트는 `core/protocol`에 둔다. protocol 모듈은 Android 클래스에 의존하지 않아 단위 테스트에서 장치 연결 없이 바이트 경계를 검증할 수 있다.

`AndroidBluetoothDiagnostics`는 bonded device 목록을 사용하고 OPP/SPP의 표준 UUID만 허용한다. 연결은 secure RFCOMM API를 사용하고, timeout/cancellation에서 BluetoothSocket을 닫는다. SDP는 ACTION_UUID 브로드캐스트를 기다리며, timeout 시 캐시 UUID는 stale 표시로 전달한다.

화면은 SDP, OPP 연결, SPP 연결, 순차 연결, OBEX 세션, 사용자 확인이 포함된 단일 SPP 정보 query를 개별 동작으로 제공한다. 로그 내보내기는 시스템 문서 선택기를 사용하고 MAC을 마스킹한다.
