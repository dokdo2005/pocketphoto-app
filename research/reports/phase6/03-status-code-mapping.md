# Status-code mapping

The application maps status codes from `DataParseHelper.getDeviceStatus()`. These are original-app labels, not independently verified meanings for every PD221 state. The current hardware evidence only includes PD221 code 0, observed while paper was unavailable.

| Code | Original APK label | App display | PD221 hardware evidence |
|---:|---|---|---|
| 0 | available/default | No error reported | Observed; paper unavailable at the time |
| 1 | busy | Busy | Not observed |
| 2, 15 | jam | Paper jam | Not observed |
| 3 | empty | Empty / no paper | Not observed |
| 4 | wrong paper | Wrong paper | Not observed |
| 5 | data error | Data error | Not observed |
| 6 | cover open | Cover open | Not observed |
| 7 | system error | System error | Not observed |
| 8 | low battery | Low battery | Not observed |
| 9 | battery fault | Battery fault | Not observed |
| 10, 12, 22 | high temperature/cooling | High temperature / cooling | Not observed |
| 11 | low temperature | Low temperature | Not observed |
| 13 | excessive file size | File size limit | Not observed |
| 14 | remove paper | Remove paper | Not observed |
| 16 | default “available” in device-info getter; camera-cover label appears in other error/print paths | No specific status mapping (APK default) | Not observed |
| other | default/error handling | Unknown status with raw code retained | Not observed |

Code 0 is never rendered as “paper loaded,” “ready,” or “print successful.” Unknown codes remain visible numerically. Status labels are taken specifically from `getDeviceStatus()`. The original app has separate error-title and print-message mappings, which label 16 as camera-cover related; this differs from its device-info status getter, which falls through to the default available label. The new device-info view uses the conservative unmapped label for 16 and does not use the print UI mapping.
