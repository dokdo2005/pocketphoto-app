# Build guide

## Requirements

- JDK 17
- Android SDK Platform 36 and Build Tools 36.0.0
- Gradle wrapper (included)

## Build and verify

```sh
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`. Install to a connected Android device with `adb install -r app/build/outputs/apk/debug/app-debug.apk`. The application requests `BLUETOOTH_CONNECT` at runtime on Android 12 and later. Pair the PD221 in Android Settings first; the app intentionally uses bonded devices only.

The build requires dependency access to Google Maven and Maven Central. CI uses JDK 17 and Android SDK 36.
