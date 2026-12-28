# Installation & APK Build Guide

> **Build Environment Note:** This Windows machine does not currently have a JDK (`java`), Android SDK (`ANDROID_HOME`), or Gradle installed, so the APK was not pre-compiled here. Follow the steps below to build the installable APK cleanly from the generated Android Studio project.

## Option 1: Build via Android Studio (Recommended)

1. Install **Android Studio** (Ladybug / 2024.2+ recommended, which bundles JDK 17).
2. Open Android Studio → **Open** → select:
   ```
   C:\Users\admin\.gemini\antigravity\scratch\ThruxWatchStudio
   ```
3. Allow Gradle Sync to complete (requires internet the first time to download dependencies).
4. Once synced, go to **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. The generated installable APK will appear at:
   ```
   app\build\outputs\apk\debug\app-debug.apk
   ```
6. Copy `app-debug.apk` to your Android phone (or click **Run** with USB debugging enabled) to install.

## Option 2: Build via Command Line

If you install JDK 17 and the Android SDK (API 35) manually:

```powershell
cd C:\Users\admin\.gemini\antigravity\scratch\ThruxWatchStudio
gradle assembleDebug
```

Then install to a connected Android device:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Minimum Android Requirements

- **minSdk:** 26 (Android 8.0 Oreo)
- **targetSdk / compileSdk:** 35 (Android 15)
- **Permissions requested at runtime:**
  - Android 12+: `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`
  - Android 8–11: `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`
- Works completely **offline** — no watch is required to design, save, preview, or export watch faces.
