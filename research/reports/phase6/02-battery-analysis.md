# Battery analysis

The APK parser stores response byte 11 as an unsigned integer (`DeviceModel.parseByteData()` and `getBattery()`). `SettingSubListTypeAdapter` displays positive values as the raw integer followed by `%`; zero is displayed as `5%`. The battery icon uses coarse thresholds at 20, 40, 60, 80 and 90. Its alert-description branch is inconsistent with those thresholds (`battery >= 40 || battery < 20`), so this should not be copied as a dependable low-battery rule.

Static source shows the APK's percentage-style presentation and icon thresholds, but does not prove that the protocol unit is percent. PD221 observed values 89 and 84 are therefore stored and shown as raw values in this app. No 0–100 clamping, percentage conversion, charging-state inference or battery health claim is made. No charging flag was identified in the device-info parser/UI path reviewed for this phase.

Source anchors: `research/decompiled/jadx/sources/com/lge/media/lgpocketphoto/model/DeviceModel.java` (`getBattery`, parser byte 11) and `.../adapter/SettingSubListTypeAdapter.java` (battery text/icon logic).
