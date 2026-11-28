# 09. 위험 및 미확인 사항

| ID | 위험 | 가능성/영향 | 대응 또는 검증 |
|---|---|---|---|
| R1 | 실제 프린터 모델/firmware별 OPP/SPP 차이 | 높음/매우 큼 | PD221~PC389 실기기 matrix와 HCI snoop/앱 log 비교 |
| R2 | `sendFile()` JADX 복원 실패 | 중간/큼 | Smali 기반 unit fixture 작성, 실제 OBEX packet capture로 검증 |
| R3 | JPEG 크기/색공간 규칙 미확인 | 중간/큼 | baseline/progressive, EXIF, ICC, 해상도, subsampling fixture 출력 |
| R4 | SPP command 의미 일부 미확인 | 높음/큼 | request/response golden capture와 모델별 decoder 표 작성 |
| R5 | 오래된 native binary runtime 실패 | 중간/큼 | API 36 16 KiB arm64 test; 조기 순수 구현 교체 |
| R6 | Bluetooth 권한/자동 토글 변경 | 확실/큼 | modern permission UX와 `ACTION_REQUEST_ENABLE` |
| R7 | storage/raw path 의존 | 확실/큼 | URI-first pipeline, app-specific cache, Photo Picker |
| R8 | LG firmware HTTP endpoint 종료/변조 | 높음/큼 | update 기능 비활성, 검증된 HTTPS+서명 없이는 사용 금지 |
| R9 | 원본 asset/code 배포 권리 불명확 | 높음/매우 큼 | 법률 검토, 신규 UI/assets, OSS attribution inventory |
| R10 | OPP receive provider/service 권한/노출 | 높음/중간 | 필요성 재평가; 불필요하면 제거, 아니면 explicit non-exported 설계 |
| R11 | 동적 receiver/implicit broadcast 보안 | 확실/중간 | explicit package/component, receiver export flag, app-local event stream |
| R12 | 구형 라이브러리 CVE/호환성 | 높음/큼 | dependency 재사용 금지, 최신 AndroidX/OkHttp/ZXing 등 선택적 교체 |

## 실기기 검증이 반드시 필요한 항목

- 연결/페어링/재연결/취소와 Bluetooth off/on.
- OPP-only 초기 모델과 OPP+SPP 후기 모델.
- status/error(용지 없음, jam, cover, temperature, battery) 해석.
- 다중 인쇄 count/print mode, PC389 crop 영역.
- 대용량/잘못된 JPEG 및 printer disconnect 중 recovery.
- Android 16 API 36, 16 KiB page device, background/화면잠금 중 transfer.

원본 앱을 실행하지 않았고 실제 프린터도 연결하지 않았으므로 위 항목은 확인된 사실이 아니다.
