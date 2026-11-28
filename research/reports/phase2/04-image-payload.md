# 이미지 payload

`PrintActivity.getPrintFilePath`의 크기 게이트는 `length / 1MiB < 10`이다. 10 MiB 미만 통과, 10 MiB 이상 차단. 입력 확장자/디코더 결과에 따라 baseline JPEG는 유지할 수 있으며 progressive JPEG 및 비-JPEG 파일은 `Utils.convertFile` 경로로 변환된다.

실제 프린터 지원 pixel dimensions, EXIF orientation 처리, ICC/color behavior는 코드만으로 확정하지 않는다. JPEG inspector는 marker 구조 기반이며 픽셀 decode 결과나 인쇄 승인을 보증하지 않는다.
