# Image payload and acceptance

`PrintActivity.getPrintFilePath()` accepts a file only if `file.length() / 1,048,576 < 10`, with integer division. Therefore files smaller than 10 MiB pass the size gate; exactly 10 MiB and above fail. This is app behavior, not a printer limit.

The app preserves a JPEG when extension contains jpg/jpeg/svc, its detected format is JPEG, and it is not progressive. Progressive JPEG is converted via `Utils.convertFile`; non-JPEG extensions are also converted. Other JPEG edge cases should be checked against `ImageInfo` and converter behavior.

The JPEG inspector reports marker-derived dimensions, progressive/baseline classification, EXIF/ICC marker presence, and the APK size-gate result. It does not decode pixels, validate ICC content, normalize EXIF orientation, or prove printer acceptance. Real dimensions, color behavior, paper type, and printer constraints require controlled prints.
