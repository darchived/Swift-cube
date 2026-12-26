# SWIFT CUBE v1.0.0 — Release Notes (Candidate)

- **Publisher:** ST3RLIGHT
- **Team:** STARDEVS
- **Application ID:** `com.stardevs.swiftcube`
- **Version:** `v1.0.0` (`versionName = "1.0.0"`, `versionCode = 13`)
- **Note:** Versions `0.9` and `0.10` were intentionally skipped per publisher decision.

> **Release Gate Status:** This build is a **release candidate** until signed with ST3RLIGHT's permanent production upload keystore (`keyAlias = upload`) and verified with a clean fresh-install + in-place upgrade test on an Android device.

## Highlights

- **First-Time Spotlight Guided Tour:** Replaces the legacy onboarding walkthrough prompt with an interactive Home-screen tour ("Want a tour?" → Yes/No) that spotlights real UI bounds with Previous, Next, Skip, completion state, and a Replay option in Settings.
- **Complete Profile Management:** Display name editing, atomic unique `@username` reservation/updates, zero-permission profile picture selection (Android Photo Picker), verified Google provider summary, and cloud sync/privacy controls.
- **Organized Advanced Settings:** 16 structured sections (General, Timer, Inspection, Scramble, Cube, Appearance, Personalization, AI Assistant, Online/Offline Assistant, Notifications, Cloud Sync, Privacy, Accessibility, Storage & Cache, Account, About) — every control performs a real persisted action.
- **Hardened Account Danger Area:** Permanent account deletion requires typing the account's display name or username, explains exact consequences, handles `RecentLoginRequired` reauthentication cleanly, and preserves local device data by default.
- **Release Cleanup & Signing Gate:** Removed obsolete Phase 6/7 testing labels across the app and metadata; added automated CI signing-identity protection, `bundleRelease` AAB packaging, and SHA-256 checksum verification.
- **All Phases 1–7 Preserved:** Precision WCA timer, TNoodle scrambles, 3D Playground (2×2–7×7), Solver (2×2 & 3×3), 6-stage Method Book, Training Lab, Camera Solve Tracking, External BLE Timer support, Global Theme Editor, Firebase Auth (Google Sign-In), Cloud Firestore sync, and Online/Offline SWIFT AI Assistant.

## Known Limitations

- Production upload keystore is not provisioned inside this environment; local artifacts are debug-signed only.
- Fresh-install and in-place production update verification require a physical Android device or emulator with ADB.
- Email/Password Auth, SMTP email verification/reset, Cloud Functions, Firebase Storage, and FCM push delivery remain unprovisioned.
