# Phase 3.1 — 자동 테스트 결과

| Test suite/module | Executed | Passed | Failed | Skipped |
|---|---:|---:|---:|---:|
| core:protocol (Kotlin/JVM) | 23 | 23 | 0 | 0 |
| core:bluetooth (Android local unit tests) | 1 | 1 | 0 | 0 |
| app (Android local unit tests) | 1 | 1 | 0 | 0 |
| Python protocol tools | 9 | 9 | 0 | 0 |
| protocol fixtures | 3 | 3 | 0 | 0 |

위 수치는 로컬 clean build에서 생성된 Gradle JUnit XML, Python unittest, fixture validator 결과다. Gradle test XML 및 HTML reports는 Actions에서 `pocketphoto-unit-test-reports` Artifact로 보존하도록 설정했다. Python suite 결과는 9 tests, `OK`; fixture validator는 inferred 2개 및 synthetic 1개 모두 `OK`.
