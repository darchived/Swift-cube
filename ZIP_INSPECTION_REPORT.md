# Source / Project Inspection Report

- **Developer:** ST3RLIGHT / ST3RLIGHT TEAM
- **Active Workspace:** Live native Android project (`SWIFT CUBE` / `com.stardevs.swiftcube`, `versionCode = 20`, `versionName = 1.0.7-beta`)
- **Original ZIP Note:** **No standalone `.zip` archive was attached or present inside this container.** Inspection was performed directly across the live project tree (`/app`, `/gradle`, `/scripts`, `/.github`, root docs).

---

## 1. Identity & Package Compatibility Finding (Critical)

| Field | Master Spec Request | Active Workspace on Disk | Action Taken |
|---|---|---|---|
| App name / brand | `SWIFT Timer` (`ST3RLIGHT`) | `Swift Cube` (`ST3RLIGHT` / `STARDEVS`) | Preserved pending explicit approval |
| Package / `applicationId` | `com.stardevs.swifttimer` | `com.stardevs.swiftcube` | **Kept unchanged** — `app/google-services.json` is bound to `com.stardevs.swiftcube` |
| `versionCode` | `1` | `20` | **Kept unchanged** — lowering breaks in-place updates on installed devices |
| `versionName` | `0.0.1` | `1.0.7-beta` | **Kept unchanged** pending approval |

Per Part 1 of the specification, the package name was **not** changed silently because renaming `applicationId` breaks `processDebugGoogleServices` and in-place upgrades over existing installs.

---

## 2. Module-by-Module Inventory

| Package / Module | Status | Findings & Notes |
|---|---|---|
| `com.example.cameratimer` | Working + Upgraded | CameraX front-camera default with `display.rotation` `targetRotation` + `640×480` `ResolutionSelector`, pure-Kotlin full-frame `18×12` `CubeDetector` (cluster tracking, skin/wall suppression, 5-frame occlusion hold), `CubeFrameAnalyzer` (tracks inside detected cube bbox or fixed 6-face reticle, tightened skin bounds so red/orange stickers aren't flagged as hands), `HandMotionTracker` (selfie-safe occlusion baseline), `PhysicalCubeMoveRecognizer`, `SixFaceScannerOverlay` (live editable 3×3 grid), `CubePoseTracker` (hysteresis center orientation + centroid parallax + distance zoom scaling), `ARCubeTrackingOverlay` (live corner brackets & 3×3 sticker dots on live camera/PIP views only — `WALLPAPER_BACKDROP` preserved pure). |
| `com.example.solver` | Working + Upgraded | `StickerColorClassifier` fixed inverted indoor `redBias`/`orangeBias` so vivid red stays `RED` and warm orange favors `ORANGE`. |
| `com.example.playground` | Working | Interactive 3D cube (`InteractiveCube3D.kt`) supporting 2×2–7×7 cubes, orbit, turn animations, customizable appearance. |
| `com.example.timer` | Working + Upgraded | Monotonic clock engine, hold-to-start, 15s inspection, `+2`/`DNF`, 13 WCA events (`CubeEvent`), TNoodle random-state scrambles, Room database (`SolveRepository`), JSON backup/import (`BackupManager`). **Added in this pass:** `worstSingleMs`, `currentAo50Ms`, `bestAo50Ms`, `currentAo100Ms`, `bestAo100Ms` in `TimerStats.kt` + UI rows in `HistoryAndStatsScreen.kt`; RFC-4180 `exportCsv()` in `BackupManager.kt` + **Export CSV** UI button in `TimerSettingsScreen.kt`. |
| `com.example.personalization` | Working + Fixed | Full theme editor, live preview, image & lossless live video wallpaper host (`AppBackgroundHost`), glass/shape HUD blender, 7-role RGB + Hex unlimited custom color designer. Fixed `Theme.kt` so `accentPreset` no longer overrides custom `primaryColorHex`. |
| `com.example.externaltimer` | Working (Real BLE/HID) | Real Android BLE GATT (`GAN` Smart Timer/Halo + `StackmatLink`) and HID keyboard timer support; zero mock devices. QiYi BLE protocol remains honestly unverified without physical hardware. |
| `com.example.auth` / `cloud` / `social` | Working (Config-bound) | Firebase Google Sign-In via Credential Manager + Firestore bound to `com.stardevs.swiftcube` in `app/google-services.json`. |
| `com.example.methodbook` / `training` / `cubingdata` | Working | CFOP/training guides, algorithm references, session plan analytics. |
| `com.example.ui` | Working | Adaptive Material 3 navigation (`SwiftCubeNavHost`), clickable `home_profile_card` linking to account profile, settings, and stats. |
| `com.example.ludo` / `assistant` | Present | Pre-existing secondary modules retained untouched. |

---

## 3. Gradle, Manifest, Permissions & Assets

- **Android Manifest (`app/src/main/AndroidManifest.xml`):** Play-policy compliant — **zero** broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`). Uses zero-permission Photo Picker for media.
- **Signing (`app/build.gradle.kts`):** `release` signing config reads `KEYSTORE_PATH` (default `my-upload-key.jks`), `STORE_PASSWORD`, `KEY_PASSWORD`, alias `upload`. `debug` uses `debug.keystore`. The `diagnostic` variant has been completely removed.
  - **Blocker:** No production upload keystore exists in this container — only `debug.keystore`.
- **Google Services:** `googleServices { missingGoogleServicesStrategy = WARN }`.
- **CI Workflow (`.github/workflows/android.yml`):** Configured for `BASE_VERSION_CODE=20`, `1.0.7-beta`. Container has **no GitHub push credentials** — remote push/CI must be triggered via AI Studio's GitHub panel.
- **Reusable Scripts & Docs:** `scripts/generate-release-keystore.sh`, `RELEASE_SIGNING.md`, `CAMERA_SOLVE_ARCHITECTURE.md`, `TIMER_AND_SCRAMBLES.md`, `PROJECT_STATUS.md`, `ALGORITHM_SOURCES.md`, `CONTENT_VALIDATION.md`.

---

## 4. Feature Gap Matrix vs Master Spec

| Feature | Status |
|---|---|
| Front-camera CameraX live analysis + mirror/rotation | Implemented (unverified on physical hardware) |
| Wallpaper-backdrop AR mode (no forced raw camera) | Implemented & preserved |
| Guided 6-face optical scanner with editable grid | Implemented |
| Real-time 3D cube pose/orientation follower (`CubePoseTracker`) | Implemented (single-camera limitation disclosed) |
| Active solve layout flip (timer LEFT / cube RIGHT) | Implemented |
| Separate interactive 3D cube (2×2–7×7) | Implemented |
| Speedcubing timer (hold, 15s inspection, `+2`/`DNF`, TNoodle) | Implemented |
| 13 WCA puzzle events | Implemented |
| Stats: `best`, `worst`, `Mo3`, `Ao5`, `Ao12`, `Ao50`, `Ao100`, session mean/avg | Implemented |
| JSON backup/restore + RFC-4180 CSV export | Implemented |
| Full personalization (themes, video/image wallpaper, RGB+Hex designer) | Implemented |
| Real BLE GATT & HID keyboard timer support | Implemented (unverified on physical BLE hardware) |
| Signed production release APK (`upload` key) | **Blocked** (no upload keystore in container) |
| Physical device CV/AR/BLE validation | **Blocked** (no phone/emulator/ADB/camera/BLE in container) |
| Original supplied ZIP inspection | **N/A** (no ZIP file provided; live workspace inspected) |
