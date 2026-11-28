# Phase 5.3 요약

## 범위

v0.3.0-alpha.1에 PD221 대상 RFCOMM OBEX PUT 경로, 승인 1회성 처리, 전송 상태/진행률, 단일 프린터 I/O 소유권 및 개인정보 비식별 로그를 추가한다. v0.2.0-alpha.2에서 실측된 등록 프린터 자동 선택과 OPP/SPP 자동 연결을 보존하며 `registered-printers-v2` 저장소 키와 레코드 형식은 변경하지 않는다.

## 안전 경계

- Release의 `REAL_BLUETOOTH_PUT_ENABLED`는 항상 `false`; 기본 Debug도 잠금이다.
- 전송 코드는 fake/virtual ByteConnection으로 자동 검증한다. CI는 실기기 연결을 하지 않는다.
- 명시적 단일 승인에는 PD221 모델·용지 확인이 필요하며 대상 프린터, Profile, 이미지 경로/크기/SHA-256을 동결한다.
- 전송 직전 파일과 등록 상태를 재검증한다. 승인 토큰은 한 번만 사용한다.
- 실패/응답 유실은 자동 재전송하지 않고 `OUTCOME_UNKNOWN`으로 표시한다.
- 이미지 전송 수락을 물리적 인쇄 완료로 표시하지 않는다.

## 실기기 근거

첨부된 요구 문서에 적힌 측정 요약에서는 v0.2.0-alpha.2에서 자동 연결 370ms, 소켓 정리 후 재연결 292ms, 모두 인쇄/상태 변경 명령 없이 성공한 것으로 기록되어 있다. 요청 문서가 언급한 원본 JSON/TXT 파일은 지정된 Downloads 경로에서 확인되지 않아 원본의 해시/필드 독립 검증은 하지 않았다. Phase 5.3은 실기기 PUT 및 사진 출력을 수행하지 않는다.

## 산출물 상태

최종 커밋 `a234e0b8c37d1e804de433a2f3b9fc82feb20107`, Main CI Run [46139744689](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46139744689), Tag/Release Run [46140073335](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46140073335). Release [v0.3.0-alpha.1](https://github.com/dokdo2005/pocketphoto-app/releases/tag/v0.3.0-alpha.1) 게시 완료. 테스트/Release 세부 정보는 `05-test-results.md`, `06-release-results.md` 참조. Phase 2B-2는 용지 확보 전까지 BLOCKED다. Phase 6/7은 수행하지 않는다.
