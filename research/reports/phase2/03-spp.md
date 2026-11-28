# SPP 분석

`DataParseHelper.getPocketPhotoApi`에서 명령 prefix, selector, subcommand와 길이 변동 argument를 복원했다. 0=인쇄 준비, 1=장치/이미지 정보 query, 2=설정, 3=취소, 4=업그레이드 준비, 5=bulk transfer, 6=셔터로 앱 호출이 매핑된다. 일부 경로는 32바이트 송신 버퍼를 쓰지만 builder 결과 자체는 7~18바이트 등 다양하다.

응답 구조, checksum, 값의 endian 및 오류 코드 의미를 완전히 확인할 캡처가 없다. firmware 데이터 전송은 MVP/검증에서 제외한다. `tools/spp_parser.py`는 APK가 만든 요청 계열만 분류한다.
