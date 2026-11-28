# Fixture 및 도구 검증

`fixtures/inferred/`의 SPP 요청은 decompiled builder에서 유도한 값이며 observed 자료가 아니다. `fixtures/synthetic/`은 테스트 전용 OBEX CONNECT 패킷이다. `fixtures/observed/`에는 물리 캡처가 없음을 기록했다.

도구 실행: `python3 -m unittest discover -s research/protocol/tools/tests -v`. OBEX parser는 패킷 길이와 기본 header 인코딩 검사, SPP parser는 알려진 command prefix 검사, JPEG inspector는 SOF dimensions/progressive 여부/크기 게이트를 검사한다. btsnoop 분석은 원본 링크 계층 레코드까지만 제공하며 완전한 RFCOMM/OBEX 디코더로 간주하지 않는다.
