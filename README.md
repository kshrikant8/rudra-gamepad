# RUDRA Remote

Native Android Bluetooth Classic (SPP) gamepad for the RUDRA ESP32 robot, with a premium Apple-inspired dark interface.

## Interface design

The app uses a refined iOS-inspired visual language: deep graphite surfaces, translucent layered panels, rounded controls, restrained blue accents, clear connection status, and a dedicated emergency-stop control. It remains a native Android app built with Kotlin and Jetpack Compose.

## GitHub Actions: automatic APK build
### Android SDK setup note

The workflow uses the Android SDK preinstalled on GitHub-hosted Ubuntu runners. It deliberately does not run `android-actions/setup-android`, because that step's sdkmanager bootstrap was failing with a command-line-tools version mismatch in the previous run.


This repository includes `.github/workflows/android-apk.yml`.

Every push to `main` or `master`, every pull request targeting those branches, and every manual workflow run builds a debug APK.

### Get the APK from GitHub

1. Create a new GitHub repository (for example, `RUDRA-Remote`).
2. Extract this ZIP and upload **the contents of the `RUDRA_Remote` folder** to the repository root. The `.github` folder must also be uploaded.
3. Commit the files to the `main` branch.
4. Open the repository on GitHub and select **Actions**.
5. Open the latest **Build Android APK** run. Wait for the green success mark.
6. At the bottom of the run page, download the artifact named **RUDRA-Remote-debug-apk**.
7. Extract the downloaded artifact ZIP. It contains `app-debug.apk`, which you can install on your Android phone.

You can also run the workflow manually: **Actions → Build Android APK → Run workflow**.

> The APK is a debug build, suitable for installation and testing. It is not a Play Store release build and is not signed with a private release key.

## Build locally with Android Studio

- Open the repository folder in a recent Android Studio version.
- Use JDK 17 and Android Gradle Plugin 8.7.3 / Gradle 8.9.
- Allow Android Studio to sync and download the Android SDK 35 components.
- Build using **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## Hardware setup

1. Upload `firmware/RUDRA_ESP32_Remote.ino` to the ESP32.
2. Power the ESP32 and pair `ESP32_DUAL_MOTOR` in Android Bluetooth settings.
3. Open RUDRA Remote, select the paired ESP32, and connect.

## Gamepad mapping

| Control | Serial command | Action |
|---|---|---|
| Hold up | `F` | Forward |
| Hold down | `B` | Reverse |
| Hold left in DRIVE / PIVOT | `L` | Differential pivot left |
| Hold right in DRIVE / PIVOT | `R` | Differential pivot right |
| Hold left in PHYSICAL STEERING | `Q` | Steering motor one direction |
| Hold right in PHYSICAL STEERING | `E` | Steering motor the other direction |
| Release drive control | `Z` | Stop drive motors only |
| Release steering control | `T` | Stop steering motor only |
| Emergency stop | `S` | Stop all motors |
| Speed slider | `+` / `-` | Adjust firmware speed in 10-unit steps |

The two turning systems are independent: differential pivot uses Motor A and Motor B; physical steering uses Driver 3.

## Safety

- Test with the drive wheels lifted clear of the ground first.
- Confirm each motor direction before placing the robot on the floor.
- The updated firmware includes a drive watchdog and a steering timeout.
- The watchdog is a secondary safeguard, not a substitute for an accessible physical power cutoff.
- Test the emergency-stop behavior before normal operation.

## Bluetooth

The app uses Bluetooth Classic Serial Port Profile (SPP), matching the ESP32 Arduino `BluetoothSerial` library. Pair the ESP32 in Android settings before connecting in the app.

### Kotlin pointer-input compatibility fix

The gamepad refresh loop now runs in a child coroutine while pointer events are awaited directly in the gesture scope. This fixes the `Restricted suspending functions` errors reported by `compileDebugKotlin`.


### Gamepad repeat-loop correction

The gamepad no longer launches a child coroutine from Compose's restricted pointer-event scope. A Compose `LaunchedEffect` repeats the active command every 180 ms while the button is held; the pointer gesture sends the corresponding release command when lifted or cancelled. This keeps the ESP32 drive watchdog refreshed without the Kotlin restricted-suspension compiler error.
