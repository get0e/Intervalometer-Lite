# Intervalometer Lite

Automate repeated shutter taps for star trails and timelapses while keeping the controls and image processing of your Android camera. Works offline on Android 9 and newer.

[Download beta 3 for Android](https://github.com/get0e/Intervalometer-Lite/releases/download/v1.0.0-beta.3/Intervalometer-Lite-beta3.apk) · [Release notes and checksum](https://github.com/get0e/Intervalometer-Lite/releases/tag/v1.0.0-beta.3)

## First shoot

1. Install the APK and tap **Use Intervalometer**. Enable OpenIntervalometer in Android Accessibility when prompted, then return and tap again.
2. In your camera, select Pro mode and set focus, ISO and exposure. Drag the panel by its top edge and move the red target to the center of the shutter.
3. Tap **Timer**, **#Images** or **Interval** to enter values. The interval runs from the start of one tap to the start of the next. **+** adds one second.
4. Try three shots first. Check your gallery because the counter tracks gestures and cannot verify that photos were saved.

For star trails, try a 20-second camera exposure and a 21-second interval. Increase the interval if your phone needs more time to save each frame.

| Control | Action |
| --- | --- |
| Start | Run the selected number of attempts |
| Start (∞) | Repeat until stopped |
| STOP | End the sequence and keep the panel open |
| ⊕ | Reposition the target |
| ↺ | Stop and reset to a 3-second timer, 300 attempts and a 21-second interval |
| × | Cancel pending taps and close the panel |

## Privacy and compatibility

The Accessibility service uses window metadata to check camera focus and sends taps to the chosen position. It does not read screen text or record images. The app requests no network or camera permission. Losing camera focus stops capture. A tap already sent may finish.

Some cameras restrict overlays or simulated taps. Play Protect may block downloaded apps that use Accessibility. Keep device protections enabled. Test your setup before a long shoot.

## Build

Use JDK 17, Android SDK 36 and Build Tools 35.0.0. Set ANDROID_HOME and run the following from the repository root.

```sh
./gradlew testReleaseUnitTest lintRelease assembleDebug
```

Find the debug APK under `app/build/outputs/apk/debug/`. For a separately signed release, point SIGNING_DIR at your own private directory containing release.p12 with alias openinterval and a password file named password. Run `./release.sh`. Keep credentials outside the repository.

Released under the [MIT license](LICENSE).
