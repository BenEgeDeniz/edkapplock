# App Lock

A lightweight Android app locker for Android 14 and newer. It uses an accessibility service to detect selected foreground apps and Android's biometric prompt for authentication; it does not collect or transmit usage data.

## Build

Open the project in Android Studio or build a debug APK with:

```shell
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds and uploads this APK on every push and manual workflow run.

## Set up protection

1. Install and open App Lock.
2. Enable the App Lock foreground monitor in Accessibility settings. On Android 14+ or One UI, sideloaded installs may also need **Allow restricted settings** in App info.
3. Optionally grant display-over-other-apps and unrestricted battery permissions to improve background reliability.
4. Choose apps in the installed-app list and enable their switches.
5. Choose whether unlocked apps stay unlocked until the screen turns off or re-lock as soon as you leave them.

Authentication uses a strong biometric when available, with the device credential as a fallback. Screen-off clears all active unlock sessions.
