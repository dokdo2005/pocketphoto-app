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

Pending push of the verified source/tag. Record the actual Actions URL and hosted build/test output here after completion. The signed Release workflow must independently verify tag/version/manifest and the pinned fixed-certificate fingerprint before publication.
