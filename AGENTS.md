# Repository instructions

이 저장소의 현재 단계는 Phase 2: LG Pocket Photo APK 정적 분석에 기반한 통신 프로토콜 명세 및 검증 환경 구축이다. Phase 2 실기기 검증은 실제 프린터와 앱/테스트폰이 확보된 경우에만 수행한다. Phase 3 Android 앱 구현은 별도 요청 전 시작하지 않는다.

- `original/lgpocketphoto.apk`를 수정, 재서명, 삭제하지 않는다.
- 구현 코드는 Phase 2가 명시적으로 시작되기 전에는 작성하지 않는다.
- 생성된 역컴파일 결과는 `research/decompiled/`, 네이티브 추출물은 `research/native/`에 둔다.
- 보고서는 한국어로 작성하고, 사실·추론·미확인 사항을 구분한다.
- 프로토콜 관련 결론에는 원본 클래스/메서드 또는 Smali 경로를 근거로 남긴다.
- fixture에는 observed/inferred/synthetic 근거 등급을 명시한다. 실제 캡처가 없으면 observed 자료를 만들지 않는다.
- HCI snoop 및 bugreport는 개인 정보가 들어갈 수 있으므로 로컬 비공개로 관리하고 원본을 커밋하지 않는다. 수집 도구는 설정을 자동 변경하지 않는다.
- P0 실기기는 PD221이다. 사용자 승인 없이 프린트/PUT 명령을 전송하지 않는다. 용지 없는 상태에서 반복 인쇄를 금하고 firmware update, 공장 초기화, 미확인 상태 변경, 안전장치 우회를 수행하지 않는다. 연결 성공은 인쇄 성공으로 간주하지 않는다.
- 펌웨어 서버에 쓰기 요청을 보내거나 프린터 펌웨어를 변경하지 않는다.
- 원본 APK와 추출 바이너리를 외부 서비스에 업로드하지 않는다.
