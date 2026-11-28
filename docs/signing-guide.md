# Android APK 서명 및 업데이트 안내

## CI 배포 키 설정

`v*` Release workflow는 고정된 업로드 키를 요구한다. 저장소 루트나 빌드 출력에 키를 두지 말고, 신뢰하는 관리 기기에서 별도 백업 위치를 지정해 새 키를 생성한다.

```bash
keytool -genkeypair -v -keystore pocketphoto-release.jks -alias pocketphoto \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -i pocketphoto-release.jks | tr -d '\n' | pbcopy
```

생성 중 keytool이 암호와 인증서 정보를 직접 입력받게 한다. 암호를 명령행 인자로 넣지 않는다. keystore 원본은 오프라인 암호화 백업에 보관한다. GitHub 저장소 `Settings → Secrets and variables → Actions`에 다음 네 개의 **repository secrets**를 등록한다.

- `RELEASE_KEYSTORE_BASE64`: base64로 인코딩한 JKS 전체
- `RELEASE_KEYSTORE_PASSWORD`: keystore 암호
- `RELEASE_KEY_ALIAS`: 위에서 정한 alias
- `RELEASE_KEY_PASSWORD`: alias의 개인 키 암호

서명 인증서를 release 간 고정하기 위해 GitHub Actions **repository variable** `RELEASE_CERT_SHA256`도 등록한다. 아래 명령에서 keytool이 암호를 물으면 화면에 보이지 않게 입력한다. `SHA256:` 뒤의 64자리 값을 복사해 콜론 없이 variable에 넣는다. 이 fingerprint는 공개 인증서 정보이며 Secret이 아니다.

```bash
keytool -list -v -keystore pocketphoto-release.jks -alias pocketphoto
```

Release workflow는 이 고정 fingerprint와 실제 서명 결과를 비교한다. 인증서가 다르거나 variable이 없으면 APK Release 게시를 중단한다. `v0.1.0-alpha.1`은 아래 Debug 인증서로 서명된 이전 배포판이므로 최초 고정 서명 Release와의 fingerprint 불일치는 예상된 마이그레이션이다.

CI는 키 파일을 runner 임시 디렉터리에 권한 제한으로 복원하고, `assembleRelease`에만 사용한다. 누락된 값이 있으면 배포가 실패하며 debug 키나 임시 키로 대체하지 않는다. 비밀번호와 keystore 내용을 로그에 출력하지 않는다.

## 기존 v0.1.0-alpha.1과의 호환성

기존 v0.1.0-alpha.1 APK는 Android 기본 Debug 인증서(SHA-256 `4ac91027afeb38b5fd1b799df2c2490ec8a36da4c067e33b15512d1485c98704`)로 서명되었다. 당시 CI 키는 runner에서 생성된 debug 키이며 재사용 가능한 고정 배포 키로 확인되지 않았다. 현재 로컬 debug 인증서도 이 fingerprint와 다르다. 따라서 새 서명 APK를 v0.1 설치 위에 업데이트할 수 있다고 보장할 수 없다. 기존 앱을 제거한 뒤 새 APK를 설치해야 할 수 있고, 앱 로컬 데이터는 제거 시 사라진다.

v0.2.0-alpha.1은 고정 키를 등록한 뒤 처음 생성한 배포 APK다. v0.2.0-alpha.2와 이후 배포는 동일한 keystore/alias 및 인증서 지문으로 서명해야 업데이트가 가능하다. Release 전 `apksigner verify --print-certs` 결과를 기존 Release 기록과 비교한다. 실제 기기 업데이트 설치는 별도 검증 전까지 완료로 보고하지 않는다.
