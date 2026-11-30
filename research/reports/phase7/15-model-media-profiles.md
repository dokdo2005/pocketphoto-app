# Model-specific print media profiles

## Scope

This follow-up separates physical paper dimensions from the printable image area and binds prepared images and print approvals to the selected printer media profile. It does not add a new release, enable real Bluetooth PUT, or establish PC389 protocol or physical print support.

## Media definitions and evidence

| Model | Technology | Physical paper | Image area | Evidence / status |
|---|---|---:|---:|---|
| PD221 | ZINK | 50 × 76 mm | 50 × 76 mm | Existing original APK analysis and observed hardware context; existing crop behavior preserved |
| PC389P / PC389S / PC389SL | Dye sublimation | 63 × 94 mm | 59 × 88 mm | Paper and technology confirmed by the [LG PC389 user guide](https://popoguide.lge.com/download/PC389_KOR_WEB.pdf); image area from the original APK `getPrintImageSize()` model branch |
| Unknown model | Unconfirmed | Unknown | Unknown | No dimensions are inferred |

The PC389 definition is geometry-only. Its Bluetooth transport, SPP commands, image transfer, and physical output remain unverified. Its registration profile therefore does not claim OBEX or print support. The original APK analysis is summarized in `research/protocol/spec/print-media-profiles.md` alongside the model-specific source notes.

## Implementation

- Added `PrintMediaProfile` to represent paper dimensions, image-area dimensions, and print technology independently.
- Profile-driven crop and image sizing now use the selected printer's image-area ratio. The editor no longer assumes a 50:76 ratio when the model is unknown.
- Print preview draws the physical paper frame and the separately defined image area.
- Prepared JPEG metadata records the printer and media profile. Printer changes trigger rendering from the unmodified source, and print approval is rejected if the profile changed or the prepared image does not match it.
- Original-ratio baseline JPEG reuse remains available when no pixel transformation is needed; transformed fill/fit/custom crops are rendered to the selected image-area ratio.
- Changing a confirmed model/profile invalidates prior protocol evidence. PC389 selection only enables geometry preview and does not authorize an SPP request or print.
- Existing Bluetooth/NFC paths and the real Bluetooth PUT release lock remain unchanged.

## Verification

Local command:

```text
./gradlew --no-daemon :core:protocol:test :core:bluetooth:testDebugUnitTest :app:testDebugUnitTest lintDebug :app:assembleDebugAndroidTest assembleDebug --console=plain
```

Result: `BUILD SUCCESSFUL`.

- `core:protocol`: 35 tests passed.
- `core:bluetooth`: 1 test passed.
- `app`: 39 tests passed.
- Android Lint: 0 errors, 21 warnings, 2 hints. The warnings are 8 `UseKtx`, 6 `GradleDependency`, 4 `NewerVersionAvailable`, 3 `AndroidGradlePluginVersion`, and 2 `AutoboxingStateCreation` findings.
- Debug APK and Android instrumentation APK compilation succeeded.
- Instrumentation tests were not executed: the local ADB daemon could not start its smartsocket listener in this environment (`Operation not permitted`).
- `git diff --check` passed.

No GitHub Release/tag was created. PC389 actual transport and physical printing remain unverified; no actual print was attempted.
