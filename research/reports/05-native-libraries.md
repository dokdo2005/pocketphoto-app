# 05. 네이티브 라이브러리

## 목록과 JNI

모든 7 ABI에 `libProgressive.so`, `libgpuimage-library.so`가 있어 총 14개다.

| 라이브러리 | Java 연결 | 용도 |
|---|---|---|
| `libProgressive.so` | `JNILIB.isProgressive(String)` | JPEG progressive 판별/내장 JPEG decoder 계열 |
| `libgpuimage-library.so` | `GPUImageNativeLibrary.YUVtoARBG/YUVtoRBGA` | 카메라 YUV pixel 변환 |

공통 동적 의존성은 `liblog.so`, `libstdc++.so`, `libc.so`, `libm.so`, `libdl.so`다. 비공개 vendor library 의존은 확인되지 않았다.

## ELF 페이지 정렬

- arm64-v8a 두 파일: LOAD `p_align=2**16`(64 KiB). 16 KiB 배수이므로 정적 정렬 기준을 만족한다.
- mips/mips64: 64 KiB.
- armeabi/armeabi-v7a/x86/x86_64: 4 KiB. 특히 x86_64는 16 KiB native page 장치에서 compatibility mode 또는 재빌드가 필요할 수 있다.
- 원본 APK의 `.so`는 모두 ZIP에서 deflate 압축되어 있다. Build Tools 36의 `zipalign -c -P 16 -v 4`는 성공했지만, 이는 ELF LOAD 정렬과 별개다.

## 재사용 평가

- arm64 binary는 64-bit와 16 KiB ELF alignment 면에서 재사용 가능성이 높다.
- 다만 2017년대 NDK 산출물이고 `libstdc++.so` 의존, 실제 API 36 loader/GPU/기기 검증 전에는 호환을 보장할 수 없다.
- `libProgressive.so`는 Android `BitmapFactory`/JPEG marker parser로 쉽게 대체 가능하다.
- GPUImage native YUV 함수는 현대 GPUImage, CameraX/ImageAnalysis, libyuv 또는 순수 Kotlin/RenderEffect 대체가 가능하다.
- 권장: Phase 2 초기에는 arm64 바이너리로 동작 기준을 확보하되, 최종 앱에서는 두 native 의존성을 제거/현대 소스로 교체한다.

근거: `research/logs/native-analysis.txt`, `research/logs/zipalign-16k.txt`, `research/decompiled/jadx/sources/.../JNILIB.java`, `GPUImageNativeLibrary.java`.
