# SPP command channel

## Frame templates confirmed in APK

`DataParseHelper.getPocketPhotoApi(int...)` produces a family beginning `55 55 00 00`, followed by command, subcommand, and (for these constructors) marker `55`; some constructors append argument bytes. Queries 1/0 and 1/1 are 7 bytes. Cancel command 3 has a subcommand parameter; upgrade-ready command 4 has a subcommand and three version bytes; bulk-transfer command 5 has subcommand; shutter command 6 has one parameter. Print-ready command 0 includes six argument bytes. Device settings command 2 includes settings and may be 12, 16, or 18 bytes depending on model and configuration. See `DataParseHelper.java#getPocketPhotoApi` and the inferred fixture.

The transfer code often pads command writes to 32 bytes; padding behavior is call-site dependent. The parser reports template bytes and length without assuming all 32-byte records use zero padding or interpreting response frames.

| Command byte | App label / use | Confidence |
|---|---|---|
| 0 | print-ready request, six arguments | APK confirmed |
| 1, sub 0 | get device info | APK confirmed |
| 1, sub 1 | get image info | APK confirmed |
| 2, sub 0 | set device settings | APK confirmed |
| 3 | cancel, subcommand argument | APK confirmed |
| 4 | firmware-upgrade ready, version bytes | APK confirmed |
| 5 | firmware bulk transfer | APK confirmed |
| 6 | camera shutter request | APK confirmed |

Labels come from app call sites; response payload schema, checksums, error values, and stateful semantics remain unverified. Firmware transfer is excluded from hardware validation.
