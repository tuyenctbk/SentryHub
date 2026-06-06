# Sentry Hub - Professional App Locker

**Sentry Hub** is a robust security application designed for Android Mobile, Tablet, and Android TV. It protects your privacy by locking installed applications with PIN or Biometric authentication.

## 🚀 Key Features So Far

- **Multi-Platform Support:** Optimized UI for Mobile, Tablet, and Android TV (Leanback optimized).
- **Intruder Detection:** Automatically captures a stealth "selfie" of anyone who enters a wrong PIN and stores it in a secure local Gallery.
- **Biometric Unlock:** Seamless integration with Fingerprint and Face Unlock using the Android Biometric API.
- **Cloud Sync & Cloud Backup:** Sync your locked apps list across all your devices using Firebase Realtime Database.
- **Google Authentication:** Link your anonymous account to a Google account for permanent data persistence.
- **Safety Delay (Pause Protection):** Temporarily disable the locker for 15m, 30m, or 1h for convenience.
- **Device Admin Protection:** Prevents unauthorized users from uninstalling the app to bypass security.
- **Advanced Analytics:** Detailed tracking of screen views and feature usage (e.g., most locked apps, most used features) via Firebase Analytics.
- **Crash Tracking:** Real-time crash reporting using Firebase Crashlytics to ensure high reliability.
- **Remote Configuration:** Dynamically update app behavior and security profiles from the Firebase Console.
- **Monetization Ready:** Built-in AdMob banner integration.

## 🛠 Tech Stack

- **Language:** 100% Kotlin
- **Architecture:** MVVM-ready structure with Service-based monitoring.
- **Security:** Android Biometric API, Device Policy Manager, AppOps / UsageStats.
- **Background Service:** Persistent Foreground Service with Android 14+ `specialUse` support.
- **Firebase Suite:** Auth, Realtime Database, Analytics, Crashlytics, Remote Config.
- **Jetpack Libraries:** CameraX (for Intruder Selfie), ConstraintLayout, RecyclerView, Core KTX.
- **UI/UX:** Adaptive layouts for different form factors (Mobile vs. TV).

## 📦 Setup & Verification

1.  **Clone:** `git clone https://github.com/tuyenctbk/SentryHub.git`
2.  **Firebase:** 
    - Create a project in Firebase Console.
    - Download `google-services.json` and place it in `app/`.
    - Enable **Anonymous** and **Google** Sign-in in Firebase Auth.
    - Create a **Realtime Database** and set rules for authenticated users.
3.  **AdMob:** Replace the test Ad Unit IDs in `AndroidManifest.xml` and `activity_main.xml` with your production IDs.
4.  **SHA-1:** Add your debug and release SHA-1 fingerprints to Firebase for Google Sign-in to function.
5.  **Run:** Deploy to a Mobile device or Android TV emulator!

## 📜 Project Status
The project is currently in a "Production Ready" state for its core feature set. It has been verified for stability, background persistence, and multi-device sync.

## 🤝 Contributing
Contributions are welcome! Please feel free to submit a Pull Request.
