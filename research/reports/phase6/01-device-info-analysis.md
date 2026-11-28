# Device-info analysis

`DeviceModel.parseByteData()` in the decompiled APK parses status at byte 7, print count at 8–9, print mode at 10, battery at 11, firmware at 20–22, TMD at 23–25, MICOM at 26–28 and SPP maximum payload at 29–30. The current parser retains these fields and validates the captured 31–32 byte response shape. MAC bytes are masked from logs/exports.

The Phase 6 device-info panel distinguishes the current, user-approved single read from data restored from a saved registration. It labels observation time and validation source. A selected printer change clears current values and loads only that printer's own cached observation. A refresh remains a single request after an explicit confirmation; overlapping Bluetooth actions are serialized and stop/timeout closes sockets without retry. Existing auto-connect and print session ownership remain exclusive.

The PD221 observed fixture records status 0, print count 3, mode 0, battery raw 89, firmware 1.3.2 and SPP payload raw 0; a later real response had battery raw 84. Status 0 was observed when paper was unavailable. These values do not establish ready state, paper presence or print success. Cached record bytes are local; default exports mask the MAC.
