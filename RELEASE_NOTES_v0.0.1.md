# Release Notes & Build/Signing Guide

> **Honest Delivery Status:** This build is **not** a production-signed `SWIFT Timer v0.0.1` release APK. No production upload keystore exists in this environment, and the active project remains `com.stardevs.swiftcube` (`versionCode = 20`, `versionName = 1.0.7-beta`) to prevent breaking Firebase (`app/google-services.json`) and in-place updates on existing devices.

---

## 1. Why `applicationId` and `versionCode` Were Preserved

- `app/google-services.json` is bound to `com.stardevs.swiftcube`. Renaming to `com.stardevs.swifttimer` breaks `processDebugGoogleServices` and Google Sign-In unless Firebase is re-registered with a new package name and new `google-services.json`.
- Existing installs use `com.stardevs.swiftcube` at `versionCode = 20` (`v1.0.7-beta`). Resetting to `versionCode = 1` prevents in-place Android upgrades.
- Per Part 1 of the specification, the package identity is kept intact pending explicit confirmation.

---

## 2. Changes Completed in This Build

1. **Front-camera live pose tracking (`CubePoseTracker.kt`):** Smoothly rotates/tilts the floating 3D cube using physical cube centroid parallax and hysteresis-filtered visible center sticker color, holds pose on occlusion/shake, and yields briefly during manual orbit drags.
2. **Reference-video AR HUD layout (`CameraTimerScreen.kt`):**
   - Active solve (`RUNNING` / `INSPECTION`): large white timer digits on **LEFT**, large floating 3D cube on **RIGHT**.
   - Idle / paused / post-solve (`SETUP`, `PAUSED`, `REPORT`, `SCRAMBLE_CHECK`): smaller tilted 3D cube on **LEFT**, giant white timer digits on **CENTER/RIGHT** (with `OK / +2 / DNF / HIDE` pills directly above in `PAUSED` / `REPORT`).
   - Preserves pure bright full-bleed `WALLPAPER_BACKDROP` with headless CameraX analysis and zero forced raw camera feed.
3. **Complete timer statistics (`TimerStats.kt` + `HistoryAndStatsScreen.kt`):** Added `worstSingleMs`, `currentAo50Ms`, `bestAo50Ms`, `currentAo100Ms`, and `bestAo100Ms` using WCA trimmed-average DNF rules.
4. **CSV export (`BackupManager.kt` + `TimerSettingsScreen.kt`):** Added RFC-4180 escaped `exportCsv()` (`session,event,rawTimeMs,penalty,effectiveMs,formatted,scramble,timestampMs,note`) alongside existing JSON backup/restore.
5. **Previously completed v1.0.7-beta fixes retained:** CameraX executor lifecycle crash fix, headless `ImageAnalysis` (removed `1.dp` stalling preview), aspect-correct square ROI, indoor LED sticker classification tweaks, editable live 6-face scanner grid, `Theme.kt` custom primary color override fix, 7-role RGB+Hex color designer, clickable dashboard profile card.
6. **Reports delivered:** `REFERENCE_ANALYSIS.md`, `ZIP_INSPECTION_REPORT.md`, `TEST_REPORT.md`, and this file.

---

## 3. Staged Artifacts (DEBUG-SIGNED ONLY — NOT PRODUCTION RELEASES)

Located under `public/build-outputs/` (with exact SHA-256 checksums in `public/build-outputs/SHA256SUMS.txt`):
- `SWIFT-CUBE-v1.0.7-beta-debug.apk` — debug-signed (`debug.keystore`)
- `SWIFT-CUBE-v1.0.7-beta-diagnostic.apk` — side-by-side debug-signed diagnostic build

Do **not** distribute debug-signed APKs as production releases.

---

## 4. How to Build & Sign a True Production Release APK

Run on a secure machine controlled by ST3RLIGHT (detailed guide in `RELEASE_SIGNING.md`):

```bash
# 1. Generate ST3RLIGHT's private upload keystore (never commit to git!)
bash scripts/generate-release-keystore.sh my-upload-key.jks

# 2. Export signing environment variables
export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
export STORE_PASSWORD="<your-store-password>"
export KEY_PASSWORD="<your-key-password>"

# 3. Build the signed release APK
./gradlew :app:assembleRelease --console=plain

# 4. Verify the signature
"${ANDROID_SDK_ROOT}/build-tools/"*/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

For Google Sign-In on the production build, register the production key's **SHA-1** and **SHA-256** fingerprints in Firebase Console and replace `app/google-services.json`.

---

## 5. Known Limitations & Unverified Hardware Items

- **No physical device / emulator / ADB** exists in this cloud build container: live front-camera optical tracking under real lighting, glare, hand blur, and rotation speed **must** be validated on a physical Android phone.
- **Single-camera physics limit:** A single front camera cannot see the opposite (`B`) face simultaneously; full 360° exact layer tracking without rotation requires either a BLE smart cube or multi-angle scan calibration.
- **Bluetooth timers:** Real BLE GATT (`GAN` Smart Timer/Halo) and HID keyboard code exists, but physical BLE hardware pairing has **not** been tested in this container. QiYi protocol remains unverified.
- **GitHub push / CI:** Remote pushing cannot be executed from this container; use AI Studio's GitHub panel to sync commits and trigger `.github/workflows/android.yml`.
