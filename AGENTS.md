# Repository instructions

현재 단계는 Phase 4/5: PD221 실측 결과 반영 및 이미지 인쇄 MVP 구현이다. 기존 진단 앱은 유지하고, OBEX PUT은 가상 전송 테스트만 수행한다. 사용자 별도 승인 전까지 실기기에 PUT/인쇄 데이터를 전송하지 않는다. 실제 인쇄 기능은 기본 잠금 상태로 둔다.

- `original/lgpocketphoto.apk`를 수정, 재서명, 삭제하지 않는다.
- 생성된 역컴파일 결과는 `research/decompiled/`, 네이티브 추출물은 `research/native/`에 둔다.
- 보고서는 한국어로 작성하고, 사실·추론·미확인 사항을 구분한다.
- 프로토콜 관련 결론에는 원본 클래스/메서드 또는 Smali 경로를 근거로 남긴다.
- fixture에는 observed/inferred/synthetic 근거 등급을 명시한다. 실제 캡처가 없으면 observed 자료를 만들지 않는다.
- HCI snoop 및 bugreport는 개인 정보가 들어갈 수 있으므로 로컬 비공개로 관리하고 원본을 커밋하지 않는다. 수집 도구는 설정을 자동 변경하지 않는다.
- P0 실기기는 PD221이다. 사용자 승인 없이 프린트/PUT 명령을 전송하지 않는다. 용지 없는 상태에서 반복 인쇄를 금하고 firmware update, 공장 초기화, 미확인 상태 변경, 안전장치 우회를 수행하지 않는다. 연결 성공은 인쇄 성공으로 간주하지 않는다.
- 펌웨어 서버에 쓰기 요청을 보내거나 프린터 펌웨어를 변경하지 않는다.
- 원본 APK와 추출 바이너리를 외부 서비스에 업로드하지 않는다.
- 인쇄용 프로토콜 구현은 Phase 4/5 범위에서 허용하나 앱의 실제 프린터 전송은 잠금 상태로 유지한다. 실기기/CI에서는 PUT을 호출하지 않는다.
- SPP device-info query는 사용자 확인 대화상자 수락 후 1회 전송한다. 자동 재시도하지 않는다.
- Bluetooth address 및 SPP response의 MAC은 기본 로그/내보내기에서 마스킹한다.
- 소켓 blocking I/O는 메인 스레드에서 하지 않으며 cancel/timeout 시 소켓을 닫는다.
- 실기기/캡처 검증이 없는 결과는 STATIC_VERIFIED/UNKNOWN으로 유지하고 하드웨어 검증 완료로 표시하지 않는다.
