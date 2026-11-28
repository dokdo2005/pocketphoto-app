# 03. 블루투스 및 인쇄 구조

## 결론

BLE는 사용하지 않는다. Bluetooth Classic RFCOMM 소켓 두 개를 동시에 열며, 이미지 인쇄는 OPP UUID `00001105-0000-1000-8000-00805f9b34fb` 위의 자체 OBEX 구현, 장치 정보/설정/상태/펌웨어는 SPP UUID `00001101-0000-1000-8000-00805f9b34fb`를 사용한다.

## 연결과 인쇄 호출 흐름

```mermaid
sequenceDiagram
    participant UI as PrintActivity
    participant M as PocketPhotoManager
    participant S as PocketPhotoService
    participant T as PocketPhotoTransfer
    participant P as Pocket Photo printer
    UI->>M: connectDevice(address)
    M->>S: connectDevice(address, handler)
    S->>T: new + start()
    T->>P: RFCOMM connect OPP 0x1105
    T->>P: RFCOMM connect SPP 0x1101
    T-->>M: sockets connected
    UI->>M: startPhotoTransfer(file://...)
    M->>S: startPhotoTransfer(uri)
    S->>T: runOutput(BluetoothOppBatch)
    T->>P: OBEX CONNECT
    T->>P: PUT NAME/TYPE/LENGTH + JPEG bytes
    P-->>T: Continue(0x90) / OK(0xA0) or error
    T-->>M: progress / complete / fail broadcasts
```

근거: `PrintActivity.startTransfer()`, `PocketPhotoManager.startPhotoTransfer()`, `PocketPhotoService.startPhotoTransfer()`, `PocketPhotoTransfer.SocketConnectThread.run()`, `BluetoothOppObexClientSession.ClientThread.sendFile()`의 Smali.

## 프로토콜 세부

- OPP는 OBEX `CONNECT`, `PUT`, `DISCONNECT`를 Java로 직접 구현한다. PUT header는 NAME(0x01), TYPE(0x42, 현재 `image/*`), LENGTH(0xC3)다.
- 전송 buffer는 협상된 OBEX max packet size다. 최초 chunk 후 50초 지연 timeout message를 걸고, progress message 13/14를 보낸다. 성공 response는 Continue(0x90) 또는 OK(0xA0)다.
- SPP 명령은 대부분 32-byte frame이다. `DataParseHelper.getPocketPhotoApi()`가 `55 55 00 00 CMD SUB 55 ...` 형식을 생성한다.
- 명령 ID: print-ready 0, get-device-info 1, get-image-info 2, set-device-info 3, cancel 4, upgrade-ready 5, bulk-transfer 6, camera-shutter 7.
- 펌웨어 bulk packet은 최대 `sppMaxPayload`, header 10 bytes 뒤 payload가 오며 bytes 7..9에 payload 길이를 넣는다.
- 연결 timeout은 소스에 5초 checker와 별도 20초 `ConnectTask`가 혼재한다. 후자는 실패 시 `BluetoothAdapter.disable()`까지 호출한다.
- 기기 탐색은 classic `BluetoothAdapter.startDiscovery()`와 bonded devices를 사용하고, 이름 문자열로 Pocket Photo 여부를 판별한다.
- 모델: PocketPhoto/PD221/PD232/PD233/PD238/PD239/PD241/PD251/PD261/PD269/PC389. 일부 초기 모델은 SPP 연결 실패를 허용하고 OPP-only로 동작한다.
- 리플렉션 기반 hidden RFCOMM channel 연결은 확인되지 않았다. 공개 `createRfcommSocketToServiceRecord()`를 사용한다.

## 성공/실패 처리

Manager handler가 연결(50/51), progress(60/61), 완료(62), 실패(63), 설정 응답(64/65)을 내부 broadcast로 UI에 전달한다. OBEX 상태 200은 성공이며 490/496/497 등 오류 상태를 사용한다. 명시적 재시도 정책은 SPP connect 1회 추가 시도 외에는 제한적이다.

## 미확인

- 프린터가 실제로 요구하는 JPEG pixel dimension, color profile, EXIF 허용 범위는 코드에 고정값이 없어 실기기 캡처가 필요하다.
- OBEX `sendFile()` Java 복원은 실패했다. 위 결과는 완전 추출된 `research/decompiled/apktool/smali/.../BluetoothOppObexClientSession$ClientThread.smali`로 검증했다.
- 모든 모델/firmware 조합의 SPP payload와 오류 코드는 실기기 검증이 필요하다.
