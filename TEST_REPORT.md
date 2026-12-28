# Test & Verification Report

- **Developer:** ST3RLIGHT / ST3RLIGHT TEAM
- **Active Build Identity:** `com.stardevs.swiftcube` · `versionCode = 20` · `versionName = 1.0.7-beta`
- **Build Environment:** Linux cloud build container (**no physical Android device, camera, Bluetooth radio, emulator, or ADB**)

---

## 1. Automated Verification Results (Executed & Verified)

| Check | Command / Tool | Result |
|---|---|---|
| Full JVM + Robolectric Unit Test Suite | `./gradlew :app:testDebugUnitTest --console=plain` | **PASS — 28 suites, 186/186 passed, 0 failed, 0 errors, 0 skipped** |
| Debug APK Assembly | `./gradlew :app:assembleDebug --console=plain` | **PASS** |
| AI Studio Applet Build | `compile_applet` | **PASS — Build succeeded** |

*Note: The `diagnostic` build variant has been completely removed.*

### Staged Artifact (DEBUG-SIGNED ONLY — NOT a Production Release)

| File | SHA-256 | Size | Signing |
|---|---|---|---|
| `public/build-outputs/SWIFT-CUBE-v1.0.7-beta-debug.apk` | `bbcf6d7d31a0ea5e35698390f8ad111c5656eeb8c521824bce89063e80ba396c` | debug build | `debug.keystore` |

Checksum also recorded in `public/build-outputs/SHA256SUMS.txt`.

---

## 2. New Unit Tests Added in `SwiftTimerSpecAdditionsTest.kt`

1. `cubePoseTracker_hysteresisSnapsToConfirmedCenterFaceAndFollowsParallax` — **PASS**
   - Verifies a single stray center frame does not snap orientation.
   - Verifies 3 consecutive `RED` center frames confirm `RED` front and smoothly interpolate yaw toward `+56°`.
   - Verifies horizontal centroid shift increases yaw parallax smoothly.
2. `cubePoseTracker_holdsPoseOnOcclusionAndYieldsToManualOrbit` — **PASS**
   - Verifies occlusion freezes pose and reports `"Occluded — holding last pose"`.
   - Verifies manual orbit sets `"Manual angle"` and suppresses auto-snapping during cooldown.
3. `statisticsCalculator_computesWorstSingleAo50AndAo100WithDnfRules` — **PASS**
   - Verifies `worstSingleMs` ignores DNFs and `Ao50`/`Ao100` stay `null` below window size.
   - Verifies WCA `trim(50) = 3` (3 DNFs succeed; 4 DNFs yield `null`).
   - Verifies WCA `trim(100) = 5` (5 fastest solves trimmed to `12_000ms`; 6 fastest drop `Ao100` below `12_000ms`).
4. `backupManager_exportCsvEscapesSpecialCharsAndIncludesPenalties` — **PASS**
   - Verifies RFC-4180 quoting/doubled quotes for commas and quotes inside session names and notes, header schema, `plus2` (`+2000ms` effective, `12.25+` formatted), and `dnf` (blank `effectiveMs`, `DNF` formatted).

### New Recognition Unit Tests Added in `CubeDetectorTest.kt`
1. `cubeDetector_detectsOffCenterCubeOnLeftAndRight` — **PASS**
2. `cubeDetector_ignoresUniformWallAndSkinBackground` — **PASS**
3. `cubeDetector_tracksMovementSmoothlyAndDropsLockAfterFiveMissedFrames` — **PASS**
4. `stickerColorClassifier_separatesVividRedAndWarmOrange` — **PASS**
5. `cubePoseTracker_scalesZoomFromDetectedBoundsAndFreezesDuringManualOrbit` — **PASS**

### Pre-Existing Regression Coverage Confirmed Passing (Included in 181/181)
- `Phase10AutoTrackTest` — verified `WALLPAPER_BACKDROP` clean arena, menu access for `Start / Inspect` & `Scan 6 Faces`, `PAUSED`/`REPORT` `OK / +2 / DNF / HIDE` pills, white balance auto-tune, and penalty persistence into Room.
- All 25 remaining suites covering cube state engine, TNoodle scrambles, timer mechanics, Room persistence, JSON backup/restore, personalization, theme override rules, and version checks.

---

## 3. Unverified Physical Hardware Matrix (Must Be Tested on Device)

Because this container has no physical Android hardware, emulator, or ADB, the following **could NOT be verified here** and remain **UNVERIFIED**:

| Capability | Status | What to Test on a Real Phone |
|---|---|---|
| Live front-camera initialization & mirroring | **UNVERIFIED** | Grant camera permission, verify selfie lens opens headless in `WALLPAPER_BACKDROP` and visible in `Scan 6 Faces` / PIP. |
| Physical cube detection & pose stability | **UNVERIFIED** | Hold a real 3×3 cube across varying distances, tilts, and indoor/outdoor lighting; verify 3D cube tracks orientation smoothly. |
| Sticker color recognition & glare handling | **UNVERIFIED** | Run 6-face scanner under warm LED, daylight, and dim room light; tap cells to adjust if glare affects red/orange/white. |
| Live physical face-turn move recognition | **UNVERIFIED** | Perform real turns and whole-cube rotations; verify move tokens, auto-stop on solve, and occlusion recovery. |
| Bluetooth smart timer (`GAN` / `StackmatLink` / `QiYi`) | **UNVERIFIED** | Pair with real BLE/HID timer hardware; verify connect, start/stop, and disconnect recovery (`QiYi` protocol unverified). |
| Production release signing & upgrade path | **BLOCKED** | Requires ST3RLIGHT's private upload keystore (`scripts/generate-release-keystore.sh`) + `apksigner verify` + real device install/upgrade check. |
| GitHub Actions remote build | **UNVERIFIED** | Push changes via AI Studio's GitHub panel and verify `.github/workflows/android.yml` completes. |
