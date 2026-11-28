# Command reference

| Bytes | Meaning supported by APK evidence | State |
|---|---|---|
| `55 55 00 00` | command prefix | confirmed builder template |
| byte 4 | command selector 0–6 | confirmed in `getPocketPhotoApi` |
| byte 5 | subcommand/argument depending on command | positional usage confirmed; schema varies |
| byte 6 | `55` marker in standard templates | confirmed builder template |
| bytes 7+ | command-specific arguments or firmware data | call-site dependent |
| firmware packet bytes 0–9 | transfer header constructed by `PocketPhotoTransfer` | code path exists; field semantics need capture validation |

Avoid assigning universal packet lengths: setup commands vary. Firmware/data upgrade is excluded from MVP and must not be sent during validation.
