# 02. 애플리케이션 아키텍처

## 확인된 사실

- 진입점은 `PocketPhotoApplication.onCreate()` 후 `IntroActivity`다.
- `IntroActivity.onStart()`가 `PocketPhotoService`를 bind하고, 초기 권한/자동 재연결을 거쳐 `PocketPhotoActivity`로 이동한다.
- `PocketPhotoBaseActivity`가 서비스 binding, 권한, 공통 dialog/navigation을 담당한다.
- `PocketPhotoDoc`는 전역 singleton 상태 저장소다. `SharedPreferences`, `ContentResolver`, 연결 장치, 편집 리소스와 화면 상태를 보관한다.
- 사진 목록은 DB를 직접 만들지 않고 `MediaStore.Images`를 query한다(`PocketPhotoImageLoader`). 앱 내부 SQLite 사용은 확인되지 않았다.
- `PocketPhotoService`는 Bluetooth 검색/연결/명령/인쇄를 `PocketPhotoTransfer`에 위임한다. `BluetoothOppService`는 프린터에서 폰으로 오는 OPP 파일 수신용 자체 provider/service 구현이다.
- 외부 라이브러리에는 Android Support 26.1.0, Google Play services 10.2.98, Glide 3.7.0, GPUImage 1.4.1, Gson 2.8.1, Guava 22.0, OkHttp 3.8.0, Otto 1.3.8, ZXing 3.3.0, NineOldAndroids 2.4.0 등이 있다. 버전 근거는 Manifest와 bundled OSS notice다.

```mermaid
flowchart TD
    App[PocketPhotoApplication] --> Intro[IntroActivity]
    Intro --> Main[PocketPhotoActivity]
    Main --> Gallery[Gallery / MediaStore]
    Main --> Edit[EditActivity + EditFragment]
    Edit --> Print[PrintActivity]
    Print --> Manager[PocketPhotoManager]
    Manager --> Service[PocketPhotoService]
    Service --> Transfer[PocketPhotoTransfer]
    Transfer --> OPP[OPP RFCOMM + OBEX image PUT]
    Transfer --> SPP[SPP RFCOMM commands/status]
    Edit --> GPU[GPUImage / native YUV conversion]
    Print --> Progressive[libProgressive JPEG check]
    Main --> Doc[PocketPhotoDoc / SharedPreferences]
    Gallery --> Doc
    Edit --> Doc
```

## 화면 흐름

`IntroActivity → PocketPhotoActivity → Gallery/Edit → Print`가 주 경로다. 설정은 `SettingSubMenuActivity` 안의 fragment들로, QR은 `QRCodeActivity`와 Google Maps/ZXing으로 구성된다. 카메라는 외부 camera intent와 `FileProvider`를 사용한다.

## 코드 기반 추론

`PocketPhotoDoc.getContext()`가 현재 `PocketPhotoBaseActivity` singleton을 참조하고 서비스도 이를 사용하므로 수명주기/메모리 누수에 취약하다. 포팅 시 repository/state holder와 lifecycle-aware UI로 분리해야 한다.

## 미확인

프로세스 종료/회전/저메모리 시 모든 화면의 상태 복원 품질은 동적 검증이 필요하다.
