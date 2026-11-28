# Phase 3.1 — PD221 실기기 검증 준비 상태

상태: NOT READY — 로컬 검증은 성공했다. 변경분의 성공한 GitHub Actions 실행과 다운로드 가능한 검증 APK를 아직 확보하지 않았다.

실물 PD221은 보유되어 있으나 용지가 없고 Android host pairing/original app environment/firmware version은 확인되지 않았다. 이 단계에서는 실제 인쇄 및 상태 변경을 수행하지 않는다. Bluetooth protocol checks가 통과하더라도 인쇄 성공이나 firmware/model compatibility로 일반화하지 않는다.

실기기 준비 완료는 CI unit tests, lint, assemble, APK manifest/signature/hash verification이 성공하고 Artifact를 확보한 뒤에만 다시 판정한다.
