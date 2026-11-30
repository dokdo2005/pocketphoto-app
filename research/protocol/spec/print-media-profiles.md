# Model-specific print media profiles

## Separation of dimensions

`paperWidthMm` / `paperHeightMm` describe the physical sheet. `imageAreaWidthMm` / `imageAreaHeightMm` describe the image frame returned by the original APK's `getPrintImageSize()` path. The editor crop and generated JPEG use the image-area ratio. The print preview uses the physical paper ratio and places the image frame within it. These dimensions do not establish a printer's actual printable pixels, internal scaling, or output quality.

| Profile | Technology | Physical paper | Image area | Protocol and physical print status |
|---|---|---:|---:|---|
| PD221 ZINK | ZINK | 50 × 76 mm | 50 × 76 mm | Existing PD221 protocol path retained; physical printing remains unverified |
| PC389 Snap geometry | Dye sublimation | 63 × 94 mm | 59 × 88 (original APK dimensions) | Geometry only; PC389 transport and printing remain unverified |
| Unknown | Unknown | not assigned | not assigned | No paper ratio is inferred |

LG's [PC389 user guide](https://popoguide.lge.com/download/PC389_KOR_WEB.pdf) identifies PC389P, PC389S, and PC389SL, describes dye-sublimation media, and specifies 63 × 94 mm paper. The 59 × 88 image frame comes from static analysis of the original APK's `getPrintImageSize()` model branch; it is not a claim about physical print validation. The same APK branch uses 63 × 94 for `getPrintPaperSize()` and 50 × 76 defaults for other model types. The new application assigns that default only to a user-confirmed PD221 profile; an unknown model gets no assumed dimensions.

## Application behavior

- `PrinterProfileRegistry.PD221` owns the PD221 ZINK media profile and existing verified transport metadata.
- `PrinterProfileRegistry.PC389` is a geometry-only profile for manually confirmed PC389P / PC389S / PC389SL labels. Its OPP/SPP UUIDs are unset, OBEX and image-transfer support remain `UNVERIFIED`, and print validation remains `NOT_TESTED`.
- The diagnostic model confirmation for PC389 is explicitly for preview geometry only. Changing model confirmation invalidates protocol evidence when the confirmed model/profile changes.
- A prepared JPEG records both printer profile ID and media profile ID. Selecting another printer/profile re-renders from the immutable source and edit state. Print approval checks the bound profile and media ID in addition to its existing printer, image identity, length, and digest checks.
- Unknown printers can be previewed at original-image ratio, but their JPEG is unbound and cannot pass print approval. PC389 stays outside the PD221-only print path.
- Original-aspect, unedited baseline JPEG reuse remains available only when the edit and EXIF policy allow it. That file is still bound to the currently selected confirmed media profile; without one it cannot be approved for transfer.

Actual Bluetooth PUT remains locked in Release. No PC389 Bluetooth transport, SPP commands, or physical printing were added or validated.
