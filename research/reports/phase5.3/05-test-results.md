# Phase 5.3 검증 결과

## 로컬 검증

| 항목 | 결과 |
|---|---|
| Kotlin/JVM `:core:protocol:test` | 32 tests, 0 failures/errors/skips |
| Android `:core:bluetooth:testDebugUnitTest` | 1 test, 0 failures/errors/skips |
| Android `:app:testDebugUnitTest` | 24 tests, 0 failures/errors/skips |
| Python protocol tools | 9 tests PASS |
| Protocol fixtures | 4 fixtures PASS |
| `lintDebug` | PASS, 0 errors, 14 warnings |
| `assembleDebug` | PASS |
| Debug manifest/signature script | PASS; `io.github.dokdo2005.pocketphoto`, `0.3.0-alpha.1` / code 4, debuggable true |

Debug APK SHA-256: `0ce59919ee6296875d86d851c36445d6f6954642a46c619284dcc63e2621bce6`. Debug signer is Android Debug and is not the Release key. Local APK verification required adding SDK Build Tools 36.0.0 to PATH so `aapt`/`apksigner` were available.

Lint warnings are existing newer-dependency advisories and UseKtx suggestions; this change did not update dependencies solely to chase newer versions. Android instrumentation tests were not run. No physical device PUT was sent.

## Hosted CI

Both hosted runs completed successfully on commit `a234e0b8c37d1e804de433a2f3b9fc82feb20107`:

- Main push CI: [Run 46139744689](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46139744689) — Python tests, fixtures, all three JVM/Android test modules, Android Lint, Debug APK assembly and APK verification passed.
- Tag/release CI: [Run 46140073335](https://github.com/dokdo2005/pocketphoto-app/actions/runs/46140073335) — the same verify job passed, fixed signing configuration and pinned certificate matched, signed Release APK assembled and verified, then prerelease publication succeeded.

Hosted test XML counts correspond to the locally summarized modules above: core:protocol 32, core:bluetooth 1, app 24, all with zero failures/errors/skips. Python tests 9 and fixture validation 4 also passed. Hosted lint and Debug/Release build steps succeeded. The Release verifier confirmed tag/version agreement, applicationId, `debuggable=false`, and signer SHA-256 `970656aa42132a5da6384ae4f31a65fb62d8db7cca9eb374df23b06947a6bc14`.
