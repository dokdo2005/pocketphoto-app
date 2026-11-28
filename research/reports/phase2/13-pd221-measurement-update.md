# PD221 실측 데이터 업데이트 — 2026-11-28

## 자료 출처

사용자가 제공한 `pd221-diagnostic-20261128-170728.json` 및 `.txt`를 실측 자료로 사용했다. JSON SHA-256은 `d35e513cca0196184645f07d6fcb7b9767f708d31f6618f1c11fd34141b81a01`, TXT SHA-256은 `d2a77bd5a1cb16f1336b08202d195b4b8bc86e6523fcac05eb1ecae81e4771e6`이다. 원본은 저장소에 포함하지 않고 ignored 로컬 capture 보관 경로에 둔다. 공유 가능한 MAC 값은 없다.

## 확인된 앱 계층 동작

- 대상 기기 모델은 사용자가 PD221로 확인했다. 당시 기기명 후보는 `unknown`이었다.
- SDP에서 OPP `00001105-0000-1000-8000-00805f9b34fb`, SPP `00001101-0000-1000-8000-00805f9b34fb` UUID가 관찰됐다.
- OPP 단독 연결, SPP 단독 연결, OPP를 연 채 SPP 연결이 모두 성공했다.
- OBEX CONNECT/DISCONNECT 응답은 각각 0xA0. 원격 최대 패킷 크기는 65280, 앱 협상 크기는 4096, Connection ID는 제공되지 않았다.
- 명시적 사용자 승인 뒤 SPP query `55 55 00 00 01 00 55`를 한 번 보냈고 32바이트 응답을 받았다. MAC 위치 14–19는 원본 앱에서 이미 마스킹됐다. 구조 검증 결과 status 0, print count 3, print mode 0, battery raw 89, firmware 1.3.2, SPP max payload 0.
- 기록된 시간: SDP 6025ms, OPP 408ms, SPP 160ms, OPP→SPP 383ms, OBEX 250ms, device-info 591ms.

## 데이터 품질과 한계

JSON과 TXT의 diagnostic ID가 다르다. JSON은 `6fd652fe-0010-457a-80ac-be42a1b43b8b`, TXT는 `502db37a-55bd-43de-817c-5c77f4b40837`이다. 이는 exporter 결함으로 기록했다. SDP 및 OBEX 로그의 `rxHex` 값은 실제 패킷이 아니라 UUID/요약 문장을 hex 인코딩한 값이다. 따라서 해당 값은 패킷 캡처나 프로토콜 바이트로 취급하지 않는다. SPP 응답은 앱 계층에서 받은 실제 바이트를 나타내며 HCI snoop은 아니다.

당시 인쇄 용지가 없었고 인쇄 요청은 수행하지 않았다. 그 상태에서 status 0이 관찰되었으므로 status 0을 용지 있음/준비 상태로 표시하면 안 된다. 배터리 raw 값의 단위, status 0의 제품 의미, print count가 장치 전체/세션 중 어떤 값인지는 미확인이다. 실제 이미지 PUT, 출력 결과, 품질/완료 상태도 미검증이다.

## 구현 영향

기기명 없이도 프로토콜 검증이 가능해야 하며 UUID 일치만으로 LG 호환성을 확정하지 않는다. 유효한 SPP 프레임과 완료된 프로토콜 왕복을 별도 evidence로 취급한다. 모델명과 인쇄 검증은 각각 독립 상태다. 발견/연결은 자동 인쇄를 유발하지 않는다. 이 측정치는 제한적 프로토콜 검증의 observed fixture로만 반영했다.
