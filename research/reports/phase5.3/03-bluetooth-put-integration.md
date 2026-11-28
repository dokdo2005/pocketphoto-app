# Bluetooth OBEX PUT 연동

인쇄 세션은 등록된 대상의 OPP UUID RFCOMM 소켓과 SPP UUID RFCOMM 소켓을 차례로 확보하고 OPP ByteConnection을 `ObexPutSession`에 전달한다. PD221 원본 앱의 OPP→SPP 연결 순서를 따른다. 인쇄 경로에서 SPP 명령은 보내지 않는다. 파일 스트림으로 JPEG를 청크 단위 읽기 때문에 전체 이미지를 메모리에 올리지 않는다. OPP socket read timeout은 30초다.

OBEX CONNECT 성공 후 응답에서 원격 최대 패킷 크기와 선택적 Connection ID를 얻는다. 전송 최대값은 `min(localMax, remoteMax, packetLimit)`이며 고정 4096 값에 의존하지 않는다. JPEG `NAME=pocket-photo.jpg`, `TYPE=image/jpeg`, `LENGTH`와 BODY/END_OF_BODY를 포함한다. 중간 PUT 응답은 CONTINUE, 최종 PUT_FINAL은 SUCCESS일 때만 승인 처리한다. DISCONNECT 응답은 최선 노력으로 수신하고 소켓은 항상 닫는다.

진행률은 OBEX 응답으로 승인된 바이트 수다. 로컬 OutputStream에 쓴 바이트를 승인 진행률로 세지 않는다. 취소는 소켓을 닫으며 별도 미확인 취소 명령을 보내지 않는다. 최종 응답 유실/시간초과 이후 재전송하지 않는다.

Release 빌드는 실제 Bluetooth PUT 기능 플래그를 강제로 false로 설정한다. Debug 기본값도 false다. 전송 경로의 자동 검증은 Fake/virtual ByteConnection뿐이며 이번 단계에서 PD221에 PUT을 보내지 않았다.
