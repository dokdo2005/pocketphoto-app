# Phase 3.1 — 빌드 검증

2026-11-28 로컬 macOS 환경에서 실행. `clean`, 테스트, lint, APK 빌드를 단일 Gradle 실행으로 검증했다.

| 항목 | 확인값 |
|---|---|
| JDK / JAVA_HOME | Zulu OpenJDK 17.0.13 / `/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home` |
| Android SDK | Platform 36 및 Build Tools 36.0.0 설치 |
| Gradle Wrapper | 9.3.1, `gradle-9.3.1-bin.zip`, `validateDistributionUrl=true` |
| AGP / Kotlin / Compose plugin | AGP 9.1.1 / Kotlin 2.2.10 / Compose compiler plugin 2.2.10 |
| Compose BOM / Activity Compose / Lifecycle / Coroutines | 2026.04.01 / 1.13.0 / 2.10.0 / 1.10.2 |
| `./gradlew --version` | Gradle 9.3.1, embedded Kotlin 2.2.21, JVM 17.0.13 |
| `clean` + 테스트 + lint + assemble | `BUILD SUCCESSFUL`, 102 actionable tasks; tests, `lintDebug`, `assembleDebug` 통과 |
| Dependency resolution 및 Kotlin metadata | 성공. Android 모듈 컴파일과 순수 Kotlin/JVM 컴파일 완료 |
| APK manifest/applicationId/SDK | `io.github.dokdo2005.pocketphoto`, min 26, target/compile 36 |
| APK permissions | Bluetooth 관련 권한만 포함. INTERNET/location/외부 저장소 권한 없음 |
| APK 서명 / SHA-256 | APK v2 signature verified; `836fbc525999f77890ae7e3566b65042bf6fc8dceaa855c88af4c74a3b766e4e` |

Lifecycle 2.11.1은 실제 Gradle AAR metadata 검사에서 `lifecycle-runtime-compose`와 `lifecycle-viewmodel-compose`에 compileSdk 37 이상을 요구해 실패했다. 현재 AGP 9.1.1 설정은 API 36까지 지원하므로 compileSdk/AGP/Gradle 전체를 올리는 대신, 안정 버전 2.10.0으로 내려 compileSdk 36을 유지했다. 변경은 최신성 때문이 아니라 재현된 호환성 오류에 대한 최소 조정이다. 최초 컴파일 과정에서 진단 소스의 누락 import 및 Bluetooth API 사용 오류도 발견해 수정했고, 반복 검증을 통과했다.

Lint는 성공했으며 오류는 없다. HTML/XML 보고서에는 기존 UI/manifest 권고 및 새 버전 알림 경고가 남아 있다. 기능 요구와 호환성 근거 없이 이를 자동 업데이트하지 않았다.

## 공식 호환성 근거

- Android Gradle Plugin 9.1.1 기준 Gradle 9.3.1, JDK 17, Build Tools 36.0.0, KGP 2.2.10: [AGP 9.1.1 release notes](https://developer.android.com/build/releases/agp-9-1-0-release-notes).
- AGP 9 built-in Kotlin은 Android modules에서 Kotlin Android plugin을 대체한다. Compose compiler plugin 또는 Kotlin JVM plugin 버전이 2.2.10 이상이면 KGP 버전이 정렬되는지 실제 설정과 빌드에서도 검증한다: [built-in Kotlin migration](https://developer.android.com/build/migrate-to-built-in-kotlin).
- Kotlin KGP 2.2.10의 일반 호환성 표는 Gradle 8.14 및 AGP 8.10.0까지 fully supported로 표기한다. AGP 9.1.1은 built-in KGP 2.2.10을 요구하므로 문서 표만으로 결론 내리지 않고 실제 dependency resolution/compiler result를 기록한다: [Kotlin Gradle compatibility](https://kotlinlang.org/docs/gradle-configure-project.html).
- Compose BOM 2026.04.01 stable release와 Activity Compose 1.13.0 배포: [Compose April 2026 release](https://developer.android.com/blog/posts/whats-new-in-the-jetpack-compose-april-26-release), [Activity release notes](https://developer.android.com/jetpack/androidx/releases/activity). Lifecycle 2.11.1은 배포되어 있으나 현재 compileSdk 36 구성과 호환되지 않아 2.10.0 사용: [Lifecycle release notes](https://developer.android.com/jetpack/androidx/releases/lifecycle). Lifecycle 2.11.0 Compose artifacts require compileSdk 37 and AGP 9.2.0; [AGP 9.2 release notes](https://developer.android.com/build/releases/agp-9-2-0-release-notes) specify Gradle 9.4.1 and JDK 17.
- Gradle 9.3.1은 JDK 17에서 실행 가능: [Gradle Java compatibility](https://docs.gradle.org/current/userguide/compatibility.html).
