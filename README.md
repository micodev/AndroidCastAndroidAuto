# Car Mirror

Put a phone app on your Android Auto display for **personal testing and debugging**.
Launch apps on an isolated car display, or fall back to mirroring your phone.

> Please stay focused on the road. This is a debug tool, not for use while driving.

⭐ If Car Mirror helps you, [give the project a star](https://github.com/micodev/AndroidCastAndroidAuto).
Have an idea or need a feature? [Open an issue](https://github.com/micodev/AndroidCastAndroidAuto/issues/new)
and tell us what would make it more useful.

## Get started

You’ll need an Android 8.0+ phone, Android Auto, and a debug APK. The latest APK is on
[GitHub Releases](https://github.com/micodev/AndroidCastAndroidAuto/releases/latest).

1. In Android Auto, tap **Version** 10 times to open developer settings.
2. Enable **Unknown sources** in those settings.
3. Install and open Car Mirror.
4. Tap **Accessibility settings** and enable **Car Mirror (debug)**. This lets the car send taps and swipes to the phone.
5. Connect to Android Auto and open **Car Mirror** from its navigation apps.
6. On your phone, choose an app with **Launch app on car display**.

That’s it! The app should appear on the car display while your phone remains available.
If that app can’t launch on your phone’s virtual display, choose **Use mirror mode** when
prompted, reconnect to Car Mirror, and tap **Start screen capture**. Accept Android’s
screen-capture prompt.

## Choose a display mode

- **Isolated display (recommended):** opens a selected app on the car display. No screen-capture prompt is needed.
- **Mirror mode:** shows the phone screen on the car. Android asks permission before every capture session.

Turn the phone to landscape for a wider image. In mirror mode, the picture keeps its
aspect ratio, so you may see empty space at the edges.

## Touch and navigation

- Tap the car display to tap the matching spot in the app.
- For swipes, select Android Auto’s **pan** (hand) control first, then swipe.
- Use the car-side **Back** and **Home** actions to navigate; **Exit** closes Car Mirror.
- Keep the accessibility service enabled for touch and navigation actions.

## What may not work

Android and phone makers differ, so results can vary:

- Launching another app on a virtual display depends on Android version, device maker, and the app. If launch fails, Car Mirror offers mirror mode instead.
- Portrait-only apps may look awkward on a wide car display.
- DRM-protected content or apps using `FLAG_SECURE` may appear black.
- Back and Home behavior can vary for apps running on an isolated display.
- Android Auto’s own controls, such as Exit and pan, stay visible and may overlap the picture.

Car Mirror can’t bypass Android Auto’s system restrictions or remove host controls.

## Try it without a car

You can test with Android Auto’s Desktop Head Unit (DHU):

1. In Android Studio **SDK Manager → SDK Tools**, install **Android Auto Desktop Head Unit Emulator**.
2. Enable Android Auto developer settings on your phone and start the head unit server.
3. Forward the DHU connection:

   ```bash
   adb forward tcp:5277 tcp:5277
   ```

4. Run the Desktop Head Unit binary and open **Car Mirror**.

## Build and install

Open the project in Android Studio and run the `app` configuration, or build from a shell:

```bash
./gradlew assembleDebug
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`.
To install with the included script:

```bash
./build_and_install.sh
```

Pass an ADB device ID if you have more than one device connected:

```bash
adb devices
./build_and_install.sh <adb-device-id>
```

### Build a signed release

For personal testing only, create a local keystore and build:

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

These are public, default debug credentials—not secure production signing keys.
Never use them for a public app or commit/share your private keystore.

## Troubleshooting

| What you see | Things to try |
| --- | --- |
| Car Mirror is missing from Android Auto | Check **Unknown sources**, reconnect the phone, and restart Android Auto. |
| The car picture is black | The source app may block capture with DRM or `FLAG_SECURE`. Try a different app or display mode. |
| Taps don’t reach the phone | Enable the **Car Mirror (debug)** accessibility service. |
| Swipes don’t work | Select the pan (hand) control in Android Auto before swiping. |
| The screen looks stretched or rotated | Rotate the phone and reopen Car Mirror. The picture preserves its aspect ratio. |
| No screen-capture prompt appears | Mirror mode only: grant notification permission on Android 13+ and try again. |
| Capture stops unexpectedly | Reopen Car Mirror and start a fresh capture session. Check battery/background restrictions if it repeats. |
| DHU won’t connect | Confirm the head unit server is running, then retry `adb forward tcp:5277 tcp:5277`. |
| Launching an app fails | Use the offered mirror-mode fallback; virtual display support varies by device and app. |

### Useful Android logs

```bash
# Car Mirror logs
adb logcat -v time | grep -i "carmirror"

# Android Auto and car app surface logs
adb logcat -v time | grep -Ei "AndroidAuto|CarApp|CarContext|Surface"

# App, foreground service, and accessibility state
adb shell dumpsys package com.example.carmirror
adb shell dumpsys activity services com.example.carmirror
adb shell dumpsys accessibility
```

## A few implementation notes

- `MainActivity.kt` handles mode settings, app launching, and capture consent.
- `MirrorBridge.kt` manages the car display, screen surface, and touch mapping.
- `CaptureService.kt` owns the foreground screen-capture session.
- `MirrorCarAppService.kt` connects Car Mirror to Android Auto’s navigation surface.
- `TouchService.kt` forwards car input using Android accessibility actions.

Car Mirror does not upload screen, touch, or log data. Screen capture only starts after
you accept Android’s permission prompt. This is a personal debug project; it accepts
Android Auto hosts for local testing and is not production-hardened.

## Thanks for helping it grow

Found it useful? A ⭐ [star on GitHub](https://github.com/micodev/AndroidCastAndroidAuto)
helps others discover the project. Missing something? [Request a feature](https://github.com/micodev/AndroidCastAndroidAuto/issues/new)
or report a bug—specific device and Android version details are especially helpful.
