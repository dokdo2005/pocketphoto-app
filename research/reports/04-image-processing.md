# 04. 이미지 처리 구조

## 확인된 기능

- 입력: MediaStore gallery, 외부 `ACTION_SEND image/*`, camera intent + FileProvider.
- 회전/EXIF: `PhotoItem.readGeoTagImage()`, `Utils.getOrientationOfImagePath()`, `rotateBitmap()`.
- 편집: 회전, 프레임/letter, 21종 필터, brightness/contrast/saturation, sticker/text sticker, brush, collage, QR code(ZXing), 위치 QR/Google Maps.
- GPU 필터: GPUImage 1.4.1 및 OpenGL ES 2.0. 네이티브 YUV→RGBA/ARGB 함수 2개.
- 저장: 편집 결과를 JPEG quality 100으로 저장하는 경로들이 있고 일부 PNG byte 변환도 있다.

## 인쇄 파일 규칙

`PrintActivity.getPrintFilePath()`가 다음을 수행한다.

1. 파일이 10 MiB 미만인지 검사한다(코드는 `file.length()/1048576 < 10`, 따라서 정확히 10 MiB 미만).
2. jpg/jpeg/svc 확장자이며 `ImageInfo`가 baseline JPEG로 판단하면 원본 파일을 그대로 사용한다.
3. progressive JPEG 또는 기타 확장자는 `Utils.convertFile()`로 decode 후 임시 JPEG quality 100으로 다시 저장한다.
4. `Uri.fromFile()` 문자열을 OPP 계층에 넘기며 MIME은 `image/*`다.

따라서 **프린터 전송 전 고정 pixel size로 리사이즈한다는 증거는 없다**. `pathToOptionBitmap()`의 화면 폭 기반 downsample은 preview/변환 경로이며, 정상 baseline JPEG는 원본 bytes 그대로 OBEX 전송된다.

프린트 preview geometry는 모델별 `PrintMediaProfile`로 분리한다. PD221은 50×76 용지/이미지 영역이다. PC389는 원본 APK에서 paper 63×94, image 59×88 분기가 확인되며, LG guide가 용지 63×94mm 및 dye-sublimation media를 확인한다. PC389 geometry 선택은 preview 용도이며 프로토콜 및 인쇄 지원은 미검증이다. 상세 근거와 경계는 [`print-media-profiles.md`](../protocol/spec/print-media-profiles.md)에 기록한다.

## 모델별 처리

- PC389는 3×4 계열 UI와 별도 preview/image 영역을 사용한다.
- print mode(image-full/paper-full), count, speed는 이미지 raster에 굽기보다 장치 설정/SPP 상태에 보관되는 구조다.
- progressive 판별은 `JNILIB.isProgressive(path)`와 Java `ImageInfo` 양쪽 흔적이 있다.

## 미확인

- 프린터 firmware 내부 crop/scale/color conversion 규칙.
- JPEG chroma subsampling, ICC profile, DPI, 최대 pixel dimension에 대한 하드 제한.
- 편집 결과의 모든 조합에 대한 출력 해상도와 orientation 정확성. Golden image 회귀 테스트가 필요하다.
