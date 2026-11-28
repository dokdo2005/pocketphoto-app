# Bluetooth transport

## Verified from APK

The app uses Bluetooth Classic RFCOMM, not BLE. It opens service UUID `00001105-0000-1000-8000-00805f9b34fb` (OBEX Object Push) and `00001101-0000-1000-8000-00805f9b34fb` (Serial Port Profile). Evidence: `pocketphoto/PocketPhotoTransfer$SocketConnectThread.smali` and `pocketphoto/PocketPhotoTransfer.java`.

The OPP socket carries image transfer using the app's OBEX client. The SPP socket carries app command templates described in `spp.md`. Successful SPP is not required for names treated by `DataParseHelper.isSppNotConnectModelCheck` as PocketPhoto/Pocket Photo.

## Not established

There is no captured service negotiation, link security trace, MTU, real RFCOMM segmentation, or interoperability result. The APK-specific behavior is narrower than a complete protocol implementation.
