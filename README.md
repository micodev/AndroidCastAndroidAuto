# Car Mirror (debug)

Car Mirror is a personal Android debugging tool that mirrors a phone screen into Android Auto or the Android Auto Desktop Head Unit, and sends supported taps and swipes back to the phone.

> Personal debug build only. Do not use while driving.

## What is included

- Optional isolated display mode that launches another app directly on the car display
- Phone-to-car `MediaProjection` screen capture
- Android Auto template host integration
- A car-side surface that preserves the phone aspect ratio
- Tap forwarding to phone coordinates
- Swipe and fling forwarding to the phone
- Car-side Back and Home actions
- A persistent foreground capture notification
- Desktop Head Unit support with `ALLOW_ALL_HOSTS_VALIDATOR`

## What may not work

- Whether another app can be launched on a display created by this app depends on the Android version and phone maker. If the launch fails, the app offers mirror mode as a fallback.
- Apps locked to portrait, and apps with DRM, may look wrong or show black frames on the car display.
- Back and Home use Android accessibility global actions. Behavior can vary when an app is running on an isolated display.
- Android Auto controls such as Exit and pan remain provided by the host and may sit on top of the picture.
- This project does not remove Android Auto system restrictions or host-provided controls.

## Requirements

- Android phone on Android 8.0 (API 26) or newer
- Android Studio or an Android SDK/Gradle installation
- Android Auto developer mode
- USB debugging for a phone/device build
- Optional: Android Auto Desktop Head Unit Emulator

## Build and install

Open this folder in Android Studio, sync Gradle, and run the `app` configuration.

To build from the command line:

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Release build

Build a signed release APK with a Java keystore:

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=Car Mirror,O=Personal Debug,C=US"

RELEASE_STORE_FILE="$PWD/release.keystore" \
RELEASE_STORE_PASSWORD=android \
RELEASE_KEY_ALIAS=androiddebugkey \
RELEASE_KEY_PASSWORD=android \
./gradlew assembleRelease
```

The signing values shown above are the default personal-debug values. Do not commit or redistribute the generated keystore or release key.

The included install script can build and install to a configured device:

```bash
./build_and_install.sh
```

To pass a specific device ID:

```bash
./build_and_install.sh <adb-device-id>
```

You can list connected device IDs with:

```bash
adb devices
```

## Phone setup

1. Open Android Auto and tap **Version** 10 times.
2. Open Android Auto developer settings and enable **Unknown sources**.
3. Enable developer options where required by the Android Auto build.
4. Open the app and select **Accessibility settings**.
5. Enable **Car Mirror (debug)**.
6. Return to the app and select **Start screen capture**.
7. Accept the system media projection prompt.
8. Connect the phone to the car or start the Desktop Head Unit, then open **Car Mirror** in Android Auto navigation apps.

Landscape phone orientation produces the largest image on many car displays.

## Desktop Head Unit setup

1. Open Android Studio's SDK Manager.
2. Install **Android Auto Desktop Head Unit Emulator** under SDK Tools.
3. Enable Android Auto developer settings on the phone.
4. Start the head unit server.
5. Forward the emulator port:

   ```bash
   adb forward tcp:5277 tcp:5277
   ```

6. Run the Desktop Head Unit binary.
7. Open **Car Mirror** in the emulator.

## Touch behavior

- **Tap:** forwarded directly to the corresponding phone coordinate.
- **Swipe:** enable the map **pan** action in Android Auto, then swipe on the car surface.
- **Fling:** forwarded as a centered swipe using the fling velocity.
- **Letterboxing:** phone coordinates are calculated from the car surface while preserving the aspect ratio.

The accessibility service must remain enabled for touch forwarding. It has no app UI or network traffic.

## Debug and diagnose

Capture all app logs:

```bash
adb logcat | grep -i "carmirror"
```

Capture Android Auto and AndroidX Car App logs:

```bash
adb logcat -v time | grep -Ei "AndroidAuto|CarApp|CarContext|Surface"
```

Check app and package state:

```bash
adb shell dumpsys package com.example.carmirror
adb shell dumpsys notification
adb shell dumpsys activity services com.example.carmirror
```

Check accessibility service state:

```bash
adb shell settings get secure enabled_accessibility_services
adb shell dumpsys accessibility
```

Reinstall the debug APK:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Reset projection/capture state by stopping the app, reopening it, and starting capture again.

## Common problems

| Problem | Debug action |
| --- | --- |
| App does not appear in Android Auto | Confirm Unknown sources, navigation category support, and host/phone pairing. Restart Android Auto and reconnect. |
| Blank or black picture | The source app may set `FLAG_SECURE` or use DRM. Try a system screen or a capture-compatible app. |
| Phone surface is rotated incorrectly | Rotate the phone and restart the car app; the projection uses the car surface dimensions. |
| Taps do not arrive | Enable the **Car Mirror (debug)** accessibility service and accept the Android system permission. |
| Swipes do not arrive | Select the pan (hand) action on the Android Auto map controls before swiping. |
| Car surface is stretched | This build preserves aspect ratio with letterboxing. Confirm the source phone and car surface dimensions in logs. |
| Capture prompt does not appear | Grant notification permission on Android 13+, then reopen **Start screen capture**. |
| Foreground capture stops | Check battery optimization and app background restrictions, or watch for `MediaProjection.onStop()`. |
| DHU cannot connect | Reinstall/enable DHU components and rerun `adb forward tcp:5277 tcp:5277`. |

## Runtime architecture

- `MainActivity.kt`: launches capture and opens Android/accessibility settings.
- `CaptureService.kt`: owns the foreground service and `MediaProjection` lifecycle.
- `MirrorBridge.kt`: attaches the projection to the car `Surface`, resizes the virtual display, and maps car touches to phone gestures.
- `MirrorCarAppService.kt`: registers the navigation app host and surface callbacks.
- `TouchService.kt`: dispatches taps and swipe gestures through Android Accessibility.

The projection is released by `CaptureService.onDestroy()` or `MediaProjection.Callback.onStop()`. Android 14+ requires callback registration before creating the virtual display.

## Security and privacy

- No image, touch, or log data is uploaded by this project.
- Media projection records the phone screen only after the user explicitly accepts the Android consent dialog.
- `HostValidator.ALLOW_ALL_HOSTS_VALIDATOR` is enabled for local debugging and sideloaded hosts. It is not production-hardening.
- The app uses `android:allowBackup="false"` and is intended for personal debugging.

## Launcher icon

The launcher combines a dark automotive instrument background, a mirrored screen, a play control, and a red lower edge. It is available as an adaptive Android launcher icon, with a monochrome variant for themed launchers and notifications.
