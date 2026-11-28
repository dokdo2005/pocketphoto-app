# 01. APK 기본 정보

## 확인된 사실

| 항목 | 값 |
|---|---|
| 파일 | `original/lgpocketphoto.apk` |
| 크기 | 39,928,219 bytes |
| SHA-256 | `737bd11208e990b75feffaae940778c8eaec3f473021fcdebae98dcb2d4ab806` |
| 패키지 / 앱 이름 | `com.lge.media.lgpocketphoto` / Pocket Photo |
| 버전 | `3.2.5-release` / `381` |
| min / target SDK | 16 / 26 |
| DEX | `classes.dex` 1개 |
| ABI | armeabi, armeabi-v7a, arm64-v8a, x86, x86_64, mips, mips64 |
| 설치 위치 | `auto` |

원본은 분석 전·후 동일 해시였고 `unzip -t`를 통과했다.

## 서명

- JAR 서명(v1)만 사용. v2/v3/v3.1/v4 및 SourceStamp 없음.
- 자체 서명 인증서: `CN=lgPocketPhoto, O=LGE, C=ko`, RSA 2048, SHA256withRSA.
- 인증서 SHA-256: `736326f53eb5c8fe48190f33fac8e67307d8fa81ceb963b361b6e01fe8329ae2`.
- 유효기간: 2012-05-24 ~ 2062-05-12.
- 근거: `research/logs/apksigner.txt`, `research/logs/certificate.txt`.

## 권한

`READ/WRITE_EXTERNAL_STORAGE`, `BLUETOOTH`, `BLUETOOTH_ADMIN`, `WAKE_LOCK`, `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE/COARSE_LOCATION`, `NFC`, `CAMERA`, `CLEAR_APP_CACHE`, `READ_LOGS`, `VIBRATE` 및 자체 Maps 권한을 선언한다. `CLEAR_APP_CACHE`, `READ_LOGS`, `ACCESS_BLUETOOTH_SHARE`는 일반 서드파티 앱이 기대대로 얻을 수 없는 시스템/서명급 권한이다.

## 컴포넌트

- Activity 13개: `IntroActivity`(launcher/SEND/NFC), `PermissionSetActivity`, `PocketPhotoActivity`, `GalleryActivity`, `GalleryBucketActivity`, `EditActivity`, `QRCodeActivity`, `InputTextActivity`, `PrintActivity`, `DeviceConnectActivity`, `SettingSubMenuActivity`, `CoachMarkActivity`, `custom.permission.PermissionActivity`.
- Service 2개: `PocketPhotoService`, `oppserver.BluetoothOppService`.
- Receiver 1개: `ConnectDeviceBroadcastReceiver`.
- Provider 2개: Android Support `FileProvider`, `BluetoothOppProvider`.
- Intent filter: 이미지 `ACTION_SEND`, launcher, `https://...*.lgpocketphoto` NFC NDEF, Bluetooth ACL/adapter 상태, USB 상태 및 내부 인쇄 action.

## 하드웨어 요구

필수: Bluetooth, camera, portrait/faketouch, OpenGL ES 2.0. 카메라 autofocus는 선택이다. 위치 feature는 위치 권한 때문에 암시된다. 근거는 `research/logs/aapt-badging.txt`와 `research/decompiled/apktool/AndroidManifest.xml`이다.
