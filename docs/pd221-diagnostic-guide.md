# PD221 diagnostic guide

1. Pair the printer through Android Settings. Power on the printer and keep it nearby.
2. Open Pocket Photo Diagnostics and grant Nearby devices permission.
3. Refresh paired devices and select the PD221 entry. A name match is only a candidate identification; it is not proof of the model.
4. Run SDP refresh, OPP connect/close, SPP connect/close, and OBEX CONNECT/DISCONNECT as needed. These checks send no image or print payload.
5. The “read device info” action displays a confirmation explaining the one-shot read-only request. Only accept it if you intend to query the printer. No automatic retries are made.
6. Save a TXT or JSON diagnostic report using the export button. MAC addresses are masked.

Do not infer print capability from a successful Bluetooth/RFCOMM/OBEX session. Do not attempt print operations with this diagnostic build. If a connection fails, record the exported error and Android version; avoid repeated rapid retries.
