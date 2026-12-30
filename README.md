# Intervalometer Lite

Automate repeated shutter taps for star trails and timelapses while keeping the controls and image processing of your Android camera. Works offline on Android 9 and newer.

[Download beta 3 for Android](https://github.com/get0e/Intervalometer-Lite/releases/download/v1.0.0-beta.3/Intervalometer-Lite-beta3.apk) · [Release notes and checksum](https://github.com/get0e/Intervalometer-Lite/releases/tag/v1.0.0-beta.3)

**Stuck on “App not installed”?** [Find your Android message below](#installation-help).

## From download to your first shot

### 1. Download and install

Tap **Download beta 3 for Android** above. Open `Intervalometer-Lite-beta3.apk` from Downloads. If Android asks which app to use, select **Package installer** and tap **Just once**. The installer calls the app **OpenIntervalometer**.

<p align="center">
  <img src="docs/images/01-download.jpg" width="280" alt="The beta 3 download link highlighted on GitHub">
  <img src="docs/images/02-installer.jpg" width="280" alt="Android offering Package installer and the Just once option">
</p>

#### Installation help

| What you see | What to do |
| --- | --- |
| The APK didn’t download | Open [the release page](https://github.com/get0e/Intervalometer-Lite/releases/tag/v1.0.0-beta.3) in your browser. Expand **Assets**, select **Intervalometer-Lite-beta3.apk** and check Downloads. |
| Android asks to allow installs from this source | Check that the file came from this repository. If you trust it, use **Settings** in the prompt to allow installation from that browser or file manager. Return to the APK. Turn that permission off again after installation. |
| **App not installed** | Tap **Done** to read the message underneath. If it mentions Play Protect, follow the guidance below. Otherwise, [report the exact message](https://github.com/get0e/Intervalometer-Lite/issues/new) with your phone model and Android version. |

**“App blocked to protect your device”** means the APK downloaded but Android blocked installation. [Google may block downloaded apps that request Accessibility](https://developers.google.com/android/play-protect/warning-dev-guidance). This app uses that access to tap the shutter. Downloading the same APK again won’t resolve the warning.

#### Where to find Google Play Protect

1. Open the **Google Play Store**.
2. Tap your **profile picture** in the top-right corner.
3. Choose **Play Protect** to review your security status and any alerts.

![Illustrated guide showing the Play Store icon, the profile button and the Play Protect menu item](docs/images/play-protect.jpg)

**Keep Play Protect enabled.** If the block remains, stop installation and [report it here](https://github.com/get0e/Intervalometer-Lite/issues/new). Include the exact warning and remove personal details from screenshots. The maintainer can request a review from Google.

### 2. Open the app and enable the controls

Tap **Open**, then **Use Intervalometer**. On the first launch, tap **Open settings**, find **OpenIntervalometer** under Accessibility and review the prompt. If you choose to enable it, return to the app and tap **Use Intervalometer** again.

<p align="center">
  <img src="docs/images/03-open.jpg" width="280" alt="Installation completed with the green Open button">
  <img src="docs/images/04-launch.jpg" width="280" alt="The blue Use Intervalometer button on the home screen">
</p>

### 3. Line up the shutter

Wait for the floating panel to appear over your camera. Choose your camera mode first, then drag the panel by its top edge so it stays clear of the shutter. **Center the red crosshair on the shutter button**, as shown below. If you rotate the phone or change modes, check the alignment again.

<p align="center">
  <img src="docs/images/05-shutter.jpg" width="320" alt="Camera with the timer and interval controls at the top left and the red target centered on the shutter at the bottom">
</p>

### 4. Try three shots, then shoot the stars

Tap a value to edit it. Start with the short test in Photo mode. The screenshot above shows the longer star trail setup.

| Control | Quick test | Star trails |
| --- | ---: | ---: |
| Timer · wait before the first tap | 3 s | 3 s |
| #Images · number of taps | 3 | 300 |
| Interval · time between tap starts | 5 s | 21 s |

Tap **Start**. The target disappears so the taps can reach the camera. Keep the camera open and check your gallery afterward. The counter tracks gestures, and a busy camera can miss a photo.

For star trails, mount your phone on a tripod and set a **20-second exposure in your camera’s Pro mode**. A 21-second interval leaves one second for saving. If your camera needs longer, increase the interval with **+**. Each tap adds one second. At the settings above, 300 shots take about 1 hour 45 minutes.

## Overlay controls

| Control | Action |
| --- | --- |
| Start | Run the selected number of attempts |
| Start (∞) | Repeat until stopped |
| STOP | End the sequence and keep the panel open |
| ⊕ | Reposition the target |
| ↺ | Stop and reset to a 3-second timer, 300 attempts and a 21-second interval |
| × | Cancel pending taps and close the panel |

<details>
<summary>Build from source · MIT license</summary>

Use JDK 17, Android SDK 36 and Build Tools 35.0.0. Set ANDROID_HOME and run the following from the repository root.

```sh
./gradlew testReleaseUnitTest lintRelease assembleDebug
```

Find the debug APK under `app/build/outputs/apk/debug/`. For a separately signed release, point SIGNING_DIR at your own private directory containing release.p12 with alias openinterval and a password file named password. Run `./release.sh`. Keep credentials outside the repository.

Released under the [MIT license](LICENSE).

</details>

## Permissions and safety

**Installing the APK.** Android may ask whether your browser or file manager can install apps from this source. Only grant that access if you trust the source. You can turn it off again after installation. If [Google Play Protect](https://support.google.com/googleplay/answer/2812853?hl=en) blocks the APK, keep scanning enabled and [report the warning](https://github.com/get0e/Intervalometer-Lite/issues/new) with your phone model and Android version. Remove personal details from screenshots first.

**Accessibility.** Android gives accessibility services powerful access, including the ability to inspect windows and perform gestures. Only enable a service you trust. [Android’s restricted settings guide](https://support.google.com/android/answer/12623953?hl=en) explains the risks. You can switch off OpenIntervalometer in Accessibility settings after your shoot.

**How this build uses that access.** The [shutter service](app/src/main/java/io/openinterval/ShutterService.kt) displays the floating controls, checks which window has focus and taps the spot you chose. Losing camera focus stops the sequence. A tap already sent may finish. The service does not read screen text or record screen images. The [app manifest](app/src/main/AndroidManifest.xml) requests no internet, camera, microphone or photo-library permissions. Your camera takes and saves the photos.

---

**Happy stargazing and astrophotography!** 🌙

```text
       ✧       __      __          ⋆
              /  )    (  \
    ⋆        /  /      \  \
            (  (________)  )   ✧
            /  ୨୧           \
           |   .--------.   |
           |  ( •  ᴗ  •  )  |    ☾
            \  '--------'  /
        ✧    '---∪----∪---'    ♡
```
