# Reconstructed session state machine

```mermaid
stateDiagram-v2
  [*] --> Discovering
  Discovering --> Connecting: user selects device
  Connecting --> OPPConnected: RFCOMM 0x1105 succeeds
  Connecting --> Failed: OPP fails/timeout
  OPPConnected --> SPPConnected: RFCOMM 0x1101 succeeds
  OPPConnected --> Ready: recognized name permits missing SPP
  SPPConnected --> Ready: app requests device info/status
  Ready --> Sending: OBEX CONNECT then PUT
  Sending --> Sending: Continue / next body segment
  Sending --> Complete: Success
  Sending --> Failed: error/timeout/cancel
  Ready --> Disconnected
  Complete --> Disconnected
  Failed --> Disconnected
```

APK-derived control flow, not a measured printer state machine. Firmware states and printer-internal paper/door/error transitions are omitted pending observed traces. Source anchors: `PocketPhotoTransfer$SocketConnectThread.smali`, `PocketPhotoService.java`, and `BluetoothOppObexClientSession$ClientThread.smali`.
