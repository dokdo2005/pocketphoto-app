# Phase 5.1 요약

## 상태

코드 검토와 로컬 검증은 완료했다. 앱 진단/이미지 준비 APK는 빌드되어 manifest 및 debug 서명 검증을 통과했다. GitHub Actions Run은 성공했다. v0.2.0-alpha.1 Release는 아직 배포하지 않았다. 기존 Release 인증서와 다른 임의 debug 키로는 업데이트 가능한 배포를 만들 수 없고, 지속 배포 키를 위한 GitHub secrets 확인·등록이 필요하다.

## 검증 결과

- Kotlin/JVM: `core:protocol` 28/28 통과.
- Android 단위 테스트: `core:bluetooth` 1/1, `app` 14/14 통과(신규 이미지 검증 테스트 5개 포함).
- Python 프로토콜 도구: 9/9 통과.
- Fixture 검증: 4개 통과.
- Android Lint: 오류 0, 경고 18. 모두 P3 의존성 버전 알림 또는 KTX 스타일 제안이다.
- `lintDebug`, `assembleDebug`, manifest 및 서명 검증 통과.
- APK SHA-256: `2b8bb0e6151938ce5530c7bbead2a0256e9caad6d8005260b0c2c0cc5cd9017b`.
- 로컬 Debug 인증서 SHA-256: `69980dfef98cce307d615a7d4bc95150c0cbfab8d2f94e0ae5524c1d4b86ee8e`. CI runner Debug 인증서 SHA-256: `de4f9adfa94db9f8f1ce5ef0cc781caeda5703c431acc33341a86d096a758634`. CI APK SHA-256: `b449874d0c7f3f54718d5f3b8d6f4b129e122d12048b583d4a9a60d581261b39`.

Android Bitmap/Content URI 변환을 구동하는 instrumentation 테스트는 아직 추가 또는 실행하지 않았다. JVM 테스트는 JPEG marker, 크기/MIME 경계, EXIF 판별만 검증한다. 실제 이미지 변환, 프린터 자동 연결 및 인쇄는 하드웨어 검증 전이다.

## 배포 조건

`docs/signing-guide.md`에 영속 Release 키 설정 절차를 기록했다. 필수 Actions secrets가 등록되기 전에는 tag를 만들거나 Release를 생성하지 않는다. CI workflow는 비밀 키가 없을 때 배포를 실패 종료하도록 바뀌었다. 이메일 전송 또는 보고서 업로드 workflow는 없다.
