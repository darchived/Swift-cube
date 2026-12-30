# SWIFT CUBE — V1.0.0 Test & Build Report

**Application:** SWIFT Cube (`com.stardevs.swiftcube`)  
**Developer:** ST3RLIGHT · STARDEVS  
**Version:** `v1.0.0` (`versionName = "1.0.0"`, `versionCode = 21`)  
**Staged Artifact:** `public/build-outputs/SWIFT-CUBE-v1.0.0-debug.apk` (35 MB, debug-signed)  
**SHA-256:** `6eebe09d3d375c44e67f8b181a987ef9ddf4fa0d6d09a103c3285819c03b1b6f`

## Automated Verification Results
- **Unit & Robolectric Suites:** **31 / 31 PASS**
- **Tests:** **213 / 213 PASS** (`0` failures, `0` errors, `0` skipped)
- **Debug APK Assembly (`:app:assembleDebug`):** **PASS**
- **Applet Compilation (`compile_applet`):** **PASS**

## V1.0.0 Highlights Verified by Tests
- **Local-First Release (No Accounts/Profiles/Passwords/Google Sign-In/Community Tab):** Startup routes directly from Welcome → Onboarding → local workspace (`AppFlowState.Guest`) with SWIFT AI Assistant preserved.
- **Smart Cube AR `"Continue Anyway"` (No-Cube Mode):** Opens a clean timer, scrambler, small 2D scramble preview (`ScrambleDiagram2D`), and vertical 3-dots menu while keeping `isVirtualCubeVisible == false` until a real BLE smart cube connects.
- **Local MP3 Music Player:** Zero-permission SAF `OpenDocument` import stored under `filesDir/music/` with independent in-app `−` / `+` volume controls and slider.
- **What's New Changelog:** Direct per-release layout (Version, Description, Additions, Fixes) with clickable **Check it out** route jumps.
- **Selective Local Archive & Shareable Config:** Checkboxes (`All`, `Personalization & Design`, `Times & Sessions`, `Timer Settings`, `Music Settings`), SAF export/import, share intent, and strict stripping of private local file paths (`backgroundImagePath`, `backgroundVideoPath`, `localPath`).
- **Design Sync & Runtime Fixes:**
  - Synced Timer top bar, bottom bar, scramble block, stats strip, recent strip, goals/chart cards, and floating bottom nav bar with `applyUiStyleBlend` frosted glass styling.
  - Fixed blank white **`OK`** penalty button contrast using `PersonalizationColorMath.computeOnAccentArgb`.
  - Fixed a real runtime crash caught by Robolectric in `UiStyleSurface.resolveBlendCornerRadiusDp` (`coerceIn(18f, maxDp)` threw `IllegalArgumentException` when `maxDp < 18f`).
  - Fixed flaky CI test failure in `PersonalizationV102Test.t15_offlinePersonalization_worksWithoutFirebase` (global `FirebaseApp.getApps` singleton check).
  - Updated `V100FullReleaseTest.kt` and affected legacy suites to match the V1.0.0 contract.

## Honest Unverified Hardware / Signing Disclosures
- Physical Bluetooth LE smart cube GATT hardware testing (GAN, GoCube, Giiker, QiYi, MoYu) and audio speaker playback were **not** executed on physical devices in this headless Linux build container.
- The staged APK is a **debug-signed APK** (`debug.keystore`), not a production Play Store upload-key release APK.
