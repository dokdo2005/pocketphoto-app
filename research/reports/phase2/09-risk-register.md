# 위험 등록부

| 위험 | 근거/영향 | 완화/검증 |
|---|---|---|
| 프린터별 프로토콜 차이 | 모델명 분기와 PC389 특수 경로 존재 | 모델/firmware matrix 캡처 |
| SPP 응답 해석 미확인 | 요청 builder는 있으나 유효 응답 표본 없음 | read-only status 캡처 및 schema 검증 |
| OBEX 상호운용성 미확인 | APK의 Continue/Success 분기만 확인 | 단일 패킷 크기부터 단계적 실제 인쇄 |
| 이미지/color 호환성 | 변환/크기 코드만 확인 | 통제 이미지, EXIF/ICC 변형 인쇄 |
| 데이터 개인정보 노출 | HCI snoop/bugreport에는 식별자/개인정보 포함 가능 | 로컬 보관, 비식별 요약만 커밋 |
| 캡처 환경 부재 | 이 실행에서 adb 데몬 권한 거부 | 장치 접근 가능한 테스트 환경에서 Phase 2B 수행 |
| firmware 업데이트 오작동 | bulk transfer와 update command 존재 | 검증 범위/MVP에서 완전히 제외 |
