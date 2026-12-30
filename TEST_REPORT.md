# Test & Verification Report

- **Developer:** ST3RLIGHT / ST3RLIGHT TEAM
- **Active Build Identity:** `com.stardevs.swiftcube` · `versionCode = 20` · `versionName = 1.0.7-beta`
- **Build Environment:** Linux cloud build container (**no physical Android device, camera, Bluetooth radio, emulator, or ADB**)

---

## 1. Automated Verification Results (Executed & Verified)

| Check | Command / Tool | Result |
|---|---|---|
| Full JVM + Robolectric Unit Test Suite | `./gradlew :app:testDebugUnitTest --console=plain` | **PASS — 30 suites, 205/205 passed, 0 failed, 0 errors, 0 skipped** |
| Debug APK Assembly | `./gradlew :app:assembleDebug --console=plain` | **PASS** |
| AI Studio Applet Build | `compile_applet` | **PASS — Build succeeded** |

*Note: The `diagnostic` build variant has been completely removed.*

### Staged Artifact (DEBUG-SIGNED ONLY — NOT a Production Release)

| File | SHA-256 | Size | Signing |
|---|---|---|---|
| `public/build-outputs/SWIFT-CUBE-v1.0.7-beta-debug.apk` | `26f6a77d903d51ea3f721d943dac20d87bdceed8f0d1f77faa000a67a9998adb` | 35 MB | `debug.keystore` |

Checksum also recorded in `public/build-outputs/SHA256SUMS.txt`.

### Smart Cube AR, Timer Hold Fix & Theme Polish (`SmartCubeProtocolTest.kt` — 8/8 PASS)
- **CubePulse rule verified:** `isVirtualCubeVisible` is strictly `false` in `Disconnected`, `Scanning`, `Connecting`, and `Error`, and `true` only when `SmartCubeConnectionState.Connected`.
- **BLE protocol parsers verified:** GoCube (`0x2A` moves/quaternion/battery), Giiker (`0xAADB` 20-byte stream), GAN Gen2/Gen3 (`0x02`/`0x09`/`0x01` bounds checks), QiYi (AES-128-ECB + CRC16 verification/rejection), brand detection (`GAN`, `GoCube`, `Giiker`, `QiYi`, `MoYu`), and `quaternionToYawPitch`.
- **Timer hold-to-ready DNF regression:** Verified `IDLE → INSPECTION → hold → READY (hold satisfied) → release → RUNNING → tap → STOPPED` with `SolvePenalty.NONE`, backed by a persistent non-conditional root touch surface in `TimerDisplayCanvas.kt` with `CancellationException` safety.
- **Unverified hardware matrix (honest disclosure):** Physical Bluetooth LE pairing/streaming against real GAN, GoCube/Rubik's Connected, Giiker/Xiaomi, QiYi, and MoYu hardware **has not been tested** in this Linux cloud container (no BLE radio/device available).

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

### New Two-Layer Physical Tracking Unit Tests Added in `PhysicalCubeTrackerTest.kt` (11/11 PASS)
1. `detectsAndTracksPureGrayscaleCubeWithoutChromaHint` — **PASS** (pure monochrome 3×3 cube locked with `optionalChromaHint = null`, `colorsReadable = false`, 4-corner quad emitted).
2. `rejectsUniformWallBackgroundWithoutAcquiringObject` — **PASS** (uniform wall never acquires).
3. `maintainsLockUnderDimAndBrightLightingShifts` — **PASS** (same `objectId` retained across dim/bright exposure shifts).
4. `followsTranslationWithSameObjectIdAndNonZeroVelocity` — **PASS** (continuous X/Y lock, positive velocity & speed, same `objectId`).
5. `tracksInPlaneRotationAndReportsAngularVelocity` — **PASS** (folded `0°..90°` Sobel orientation & angular velocity track rotation).
6. `holdsIdentityThroughOcclusionReacquiresSameIdAndExpiresWhenLost` — **PASS** (`PREDICTED_OCCLUDED` coasting holds `objectId`, `REACQUIRED` preserves exact `objectId`, sustained loss cleanly drops to `LOST`).
7. `detectsCameraShakeFromBackgroundCornerDisplacement` — **PASS** (4-corner background block-matching consensus classifies `CAMERA_SHAKE`).
8. `classifiesHandMovementAroundSteadyCubeAndEmitsNoFalseMove` — **PASS** (inset-core flow vs. border ring classifies `HAND_MOTION_NO_TURN` and emits zero false moves in Layer B).
9. `rejectsUnrelatedDistractorObjectAndKeepsLockedIdentity` — **PASS** (smaller distractor never steals active `objectId`).
10. `layerBStaysSeparatedWhenColorsUnreadableAndConfirmsRealTransitionAfterRecovery` — **PASS** (Layer A lock with `colorsReadable = false` keeps `TRACKING` with 0 interruptions/fake moves; confirms `R` only after readable recovery).
11. `processingLatencyStaysLightweightAcrossRepeatedFrames` — **PASS** (average JVM frame processing time verified under `50ms`).

*Architecture note:* Pure-Kotlin zero-allocation `72×48` luminance tracking (Sobel + Harris corners + cluster-level orthogonality + `12×12` zero-mean unit-variance NCC template + background consensus) was selected over OpenCV (`~50–100 MB` native ABI bloat) and MediaPipe (generic object/hand models not trained on Rubik's Cube geometry or face turns).

### Pre-Existing Regression Coverage Confirmed Passing (Included in 197/197)
- `Phase10AutoTrackTest` — verified `WALLPAPER_BACKDROP` clean arena, menu access for `Start / Inspect` & `Scan 6 Faces`, `PAUSED`/`REPORT` `OK / +2 / DNF / HIDE` pills, white balance auto-tune, and penalty persistence into Room.
- All remaining suites covering cube state engine, TNoodle scrambles, timer mechanics, Room persistence, JSON backup/restore, personalization, theme override rules, and version checks.

---

## 3. Unverified Physical Hardware Matrix (Must Be Tested on Device)

Because this container has no physical Android hardware, recorded physical cube footage, emulator, or ADB, the following **could NOT be verified here** and remain **UNVERIFIED**:

| Capability | Status | What to Test on a Real Phone |
|---|---|---|
| Live front-camera initialization & mirroring | **UNVERIFIED** | Grant camera permission, verify selfie lens opens headless in `WALLPAPER_BACKDROP` and visible in `Scan 6 Faces` / PIP. |
| Physical cube detection rate on real video | **UNVERIFIED** | Hold a real 3×3 cube across varying distances, tilts, glare, monochrome shadows, and cluttered backgrounds; verify oriented quad & `objectId` lock persist even when stickers are unreadable. |
| Real-device FPS, latency, battery & thermals | **UNVERIFIED** | Enable Diagnostics sheet on low-end & mid-range phones to inspect actual `processingMs`, FPS, and thermal drift. |
| Live hand/face occlusion & reacquisition | **UNVERIFIED** | Cover the physical cube briefly with fingers/hand; confirm `OCCLUDED #N` holds pose with zero fake moves and returns `REACQUIRED #N` with the same `objectId`. |
| Sticker color recognition & glare handling | **UNVERIFIED** | Run 6-face scanner (`White → Green → Red → Orange → Blue → Yellow`) under warm LED, daylight, and dim room light; tap cells to adjust if glare affects red/orange/white. |
| Live physical face-turn move recognition | **UNVERIFIED** | Perform real turns and whole-cube rotations; verify move tokens, auto-stop on solve, and occlusion recovery. |
| Bluetooth smart timer (`GAN` / `StackmatLink` / `QiYi`) | **UNVERIFIED** | Pair with real BLE/HID timer hardware; verify connect, start/stop, and disconnect recovery (`QiYi` protocol unverified). |
| Production release signing & upgrade path | **BLOCKED** | Requires ST3RLIGHT's private upload keystore (`scripts/generate-release-keystore.sh`) + `apksigner verify` + real device install/upgrade check. |
| GitHub Actions remote build | **UNVERIFIED** | Push changes via AI Studio's GitHub panel and verify `.github/workflows/android.yml` completes. |
