# 06. 외부 서비스 및 네트워크 의존성

## 확인된 앱 고유 endpoint

| 용도 | endpoint | 핵심 인쇄 영향 |
|---|---|---|
| firmware check BE/FE | `http://acdnus.lge.com/servlet/CdnCheckBEInfoCmd.cbec`, `...CdnCheckFEInfoCmd.cfec` | 없음(업데이트만) |
| firmware download log | `...CdnSWDownloadStartLogCmd.swd`, `...CdnSWDownloadEndLogCmd.ewd` | 없음 |
| manual | `http://popoguide.lge.com.s3-website-ap-northeast-1.amazonaws.com/html/...` | 없음 |
| privacy | `https://kr.m.lgaccount.com/customer/privacy.html` | 없음 |
| map/geocoder | Google Maps/Geocoder/Play services | QR 위치 기능만 |

FirmwareManager는 OkHttp 3.8.0, 10초 connect/write/read timeout, Base64 payload의 HTTP POST를 사용한다. firmware binary는 응답의 URL에서 Range 단위로 내려받고 checksum을 검사한다.

## 보안/호환성

- firmware와 manual URL이 cleartext HTTP다. target 28 이상 기본 cleartext 차단과 충돌한다.
- WebView는 JavaScript를 켜지만 JavaScript interface는 확인되지 않았다. SSL 오류는 `super`로 위임해 우회하지 않는다.
- 광고 identifier 클래스는 Play services 번들에 존재하지만 앱 코드에서 실제 광고/분석 SDK 초기화는 확인되지 않았다.
- Google Maps API key resource가 포함된다. 키는 보고서에 복제하지 않았다.

## 서버 상태

실제 운영 여부는 이번 정적 분석에서 확인하지 않았다. endpoint에 POST하거나 firmware 데이터를 변경하는 요청도 수행하지 않았다. 핵심 로컬 인쇄 경로는 네트워크 없이 동작하도록 분리되어 있다.

## 권장 방향

Firmware update는 기본 비활성화하고 검증된 HTTPS metadata/서명 체계가 확보된 경우에만 재도입한다. manual/terms는 앱 번들 또는 유지 가능한 HTTPS 페이지로 옮기고, 위치 QR이 필수가 아니면 Google Maps 의존을 제거한다.
