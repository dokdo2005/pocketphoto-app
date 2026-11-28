# 인쇄 세션 아키텍처

`core/protocol/PrintSession.kt`의 `PrintSessionManager`가 승인 토큰과 상호 배제 소유권을 관리한다. Android ViewModel의 `actionJob`은 자동 연결, 수동 진단, 인쇄 작업을 직렬화하며 인쇄 진입 시 저장된 OPP/SPP 자동 연결 소켓을 닫는다. 작업 종료 후 기존 조건이 충족될 때 저장 프린터 연결을 복원한다.

인쇄 승인은 임의 UUID 단일사용 토큰이며 대상 peer ID, Profile ID, 파일 canonical path, 바이트 크기, SHA-256에 결합된다. 모델 확인과 용지 준비 동의를 요구한다. 승인 뒤 현재 선택 프린터, 등록 호환성/Profile, 파일 존재/길이/SHA-256을 다시 확인한다. 토큰은 I/O 전에 소진되므로 실패는 재실행을 승인하지 않는다.

OBEX 전송은 `ByteConnection` 스트림 추상화를 사용한다. PD221의 원본 연결 순서에 따라 실제 구현은 OPP RFCOMM을 연 뒤 SPP RFCOMM도 확보하고, OPP 스트림에 OBEX를 수행한다. 인쇄 중 제조사 전용 SPP 명령은 보내지 않는다. 단위 테스트는 FakeConnection을 사용한다. 각 OPP 읽기는 제한 시간 후 소켓을 닫는다. `ObexPutSession`은 협상된 OBEX 최대 패킷 크기에 따라 NAME/TYPE/LENGTH/BODY/END_OF_BODY 헤더를 분할한다.

`TransferAccepted`는 OBEX 최종 성공 응답만 뜻하며 기존 등록 레코드의 인쇄 검증을 `TRANSFER_VERIFIED`로만 기록한다. 물리 인쇄 상태는 별도 `NOT_CONFIRMED`이고 `PRINT_VERIFIED`는 설정하지 않는다. 중간 데이터가 프린터에 도달한 뒤 최종 응답이 없거나 연결이 끊기면 `OUTCOME_UNKNOWN`이다.
