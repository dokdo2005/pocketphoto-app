# 07. Android 16 호환성

기준은 targetSdk 36이다. 원본 target 26 상태로 설치되는 것과, 현대 target으로 포팅하는 것은 별개다.

| 영역 | 원본 영향 | 예상 수정 방향 |
|---|---|---|
| Bluetooth 권한 | `BLUETOOTH/ADMIN`만 사용 | API 31+ `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT` runtime 권한; legacy 권한 maxSdk 30. 위치 QR과 Bluetooth scan 권한 분리 |
| Bluetooth on/off | `enable()/disable()` 다수 호출 | target 33+ 항상 실패. `ACTION_REQUEST_ENABLE`과 사용자 설정 흐름 사용 |
| Storage | `_data`, raw path, root external storage, READ/WRITE_EXTERNAL_STORAGE | Photo Picker/SAF URI와 `ContentResolver` stream 중심; app-specific temp; 필요 시 `READ_MEDIA_IMAGES` |
| File URI | 외부 camera share 일부는 FileProvider지만 다른 경로는 `Uri.fromFile()` | 앱 내부 OBEX에는 path abstraction, 외부 intent에는 FileProvider/content URI |
| exported | intent-filter 컴포넌트에 `android:exported` 없음 | API 31+ 설치 불가. 모든 component 명시, 내부 provider/service/receiver 기본 false |
| PendingIntent | NFC/notification/alarm이 mutability flag 없음 | `FLAG_IMMUTABLE` 기본, 필요한 경우만 explicit mutable |
| Dynamic receiver | legacy `registerReceiver(receiver, filter)` | target 34+ custom action 수신은 `RECEIVER_NOT_EXPORTED/EXPORTED` 지정 |
| Foreground service | bind service가 나중에 `startForeground`, channel 없음 | user-visible transfer lifecycle 재설계, notification channel/FGS 권한·type·시작 제한 준수 |
| Background | receiver/provider에서 `startService()` | background start 제한 회피; foreground UI 또는 WorkManager/적절한 job 사용 |
| Package visibility | `<queries>` 없음 | 외부 앱을 query하는 실제 경로만 최소 `<queries>` 추가 |
| Cleartext | LG HTTP/WebView URL | HTTPS로 이관 또는 최소 범위 network security config; firmware update 기본 제거 |
| Edge-to-edge | 고정 portrait, legacy layout | target 36에서 edge-to-edge 강제, insets 적용; 600dp+ orientation restriction 무시 대응 |
| Predictive back | `onBackPressed()` 중심 | AndroidX back APIs로 전환 |
| Native/16 KiB | arm64 64 KiB align, x86_64 4 KiB | arm64는 정적 기준 양호; 최종은 modern NDK 재빌드/제거, 16 KiB 실기기 test |
| 64-bit | arm64-v8a/x86_64 있음 | 충족. 불필요한 mips/armeabi 제거 |
| 비공개 API | Bluetooth public API 사용; font field reflection 1건 | font hack 제거. 시스템급 권한/내장 OPP 모사 제거 |

공식 근거: [Android 16 target changes](https://developer.android.com/about/versions/16/behavior-changes-16), [Android 16 all-app changes/16 KiB](https://developer.android.com/about/versions/16/behavior-changes-all), [Bluetooth permissions](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions), [Bluetooth enable/disable change](https://developer.android.com/about/versions/13/behavior-changes-13), [Android 14 receiver rules](https://developer.android.com/about/versions/14/behavior-changes-14), [media storage/photo picker](https://developer.android.com/training/data-storage/shared/media), [foreground service launch](https://developer.android.com/develop/background-work/services/fgs/launch), [intent/exported/PendingIntent](https://developer.android.com/guide/components/intents-filters), [cleartext policy](https://developer.android.com/guide/topics/manifest/application-element).

## 우선 차단 이슈

현대 target으로 단순 재빌드하면 먼저 `android:exported`, Bluetooth runtime 권한, PendingIntent flags, dynamic receiver flags, raw storage paths, notification channel/FGS에서 실패할 가능성이 높다. 그 뒤 Bluetooth 자동 토글과 cleartext firmware가 기능적으로 깨진다.
