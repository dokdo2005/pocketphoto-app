# Phase 3 — 프로토콜 구현

OBEX encoder는 RFCOMM transport 위에서 CONNECT 요청을 보내며, 성공 응답의 최대 패킷 크기와 Connection ID를 읽고 DISCONNECT를 수행한다. 입력 응답 길이에 상한을 두고 응답 코드/패킷 경계를 검사한다. OBEX PUT이나 이미지 데이터 전송 코드는 포함하지 않는다.

SPP 정보 query는 Phase 2 정적 분석에서 추출한 `55 55 00 00 01 00 55` 한 종류뿐이다. 수신은 기대하는 제한 길이까지만 읽고 timeout/EOF/불완전 응답을 오류로 남긴다. 완전한 응답만 정적 parser에 전달한다. 이 명령의 용지 없음 상태 응답과 PD221 실기기 반환 바이트는 아직 관측하지 않았다.
