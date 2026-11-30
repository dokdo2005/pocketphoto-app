# Printer model compatibility evidence

Priority: P0 PD221; P1 only models whose protocol equivalence to PD221 is demonstrated from captures; P2 other Pocket Photo models; P3 models requiring a distinct protocol. Unverified sibling models do not block PD221 work.

`DataParseHelper.getModelType(String)` recognizes name patterns including PocketPhoto/Pocket Photo and PD221, PD232, PD233, PD238, PD239, PD241, PD251, PD261, PD269, and PC389. Unknown names default to model type 6 (same numeric type as the PD239 mapping), an important limitation of name-based identification. This is app-side name mapping, not proof each firmware revision is compatible. `PocketPhotoDoc` and `DataParseHelper` contain model-specific SPP/connect behavior, especially PC389 settings and early PocketPhoto names.

| Family/name pattern | APK recognizes | Physical validation |
|---|---:|---|
| PocketPhoto / Pocket Photo | yes | pending |
| PD221 | yes | pending |
| PD232 / PD233 | yes | pending |
| PD238 / PD239 | yes | pending |
| PD241 / PD251 | yes | pending |
| PD261 / PD269 | yes | pending |
| PC389 | yes; special settings/OPP-client paths exist | pending |

Media geometry is defined separately from protocol compatibility in [`print-media-profiles.md`](print-media-profiles.md). PC389P/S/SL geometry does not imply transport or print support.

Use the printer's printed model label and firmware string in test metadata; Bluetooth name alone is not a unique hardware identifier.
