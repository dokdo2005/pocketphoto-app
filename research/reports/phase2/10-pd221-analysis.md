# PD221 집중 분석 결과

## 현재 보유/실측 상태

사용자 제공: LG Electronics Pocket Photo PD221 실기기 보유, 용지 미보유, firmware/Bluetooth 연결/원본 앱 실행 가능 여부 미확인. 이번 단계에서는 실기기에 접속하거나 명령을 보내지 않았다. 따라서 아래 내용은 원본 APK 정적 분석이며, 실측값은 아직 없다.

## 정적 분석에서 확인된 PD221 경로

- 모델 타입은 2이며 기기명 문자열에 `PD221`이 포함되면 식별된다. discovery 및 기기 필터에 PD221 문자열이 포함된다.
- RFCOMM OPP `00001105-0000-1000-8000-00805f9b34fb`와 SPP `00001101-0000-1000-8000-00805f9b34fb` 모두 연결한다. SPP 미연결 허용은 `PocketPhoto` / `Pocket Photo` 이름에 한정되므로 `PD221` 이름 장치는 SPP가 실패하면 APK가 연결 실패 처리한다.
- OPP/OBEX PUT을 통해 인쇄 파일을 보낸다. 헤더는 NAME/TYPE/LENGTH다. 앱 소스에서 PD221 전용 MIME/file-name 강제 규칙은 확인되지 않았다. content URI는 provider display name/MIME을, file URI는 basename/호출자 MIME을 사용한다.
- SPP device-info 요청은 bytes `55 55 00 00 01 00 55`를 생성한다. 응답 parser는 status byte 7, battery byte 11, firmware version bytes 20–22 등을 읽는다. 이는 parser 코드 확인이며 PD221이 해당 응답을 반환했다는 뜻은 아니다.
- 공통 status parser는 3을 용지 없음/empty로 표현한다. PD221에서 코드 3을 보내는지는 미확인. 억지로 용지 없음 상태를 유발하지 않는다.
- `isFwNotSupportDevice()`가 PD221을 포함하고, firmware update check는 이를 취소한다. PD221 업데이트 기능은 원본 앱에서 비활성 경로다.
- PD221 용지/이미지 치수는 PC389 이외 기본값인 50×76 / 50×76을 반환한다. 이는 UI/앱 내부 값이며 실제 지원 해상도 확정값이 아니다. 앱의 10 MiB 미만 파일 크기 제한 및 JPEG 변환은 공통이다.
- PD221 이름은 USB-model 보조 분기에도 포함된다. 해당 USB auto-time-off 배수 분기를 Bluetooth 동작과 혼동하지 않는다.
- `PrintActivity.startTransfer()`는 전처리 후 OPP file URI를 바로 보내며 SPP print-ready selector 0 명령을 호출하지 않는다. 화면/연결 callback에서는 device-info query가 앞설 수 있다. 정적 코드에서 별도 선행 인쇄 명령을 찾지 못했으며 실제 장치의 선행 상태 조회 필요 여부는 미확정이다.

## PD221에서 답하지 못한 항목

실제 기기명, SDP 레코드/채널, RFCOMM 성공 여부, OBEX CONNECT/DISCONNECT 응답, SPP 응답 길이와 바이트, 실측 배터리/firmware 값, empty-paper 상태 값, 타임아웃 및 재연결은 미측정이다. Android 앱에서 최초 연결 시 어떤 요청이 자동으로 발생하는지도 로그/캡처로 확인해야 한다.

다른 모델의 PC389 또는 일반 PocketPhoto 동작을 PD221의 증거로 대체하지 않는다. 권장 순서는 용지 없는 비파괴 검증 → 확인된 read-only 정보 query → 용지 확보 후 실제 출력 검증이다.
