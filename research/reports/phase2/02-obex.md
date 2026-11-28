# OBEX 분석

Smali의 `BluetoothOppObexClientSession$ClientThread.sendFile`은 NAME(0x01), TYPE(0x42), LENGTH(0xC3)을 설정하고 `ClientSession.put`을 호출한다. 본문은 협상된 OBEX 최대 패킷 크기를 기준으로 전송된다. 응답 처리에 Continue(0x90)와 Success(0xA0)가 등장한다.

이는 APK 구현 증거다. 프린터별 실제 응답 순서, 최대 허용 길이, 오류 응답, 재전송 동작은 캡처하지 못했다. `tools/obex_parser.py`는 완전한 단일 패킷의 기본 헤더를 해독하는 개발 보조 도구로, 스트림 재조립/상태기계가 아니다.
