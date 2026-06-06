# Sentry Hub - Professional App Locker

**Sentry Hub** is a robust security application designed for Android Mobile, Tablet, and Android TV. It protects your privacy by locking installed applications with PIN or Biometric authentication.

## 🚀 Key Features

- **Multi-Platform Support:** Optimized UI for Mobile, Tablet, and Android TV (Leanback).
- **Intruder Detection:** Automatically captures a "selfie" of anyone who enters a wrong PIN.
- **Biometric Unlock:** Support for Fingerprint and Face Unlock (Android Biometric API).
- **Cloud Sync:** Firebase Realtime Database integration to sync your locked apps across devices.
- **Remote Config:** Remotely adjust security profiles via Firebase.
- **Device Admin:** Prevention of unauthorized app uninstallation.
- **Persistent Protection:** Auto-starts on boot and runs as a high-priority Foreground Service.
- **Monetization:** Integrated AdMob banner ads.

## 🛠 Tech Stack

- **Language:** Kotlin
- **Security:** Biometric API, Device Policy Manager
- **Background:** Foreground Service (Android 14+ specialUse support)
- **Database:** Firebase Realtime Database
- **Cloud:** Firebase Analytics, Crashlytics, Remote Config
- **Ads:** AdMob (Google Play Services Ads)
- **UI:** ConstraintLayout, RecyclerView, Leanback (for TV)
- **Camera:** CameraX (for Intruder Selfie)

## 📦 Setup

1. Clone the repository.
2. Add your `google-services.json` to the `app/` directory.
3. Update AdMob IDs in `AndroidManifest.xml` and layouts.
4. Build and Run!

## 📜 License

This project is open-source. See the LICENSE file for details.
