# Phase 5.1 APK 서명 전략

기존 `v0.1.0-alpha.1` Release APK는 certificate SHA-256 `4ac91027afeb38b5fd1b799df2c2490ec8a36da4c067e33b15512d1485c98704`로 서명되어 있다. 당시 workflow는 hosted runner의 Android Debug 키로 APK를 만들었다. 현재 로컬 Debug APK 인증서는 `69980dfef98cce307d615a7d4bc95150c0cbfab8d2f94e0ae5524c1d4b86ee8e`로 달라 연속성이 없다. 이 Debug APK는 Release 배포본이 아니다.

신규 CI Release는 GitHub Actions의 고정 `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` secrets를 사용하도록 구성했다. 또한 공개 인증서 지문을 고정하는 repository variable `RELEASE_CERT_SHA256`가 필요하며, 실제 APK 지문과 일치하지 않으면 배포가 중단된다. 배포 workflow는 키 누락 시 debug/임의 키로 대체하지 않는다. 빌드 설정은 `assembleRelease`에만 환경의 영속 서명을 적용한다. 생성/백업 및 GitHub 등록 단계는 [서명 가이드](../../../docs/signing-guide.md)에 있다.

해당 secrets 등록 여부는 현재 연결 도구로 조회할 수 없다. v0.2.0-alpha.1 tag/Release를 시도하지 않았다. v0.1 업데이트는 실패할 수 있으므로 기존 앱 제거 후 설치가 필요할 수 있으며, 제거 시 앱 데이터가 삭제된다. 디바이스 업데이트 설치 성공은 아직 확인하지 않았다.
