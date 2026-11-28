# Phase 5.1 이미지 검증

## 코드 변경

이미지 검증 로직을 `ImageValidation` 순수 JVM 구성요소로 분리했다. 입력 허용 크기(10 MiB 미만), MIME allowlist, JPEG SOF/SOS 구조와 완결 EOI, baseline/progressive 구분, EXIF 방향 번호를 검사한다. 이미지 준비는 입력 스트림을 최대 크기까지 제한하며 취소를 확인하고, source/result 임시 파일을 실패·취소 때 제거한다. JPEG 외/Progressive 이미지는 샘플링하여 디코딩하고 baseline JPEG로 바꾸며 투명도를 흰색으로 합성한다.

Baseline JPEG 직접 전송 경로는 이미지 바이트를 변환하지 않고 복사한다. 저장된 원본 EXIF는 보존하지만 미리보기는 방향을 적용한다. 변환 경로에서는 EXIF 회전을 픽셀에 적용하고 JPEG로 저장한다. 출력물도 10 MiB 미만이고 완결된 baseline JPEG인지 확인한다.

## 자동 테스트

새 JVM 테스트 5개가 MIME, 10 MiB 경계, JPEG 포맷 오인/손상/scan 종료, progressive marker, EXIF orientation 6을 검사한다. 앱 테스트 합계는 14개다.

Android instrumentation 테스트는 설치된 테스트 runner/emulator가 없어 구성·실행하지 않았다. 따라서 BitmapFactory의 실기기 포맷별 동작, PNG/WebP 변환, 투명 영역의 실제 픽셀 색, 화면 재구성 중 Bitmap 수명, Content URI 취소 및 임시 파일 삭제는 미검증이다. 장치 테스트 결과를 통과했다고 보고하지 않는다.

## 남은 테스트 필요

Android instrumentation 환경에서 baseline SHA-256 동일성, 실제 progressive JPEG/PNG/WebP 변환, 투명 픽셀 흰색 합성, EXIF preview/변환 방향, 손상 entropy 데이터, URI 읽기 실패/취소/재구성 및 임시 파일 청소를 확인해야 한다. 변환 후 정확히/초과 10 MiB 출력 경계도 Android 인코더 결과로 검증해야 한다.
