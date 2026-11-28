# 자동 연결 실기기 근거

## 사용자 제공 측정 요약

Phase 5.3 첨부 문서가 참조한 `pd221-diagnostic-20261128-195834.json` 및 `.txt`의 요약은 Android 17 / SDK 37에서 페어링 기기 6대, unknown 기기명, 사용자 확인 PD221, 등록 및 `PROTOCOL_VERIFIED`, 자동 프린터 선택 성공을 기록한다. 두 차례 OPP/SPP 자동 연결은 각각 370ms 및 292ms였고, 소켓 정리 후 재연결이 성공했다. 인쇄/상태 변경 명령은 전송하지 않았으며 인쇄 검증은 `NOT_TESTED`다.

## 증거 한계

요구 문서가 언급한 파일은 `/Users/lwh-mac/Downloads/`에서 찾지 못했다. 따라서 이 보고서는 원본 JSON/TXT를 직접 파싱하거나 무결성 해시를 대조한 재현 검증이 아니며, 첨부된 작업 설명의 사용자 제공 결과를 기록한다. 원본 진단 로그는 Git에 추가하지 않는다.

## 구현 회귀 보호

Phase 5.3은 paired device refresh, 등록 저장소, `choosePrinterId`, `connectSavedPrinter` 자동 연결 코드를 재작성하지 않았다. 등록 데이터 저장 이름과 13필드 인코딩 형식도 유지했다. 기존 `PrinterProfilesTest`와 앱 단위 테스트 결과는 `05-test-results.md` 참조.
