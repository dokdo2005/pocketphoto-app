# 용지 잔량 지원 조사

## 원본 APK의 명령 경로

`research/decompiled/jadx/sources/com/lge/media/lgpocketphoto/pocketphoto/DataParseHelper.java`의 `getPocketPhotoApi()`에서 확인되는 공통 SPP 패킷은 장치정보 요청(케이스 1), 또 다른 상태/이미지 요청(케이스 2), 장치 설정값 전달(케이스 3), 인쇄 취소 및 펌웨어/카메라 관련 명령이다. `PocketPhotoManager.requestDeviceInfo()`는 케이스 1을 전송하며, 이 요청의 PD221 실측 응답 필드는 상태, 인쇄 횟수, 모드, 배터리, 버전 등이다. 용지 수량 필드는 없다.

`DeviceModel.parseByteData()`에서 byte 8–9는 `KEY_PRINT_COUNT`로 저장된다. `PocketPhotoDoc.getMainInfoString(31)`은 이 값을 페이지/인쇄 횟수로 표시한다. 이는 프린터에 남은 인화지 매수가 아니다. `PrintActivity.setPrintPaperCount()`는 인쇄 화면에서 사용자가 보내려는 매수를 1–2장 범위로 설정하는 UI 로컬 상태이며, 프린터 용지 잔량 조회가 아니다.

검토한 SPP 요청 생성 및 device-info 파서에서 프린터 잔량 전용 읽기 명령, 응답 필드, 용지 장착 수량 필드를 찾지 못했다. 이 결론은 원본 앱의 정적 분석 범위다. 알 수 없는 명령을 PD221에 보내 확인하지 않았다.

## 오류 상태

APK의 `DataParseHelper.getDeviceStatus()`는 status 3을 용지 없음, 2/15를 jam, 4를 잘못된 용지, 6을 덮개 열림, 14를 용지 제거 상태의 원본 앱 문구로 연결한다. 이 의미는 APK 파생 정적 분석이며 모든 코드가 PD221에서 하드웨어 검증된 것은 아니다. 기존 실측에서 PD221 status 0은 용지가 없는 당시에도 관찰되어 “오류 보고 없음”만 뜻하도록 유지한다. 새 2026-11-28 로그에는 SPP device-info 응답이 없다.

## 결론

실제 남은 용지 매수를 직접 조회할 수 있다는 근거는 확보되지 않았다. Phase 7에서는 용지 잔량 기능과 UI/저장 모델을 만들지 않는다. 누적 인쇄 횟수로 잔량을 계산하지 않고, 앱 카운터·수동 매수 입력·교체 이력·추정치 기반 제한도 추가하지 않는다. 기존 프린터 정보의 인쇄 횟수 필드와 상태 코드 오류 표시는 보존한다.
