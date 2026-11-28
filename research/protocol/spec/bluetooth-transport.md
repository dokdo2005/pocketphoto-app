# Bluetooth transport

## Verified from APK

The app uses Bluetooth Classic RFCOMM, not BLE. It opens service UUID `00001105-0000-1000-8000-00805f9b34fb` (OBEX Object Push) and `00001101-0000-1000-8000-00805f9b34fb` (Serial Port Profile). Evidence: `pocketphoto/PocketPhotoTransfer$SocketConnectThread.smali` and `pocketphoto/PocketPhotoTransfer.java`.

The OPP socket carries image transfer using the app's OBEX client. The SPP socket carries app command templates described in `spp.md`. Successful SPP is not required for names treated by `DataParseHelper.isSppNotConnectModelCheck` as PocketPhoto/Pocket Photo.

## Not established

There is no captured service negotiation, link security trace, MTU, real RFCOMM segmentation, or interoperability result. The APK-specific behavior is narrower than a complete protocol implementation.


## PD221 app-level measurement (2026-11-28)

User-provided diagnostic records show fresh SDP UUID lookup and successful RFCOMM OPP/SPP standalone and OPP-held-SPP connection checks for the user-confirmed PD221, even though the device name candidate was unknown. These are app-level logs; no HCI packet capture exists. A UUID match is service evidence only and does not identify LG manufacture or exact model. See the observed fixture and measurement report for source hashes and limitations.
