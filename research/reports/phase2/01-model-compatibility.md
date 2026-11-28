# 모델 호환성 분석

앱의 이름 parser가 PocketPhoto/Pocket Photo, PD221, PD232, PD233, PD238, PD239, PD241, PD251, PD261, PD269, PC389를 인식한다. 알 수 없는 이름은 모델 타입 6으로 귀결돼 PD239와 수치가 겹치므로 이름 기반 자동 식별은 주의가 필요하다. 이는 문자열 기반 코드 경로가 존재한다는 뜻이며 실제 인쇄 성공 증거는 아니다. PocketPhoto 이름군은 SPP 미연결 허용 경로가 있고 PC389는 설정 프레임 분기가 별도다.

우선순위는 P0=PD221, P1=향후 PD221과 같은 프로토콜이 캡처로 입증된 모델, P2=기타 Pocket Photo, P3=별도 프로토콜 모델이다. PD221을 제외한 모델의 미확인 상태는 PD221 분석/개발을 차단하지 않는다. 현재 11개 이름 패턴 모두 물리 검증 상태는 pending이다. 실기기 표찰, firmware, Android, 원본 앱 버전을 기록하고 OPP 연결/인쇄 및 해당 시 SPP 상태 질의를 별도 사례로 수행해야 한다. 출처: `pocketphoto/DataParseHelper.java#getModelType`, `isSppNotConnectModelCheck`, `document/PocketPhotoDoc.java`.
