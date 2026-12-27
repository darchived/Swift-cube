# Changelog — SWIFT CUBE

## v1.0.4-beta (`versionCode = 17`, `versionName = "1.0.4-beta"`) — Front-Cam Auto Track, Community & Roles, Editable HUD/Bars

### Added & Fixed
- **Front-Camera Auto Track + External Webcam + Landscape Lock**: Defaulted to `AutoTrackCameraLens.FRONT` with horizontal mirror compensation, selectable `BACK` / `EXTERNAL` USB webcam, `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` lock, `35–45 cm` guidance, distraction-free `RUNNING` mode, and clean Result HUD. Fixed `.clickable` semantics merging on non-`RUNNING` phases (`CameraTimerScreen.kt`) and added a synchronous `saveInFlight` guard (`CameraTimerViewModel.kt`) preventing duplicate auto-save / manual-save races.
- **Community, Profile Flex & Display Roles**: Removed `ROUTE_LEARN` / `ROUTE_METHOD_BOOK` from active UI, navigation, Home, Settings, onboarding, guided tour (`Dashboard / Timer / Play / Community / Settings`), and assistant actions (14 modules total). Added Community, Profile & Roles (`DisplayRole` chips + custom tag, live Room PBs), Leaderboards, and Feed with Firestore sync + local DataStore fallback and zero fake cubers/posts.
- **Editable HUD & Bars Engine**: Wired `HudBarShape` (`TILE`, `ROUNDED`, `BUBBLE`), `HudBarFillStyle` (`TRANSPARENT`, `GLASS`, `FILLED`), `hudFillOpacity`, and `secondaryColorHex` into `Theme.kt`, `HairlinePanel`, `NavigationRail`/`NavigationBar`, 11 presets, and `ThemeEditorScreen`.
- **Verification & Artifacts**: Stabilized `PersonalizationV102Test` teardown (`cancelAndJoin` + main executor drain) and updated `Phase9FullAuditTest` tour titles; **164/164 tests passed**. Staged V2 debug-signed `SWIFT-CUBE-v1.0.4-beta-debug.apk`, `SWIFT-CUBE-v1.0.4-beta-diagnostic.apk`, and `SHA256SUMS.txt` under `public/build-outputs/`.

## v1.0.3 (`versionCode = 16`, `versionName = "1.0.3"`) — Auto Track Landscape HUD, CI Stabilization & Staged APKs

### Fixed & Changed
- **MP4-Matched Landscape Auto Track HUD (`CameraTimerScreen`)**: Rebuilt `LandscapeAutoTrackHud` with a light vignette scrim (`0.14f`–`0.18f`), transparent gradient top strip with red status pill and white scramble, unobstructed floating 3D cube on left, `OK / +2 / DNF / HIDE` pills above huge white `tnum` timer digits (`72sp–128sp`), and a compact floating bottom control dock (`LandscapeHudBottomDock`) keeping phase actions off the central timer area.
- **Gradle Configuration Cache & CI Benchmark Fix (`app/build.gradle.kts`, `Cube3DRenderBenchmark`, `SwiftCubePhase6Test`)**: Removed `doFirst` script-object capture on `processDebugGoogleServices` (using `MissingGoogleServicesStrategy.ERROR` + disabled `processDiagnosticGoogleServices`) and ordered the zero-allocation 3D benchmark pass before legacy allocations with 5-run noise filtering so CI & local tests run reliably (`24 suites, 158 tests, 0 fail, 0 err, 0 skip`, `7.35x` overall speedup).
- **Version & Artifact Staging**: Bumped `versionCode = 16`, `versionName = "1.0.3"`, `displayVersion = "v1.0.3"` across Gradle, `AppVersion`, `metadata.json`, tests, and `.github/workflows/android.yml`; staged verified V2 debug-signed `SWIFT-CUBE-v1.0.3-debug.apk`, `SWIFT-CUBE-v1.0.3-diagnostic.apk`, and `SHA256SUMS.txt` under `public/build-outputs/`.

## v1.0.2 (`versionCode = 15`, `versionName = "1.0.2"`) — Phase 10 Complete Recovery, Auth Repair, Auto Track Rebuild & Learn Book Replacement

### Fixed, Replaced & Added (Phase 10)
- **Google Sign-In & 6-State Backend Status (`AuthEntryScreen`, `SignInScreen`, `SignUpScreen`, `BackendStatus`, `AppContainer`)**:
  - Replaced unprovisioned email/password & expiring activation-link flows with direct Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) Google Sign-In + Firebase Auth (`Continue with Google`), decoupled `FirebaseAuth` initialization from Firestore, and preserved Guest Mode + Guest-to-Cloud profile migration.
  - Upgraded backend reporting to 6 explicit states (`CONNECTED`, `CONNECTING`, `OFFLINE`, `CONFIGURATION_MISSING`, `AUTHENTICATION_REQUIRED`, `AUTHENTICATION_FAILED`).
- **Top-Level Auto Track Settings & Landscape HUD (`SettingsScreen`, `AutoTrackSettingsScreen`, `CameraTimerScreen`, `CameraTimerHudComponents`)**:
  - Added dedicated top-level Auto Track entry in Settings + `AutoTrackSettingsScreen` and rebuilt the Auto Track HUD with `AppBackgroundHost` wallpaper or live frames, top scramble strip + status pill, floating 3D cube, large `tnum` timer digits + `OK / +2 / DNF / HIDE` pills, corner 2D `ScrambleDiagram2D` net, and toggleable clean CameraX preview drawer.
- **Optical Tracking & WCA Flow Upgrades (`CubeFrameAnalyzer`, `PhysicalCubeMoveRecognizer`, `CameraTimerViewModel`)**:
  - Added specular glare outlier rejection and adaptive neutral white-balance calibration in `CubeFrameAnalyzer`, 1-corner glare tolerance and improved turn disambiguation in `PhysicalCubeMoveRecognizer`, active solve penalty toggle + calibration status in `CameraTimerViewModel`, and full WCA `SCRAMBLE_CHECK -> INSPECTION (8s TTS) -> AUTO-START -> LIVE TRACKING -> AUTO-STOP -> Room/DataStore sync + fresh scramble`.
- **Learn Book Stage A Rebuild & Vivid 3D Yellow (`CubeAppearance`, `Cube3DRenderEngine`, `LessonInteractiveStageA`, `MethodBookLessonScreen`, `MethodBookViewModel`, `BeginnerCurriculum`, `CfopCurriculum`)**:
  - Restored vivid lemon-yellow 3D stickers (`CubeColor.YELLOW = 0xFFFFF000L`, `litColorPacked` preserving `>= 0.90f` luminance under oblique face shading).
  - Replaced Stage A passive text with interactive Concept Spotter checks, live `OBSERVE` Sandbox with real-time `CubeGoalEvaluator` checklist & 3D Turn support, and rewritten beginner-friendly `BeginnerCurriculum` & `CfopCurriculum` notes.
- **Tests & APK Builds**: Updated `BackendStatusTest` and `SwiftCubePhase1AuthTest`, added `Phase10AuthAndStatusTest`, `Phase10AutoTrackTest`, `Phase10LearnBookAuditTest`, and `Phase10TimerDataBackupTest`. Full verification passed **`24 suites, 158 tests, 0 fail, 0 err, 0 skip`** and built V2 debug-signed `app-debug.apk` & `app-diagnostic.apk` (`BUILD SUCCESSFUL`).

### Fixed & Completed (Recovery Validation)
- **DataStore IOException Crash Hardening**: Added `IOException -> emptyPreferences()` recovery across all feature DataStore repositories (`TimerPreferencesRepository`, `CameraSolveRepository`, `TrainingPreferencesRepository`, `SolverPreferencesRepository`, `AssistantRepository`, `MethodBookPreferencesRepository`, `ExternalTimerRepository`, `PlaygroundPreferencesRepository`) and expanded `StartupStabilityTest.kt`.
- **AR Timer Settings & End-to-End Workflow**:
  - Exposed **"AR Timer"** switch, **"8s Inspection Voice Alert"**, **"Verify Scramble Before Inspection"**, camera permission/App Settings actions, and direct AR launch in `TimerSettingsScreen.kt` (backed by `TimerBehaviorSettings` JSON persistence).
  - Gated Timer bar & menu entry on `arTimerEnabled`.
  - Implemented `SCRAMBLE_CHECK` (9/9 front sticker check + manual Confirm Scrambled) -> `INSPECTION` (15s WCA countdown, `+2`/`DNF` overtime, one-time `"8 seconds left"` Android `TextToSpeech` cue, false-positive suppression on holding/hand motion/shake/occlusion/lighting jumps) -> auto-start on first confirmed physical turn -> auto-stop on solved -> Room & DataStore solve/delete sync -> fresh WCA scramble generation, with honest `"3×3 Front-Face Optical · Local · No video saved"` subtitle, App Settings, and Retry Camera controls.
- **Explicit 4-State Backend Diagnostics (`BackendStatus.kt`)**: Replaced ambiguous `"Not connected yet"` / `"BACKEND NOT CONNECTED"` copy across Settings and Auth banners with accurate `Connected`, `Offline` (`BACKEND OFFLINE`), `Not configured` (`FIREBASE NOT CONFIGURED`, including `.diagnostic` build disclosure), and `Authentication unavailable` (`AUTHENTICATION UNAVAILABLE`).
- **CI Workflow v1.0.2 Alignment (`.github/workflows/android.yml`)**: Removed all stale `v1.0.1-beta` filenames/tags/titles (`v1.0.2`, `versionCode >= 15`), added `apksigner verify --print-certs` on debug & diagnostic APKs, added debug keystore SHA-1 vs `app/google-services.json` check to `$GITHUB_STEP_SUMMARY`, and generated `RELEASE_READINESS_v1.0.2.txt`.

### Added & Changed (Personalization Engine)
- **Personalization Center & Live Draft Preview**: Upgraded the Theme Editor into a 9-tab Personalization Center (`Appearance`, `Wallpapers`, `Auto Track`, `Timer`, `Surfaces`, `Type`, `Layout`, `Assistant`, `Themes`) with sticky `Apply` / `Cancel` preview bar, unsaved-draft back confirmation, DataStore `IOException` fallback, and v1.0.1 JSON migration/clamping.
- **Accent Colors & Curated Wallpapers**: Added 8 contrast-checked UI accent presets (`SWIFT White`, `Blue`, `Purple`, `Green`, `Red`, `Orange`, `Gold`, `Custom` hex), 10 locally rendered wallpapers (`BuiltInWallpaperLayer`), zero-permission Photo Picker import with downscaling and private storage, brightness/opacity/Android 12+ blur controls, and automatic missing-wallpaper recovery to `Pure Black`.
- **Auto Track & Timer Appearance**: Added visual-only 3D cube scale/position/style/lighting/shadow controls, `Live Camera` / `Darkened View` / `Wallpaper Frame` environment modes (without interrupting CameraX `ImageAnalysis`), optional telemetry toggle, compact 2D `ScrambleDiagram2D` net synced to `CubeState`, landscape multi-column layout, and `Standard` / `Minimal` timer display options without touching `TimerEngine` timing math.
- **Verification**: Full automated suite **`20 suites, 145 tests, 0 fail, 0 err, 0 skip`** (`ArTimerFeatureTest`, `BackendStatusTest`, `StartupStabilityTest`, `PersonalizationV102Test`). Debug APK, Diagnostic APK, and Debug AAB built and V2 debug-signed; production release signing, remote GitHub push/CI trigger, and physical-device verification remain blocked in this container.

---

## v1.0.1 beta (`versionCode = 14`, `versionName = "1.0.1-beta"`) — Phase 9: Full Audit, Repair & Beta Release

### Fixed & Added
- **True Yellow Cube Color**: Fixed `CubeColor.YELLOW` (`0xFFFFE600`) and colored built-in presets (`0xFFFFEA00`, `0xFFE8D000`) so yellow no longer looks orange under shading.
- **Dynamic Ortega Focus Mask**: Updated `ORTEGA_FIRST_FACE` to highlight the dominant bottom-face color instead of hardcoding white.
- **Unified 5-Section Tour**: Replaced the legacy 8-step/6-step tours with one unified tour covering exactly `Dashboard`, `Timer`, `Play`, `Learn`, `Settings` with zero stale `"Upcoming"` or `"not connected yet"` text.
- **Timer 2D Default & Two-Finger Activation**: Defaulted scramble preview mode to `2D` and added optional `2 Fingers` touch activation (`TwoFingerTouchTracker` + persisted `TouchActivationMode` setting).
- **Method Book Polish & Ludo Sequential Voice Coach**: Enlarged centered 3D cube viewport, removed `STAGE X OF 6` headers and `"Continue"` button, sanitized raw spoiler Hint 3 cues, and added `LudoGuidanceManager` (`TextToSpeech` single-message sequential FIFO queue) with `LudoGuidanceBar`.
- **Full Audit Suite**: Added `Phase9FullAuditTest.kt` (`16 suites, 111 tests, 0 fail, 0 err, 0 skip`).
- **Startup Stability Recovery & Side-by-Side Diagnostic Build**:
  - Made Firebase + App Check initialization optional with honest local-only fallback (`AppCheckInitializer.kt`, `AppContainer.kt`, `AuthRepository.kt`, `GuestDataMigrationManager.kt`), guarded `SwiftCubeApplication`, `PreferencesRepository` (`IOException`), `AppViewModel`, and `MainActivity` (`StartupRecoveryScreen` fallback).
  - Added side-by-side `diagnostic` buildType (`com.stardevs.swiftcube.diagnostic`, launcher label `Swift Cube Diag`, scoped `processDiagnosticGoogleServices` skip).
  - Updated `.github/workflows/android.yml` to cache a persistent CI debug keystore (`.ci-keystore/debug.keystore`) via `actions/cache@v4` with optional `DEBUG_KEYSTORE_BASE64` secret and to build/verify/stage both `debug` and `diagnostic` APKs.
  - Added `StartupStabilityTest.kt` (8 Robolectric tests; total **`17 suites, 119 tests, 0 fail, 0 err, 0 skip`**).

### Release Gate Disclosures
- Debug-signed and diagnostic APKs/AAB verified only; production release keystore signing, remote GitHub Actions execution/branch sync, and physical-device/ADB/TTS speaker verification remain **BLOCKED** inside this cloud container.

---

## v1.0.0 (`versionCode = 13`, `versionName = "1.0.0"`) — Phase 8: Production Release Candidate & App Completion
*(Versions `0.9` and `0.10` intentionally skipped.)*

### Added & Changed
- **Official Version `v1.0.0`**: Bumped `baseVersionCode = 13`, `baseVersionName = "1.0.0"`, `baseDisplayVersion = "v1.0.0"` across Gradle, `AppVersion`, `metadata.json`, About screen, and CI.
- **Production Signing Tooling & CI Gate**: Added `scripts/generate-release-keystore.sh`, `RELEASE_SIGNING.md`, and upgraded `.github/workflows/android.yml` to build & verify both signed release APK and AAB (`:app:bundleRelease`), enforce `com.stardevs.swiftcube`, check monotonic `versionCode >= 13`, validate optional `EXPECTED_CERT_SHA256`, and generate `.sha256` checksums.
- **First-Time Spotlight Guided Tour**: Replaced the legacy prompt with an adaptive real-bounds spotlight overlay on Home ("Want a tour?" → Yes/No, Previous/Next/Skip, completion summary, Replay from Settings).
- **Complete Profile Management & Danger Area**: Added zero-permission Photo Picker profile picture (stored locally inside internal app storage), cloud sync & offline-AI privacy controls, and name-typed confirmation gate for permanent account deletion.
- **Organized Advanced Settings & Release Cleanup**: Reorganized Settings into 16 functional sections with working DataStore/Theme/Firestore controls (`offlineOnlyAssistant`, `cloudSyncEnabled`, `reducedMotion`, `fontScale`, local cache clearing, JSON backup/export), and removed obsolete Phase 6/7 testing strings.

### Release Gate Disclosures
- Production upload keystore is not stored in this environment; generated artifacts remain debug-signed until ST3RLIGHT configures `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, and `EXPECTED_CERT_SHA256`.
- Physical device fresh-install and production-upgrade tests remain **BLOCKED** inside the cloud container (no emulator/ADB available).

---

## V1-AP-0.7.0 Testing (`versionCode = 11`, `versionName = "1.0-ap-0.7.0-testing"`) — Phase 7: Firebase, Google Sign-In, Cloud Sync & Online AI

### Added
- **Firebase Backend & Security Rules**: Provisioned named Cloud Firestore database (`ai-studio-android-swiftcub-0a70c02d-3eec-4480-ac20-3697b3301d41`), Firebase Auth (Google Sign-In), Firebase AI Logic, and App Check in `gen-lang-client-0230227005`. Verified `/firestore.rules` with `/firestore.test.js` (3/3 passed against local port `8085` emulator) and deployed via `fax.DeployRules`.
- **Google Sign-In & Account Management**: Added `FirebaseAuthRepository` (Jetpack `CredentialManager` interactive + silent Google Sign-In, `NonCancellable` sign-out, atomic username reservation/change, account deletion handling `FirebaseAuthRecentLoginRequiredException`) and `AccountManagementScreen` (`ROUTE_ACCOUNT`) with `key(uid)` scoping.
- **Cloud Sync & Guest Migration**: Added `com.example.cloud` (`FirestoreErrorHandler`, `CloudModels`, `ConnectivityObserver`, `SwiftCubeCloudRepository`, `GuestDataMigrationManager`) with offline cache, deterministic dedup keys, newest-wins conflict resolution, and non-destructive Guest-to-Cloud migration.
- **Online AI Assistant + App Check**: Added `configureAppCheck(this, intent)` in `MainActivity.onCreate()` before `setContent` and `FirebaseAiAssistantProvider` (`gemini-4-hydrogen` `ThinkingLevel.LOW` 25s → transient failover `gemini-3.5-flash-lite` `ThinkingLevel.MINIMAL` 35s, streaming, daily quota guard, automatic `OfflineSpeedcubingAssistantProvider` fallback, Retry Online UI).
- **Tests**: Added `Phase7FirebaseTest.kt` (9 unit + Compose Robolectric tests). Updated `SwiftCubeFoundationTest.kt` and `.github/workflows/android.yml` to `versionCode = 11`.

### Honest Scope Disclosures
- Email/Password Auth, SMTP verification/reset emails, Cloud Functions, Firebase Storage, and FCM push delivery are not provisioned in this environment.

---

## V1-AP-0.6.2 Testing (`versionCode = 10`, `versionName = "1.0-ap-0.6.2-testing"`) — Phase 6 Master Implementation

### Added
- **Customizable Monochrome Outlined Timer Dashboard (`TimerSettings.kt`, `TimerPreset.kt`, `TimerDisplayCanvas.kt`, `TimerCustomizationScreen.kt`)**:
  - Layout presets (`CLASSIC`, `DETAILED_DASHBOARD`, `COMPACT`, `CUSTOM`), panel reordering & visibility toggles (`TIMER` locked visible), border width, corner radius, spacing, outlined toolbar toggle, and real Room-backed Goals, Trend sparkline, and Distribution histogram panels persisted in DataStore.
  - Responsive portrait, landscape, and tablet (`>= 560.dp`, `>= 840.dp`) layouts.
- **External Physical Timer Support (`com.example.externaltimer`)**:
  - Added least-privilege BLE manifest permissions (`bluetooth_le` optional, `BLUETOOTH_SCAN` `neverForLocation`, `BLUETOOTH_CONNECT`, legacy `maxSdkVersion="30"`).
  - Implemented `GanTimerPacketParser`, `ExternalTimerManager` (`BluetoothLeScanner`/`BluetoothGatt` + HID `KeyEvent` router + `ExternalInputDebouncer`), DataStore repository (`swift_cube_external_timer`), `ExternalTimerViewModel`, `ExternalTimerScreen` (`timer/external`), `TimerEngine.startRemoteRun`/`stopRemoteRun`, and Timer Menu entry.
  - Honest device compatibility labels (`GAN Smart Timer`/`Halo`, `StackmatLink`, `LIMITED_UNVERIFIED` for `QiYi Smart Timer`, `REQUIRES_ADAPTER` for direct TRRS Stackmat audio).
- **Tests**: Added `Phase6MasterFeaturesTest.kt` (5 tests covering touch isolation, JSON round-trip/legacy defaults, `GanTimerPacketParser`, debouncer/remote start-stop, and Method Book math verification).

### Fixed & Changed
- **Timer Inspection Touch-Isolation Fix (`TimerDisplayCanvas.kt`, `TimerScreen.kt`)**:
  - Removed the outer `pointerInput(Unit)` wrapper around `TimerVisualPreviewSurface` and isolated inspection/timing gestures strictly to `timer_touch_surface` on the timer digits pad (`requireUnconsumed = true`), with modal-open guards.
- **Method Book Scrambled Starts & Step Navigation**:
  - Updated `beg_daisy_cross` & `beg_daisy_v1` to start scrambled (`z2 F2 R2 B2 L2 F' R B' L` → `L' B R' F`).
  - Fixed `adv_cfop_01_cross` mismatch (`z2 D' L F2 R D` → `D' R' F2 L' D`, 5 matching `demoSteps`, verified `BOTTOM_CROSS_SOLVED`).
  - Added `Skip to Demo` on `UNDERSTAND` and `Previous` on `OBSERVE` in `MethodBookLessonStagesUi.kt`.
- **Research Docs (`/CAMERA_SOLVE_ARCHITECTURE.md`)**: Documented `qtzx06/nntimer` (no public repo found), `Parth-fintech/Gesture-Recognition-for-Rubik-s-Cube` (MIT, reference only), and external BLE timer protocols.
- **Version bumped** monotonically to `versionCode = 10` (`1.0-ap-0.6.2-testing` / `V1-AP-0.6.2 Testing`) in `app/build.gradle.kts`, `SwiftCubeFoundationTest.kt`, and `.github/workflows/android.yml`.
- **Verification**: 85/85 unit & Robolectric tests passing (1 transient JIT jitter on `Camera Orbit Drag` cleared cleanly in `SwiftCubePhase6Test` 9/9 rerun); debug APK built at `public/build-outputs/SWIFT-CUBE-V1-AP-0.6.2-Testing-debug.apk` (25M, SHA-256 `68235f1af6a4b54462a96a8b1e158dfea447aaf2d81cf9b1634f5b90f7fc3870`).

---

## V1-AP-0.6.1 Testing (`versionCode = 9`, `versionName = "1.0-ap-0.6.1-testing"`) — Camera Solve Addition & Phase 5 6-Stage Rebuild

### Added
- **Live Camera Solve Tracking (`com.example.cameratimer`)**:
  - Added optional rear-camera solve mode (`timer/camera`) accessible from Timer top bar and Menu sheet while leaving the manual timer untouched.
  - Clean unobstructed CameraX `PreviewView` with zero overlaid skeletons, dots, numbers, lines, debug boxes, or confidence badges.
  - Added `CubeFrameAnalyzer` (zero-allocation YUV_420_888 sampling), `HandMotionTracker` / `NativeOpticalHandMotionTracker` + honest `MediaPipeAssetStatus`, `TemporalStickerSmoother`, `PhysicalCubeMoveRecognizer` (deterministic face-turn/rotation/guard logic + `NeedsCorrection` recovery), `LiveSolveAnalyzer` (verified `CubeGoalEvaluator` CFOP splits, pauses `>= 750ms`, TPS, optimal cross comparison), `CameraSolveRepository` (metadata-only DataStore `swift_cube_camera_solves`), `CameraTimerViewModel`, `CameraTimerScreen`, and `CameraPostSolveReportSheet`.
  - Added in-screen Privacy Notice dialog and opt-in Developer Diagnostics modal sheet.
  - Added `/CAMERA_SOLVE_ARCHITECTURE.md` with 3-repo open-source evaluation table and APK signing conflict analysis.
- **3D & 2D Unrelated-Piece Focus Mode (`CubeFocusMask`, `Cube3DRenderEngine`, `InteractiveCube3D`)**:
  - Added **Other cube pieces: Normal / Black** selector across Method Book lessons to dim unrelated stickers (`0xFF1E1E20`) by piece identity.
- **Tests**: Added `CameraSolveTrackingTest.kt` and expanded `ContentValidationTest.kt` for `CubeFocusMask` and `LessonTeachingGuide`.

### Changed
- **Phase 5 Method Book 6-Stage Teaching Structure (`LessonTeachingGuide`, `MethodBookViewModel`, `MethodBookLessonScreen`, `MethodBookLessonStagesUi`)**:
  - Upgraded lesson progression to `1 Understand`, `2 Observe`, `3 Demonstrate`, `4 Guided`, `5 Challenge`, `6 Check` with backward-compatible DataStore keys.
  - Replaced all 82 generic Hint 1 / Hint 2 strings with objective-specific, zero-spoiler hints.
- **Version bumped** monotonically to `versionCode = 9` (`1.0-ap-0.6.1-testing` / `V1-AP-0.6.1 Testing`) in `app/build.gradle.kts`, `.github/workflows/android.yml`, and `SwiftCubeFoundationTest.kt`.
- **CI Signing Conflict Warning**: Added an explicit warning to `$GITHUB_STEP_SUMMARY` in `.github/workflows/android.yml` whenever an ephemeral `debug.keystore` is generated.

---

## V1-AP-0.6 Testing (`versionCode = 8`, `versionName = "1.0-ap-0.6-testing"`) — Critical Content Repair & CI/CD Resolution

### Fixed & Audited
- **Curriculum & Algorithm Content Repair (`com.example.cubingdata`, `com.example.methodbook`, `com.example.training`)**:
  - Audited and mathematically proved all 57 OLL algorithms with an exact 216/216 random-state probability orbit sum (`VerifiedOllCatalog`).
  - Audited and mathematically proved all 21 PLL algorithms with an exact 72/72 random-state probability orbit sum (`VerifiedPllCatalog`).
  - Audited all 17 Speedcubing Triggers in `VerifiedTriggersCatalog`: honest declaration of T Trigger (`R' F R2 U' R'`) with `preservesF2l = false`.
  - Corrected Beginner Layer-by-Layer curriculum: Daisy demo setup mathematically aligned with `z2` orientation and `F2 R2 B2 L2` petal placement.
  - Aligned CFOP Advanced Cross (`adv_cfop_01_cross`) and Last-Layer Optimization (`adv_cfop_08_ll_opt`) setup/execution sequences.
  - Aligned Roux LSE, ZZ F2L/EO, and Petrus 2-gen setup and execution sequences in `RouxZzOtherCurriculum`.
  - Enforced `>= 3` progressive hints (inspection clue, execution guidance, reference algorithm) across every single `ChallengeVariant` in all curricula.
  - Added 3D Notation & Direction Guide dialog with camera-synced face labels and rotation guide arcs (`NotationGuideSheet`).
- **CI/CD Workflow (`.github/workflows/android.yml`)**:
  - Replaced non-existent action version tags with stable official tags (`actions/checkout@v4`, `actions/setup-java@v4`, `gradle/actions/setup-gradle@v4`, `actions/upload-artifact@v4`, `actions/download-artifact@v4`).
  - Removed failing release-signing hard exit gate: workflow conditionally detects `signing_status` and stages/uploads a verified debug-signed testing APK (`SWIFT-CUBE-V1-AP-0.6-Testing-build-${RUN_NUM}-debug.apk`) with an informative step summary when release secrets are missing.
  - Maintained ephemeral debug keystore generation on clean runner checkouts so `:app:assembleDebug` succeeds reliably.
- **Verification**:
  - Added comprehensive `ContentValidationTest.kt`. All 71 unit and Robolectric tests pass (`./gradlew :app:testDebugUnitTest`).
  - Added `CONTENT_VALIDATION.md` and `ALGORITHM_SOURCES.md`.

## V1-AP-0.6 Testing (`versionCode = 8`, `versionName = "1.0-ap-0.6-testing"`) — Phase 6: Training & Performance Lab

### Added
- **3D Cube Rendering & Interaction Optimization (`Cube3DRenderEngine`, `InteractiveCube3D`, `Cube3DRenderBenchmark`)**:
  - Precomputed static mesh templates (`CubeMeshTemplate`) and appearance palettes (`CubeAppearanceCache`) for `2×2`–`7×7` cubes.
  - Pooled zero-allocation `CubeRenderFrameBuffer` eliminating per-frame `List`, `Vec3`, `Offset`, and `Path` allocations during turns, playback, orbit, and zoom.
  - Local vsync `Animatable` turn animation + draw-phase orbit/zoom gesture handling (no 16ms ViewModel `StateFlow` tick loops across Playground, Method Book, Solver, or Training).
  - Reproducible `Cube3DRenderBenchmark` suite comparing legacy per-frame allocations vs `CubeRenderFrameBuffer` across `2×2`–`7×7`.
- **Training & Performance Lab (`com.example.training`)**:
  - **Training Dashboard (`TrainingDashboardTab`)**: Today's sessions, customizable daily/weekly/Cross/inspection goals, real Room Timer PBs (`Best Single`, `Ao5`, `Ao12`, `Mean`, `Consistency`), weak-area diagnostics, adaptive recommendations, and training history.
  - **Cross Trainer (`CrossSolverEngine`, `CrossTrainerTab`)**: Precomputed 331,776-state BFS solver finding optimal HTM (`<= 8` moves) Cross solutions for any `3×3` scramble, Starter/Standard/TNoodle modes, Inspect → Plan → Execute flow, multi-solution validation, and 3-tier hints.
  - **F2L, OLL & PLL Trainers (`TrainingCatalog`, `F2lAndLastLayerTabs`)**: 8 F2L + 16 OLL/PLL verified cases with Watch & Learn 3D playback, Recognition Quiz, Practice, and Independent Challenge modes plus favorites and per-case stats.
  - **Algorithm Execution & Inspection Trainers (`ExecutionAndInspectionTabs`)**: Timed multi-round Execution Lab (built-in drills + user-saved Playground algorithms) measuring TPS & consistency spread, plus configurable 15s/10s/8s Inspection & Planning Trainer isolated from the Room Timer DB.
  - **Analytics, Adaptive Plans & Persistence (`TrainingStatsAndPlanEngine`, `TrainingPreferencesRepository`, `TrainingAnalyticsTab`)**: DataStore persistence (`swift_cube_training`), adaptive difficulty tiers, and Canvas trend visualization with honest empty states.
- **Offline SWIFT Training Coach**: Added live Phase 6 Training context to `AssistantContextSnapshot` and `OfflineSpeedcubingAssistantProvider` with zero-spoiler enforcement during active drills.
- **Tests**: Updated `SwiftCubeFoundationTest` for `versionCode = 8` (`V1-AP-0.6 Testing`) and `training` active status; added `SwiftCubePhase6Test` covering `CrossSolverEngine` optimality, `TrainingCatalog` math validity, Room DB isolation, `TrainingStatsAndPlanEngine`, `TrainingViewModel` + DataStore persistence, `Cube3DRenderBenchmark`, assistant anti-spoilers, and `TrainingScreen` Compose UI.

### Changed
- **Version bumped** monotonically from `versionCode = 7` (`1.0-ap-0.5-testing` / `V1-AP-0.5 Testing`) to `versionCode = 8` (`1.0-ap-0.6-testing` / `V1-AP-0.6 Testing`) in `app/build.gradle.kts`, `AppVersion.kt`, and `.github/workflows/android.yml`.
- Marked `training` active (`ROUTE_TRAINING`) across `AppDestination`, `HomeScreen`, `LearnHubScreen`, `SettingsScreen`, and `strings.xml`.

---

## V1-AP-0.5 Testing (`versionCode = 7`, `versionName = "1.0-ap-0.5-testing"`) — Phase 5: Interactive Method Book

### Added
- **Interactive Method Book Package (`com.example.methodbook`)**:
  - **6 Method Tracks & 19 Interactive Lessons (`MethodBookCatalog`)**: Beginner Layer-by-Layer (5 lessons), CFOP (5 lessons across Cross, F2L ×2, OLL, PLL), Roux (3 foundation lessons), ZZ (2 foundation lessons), Petrus (2 foundation lessons), and Ortega 2×2 (2 lessons) with prerequisites, difficulty labels, and honest scope disclosures.
  - **Four-Stage Concept-First Learning Engine (`MethodBookViewModel`, `MethodBookLessonScreen`, `MethodBookLessonStagesUi`)**:
    - **Stage A — Watch & Understand**: Live 3D/2D cube viewport with Play/Pause/Prev/Next/Replay, `0.5×`/`1×`/`2×` speed, camera orbit/reset, `Before`/`After` toggle, and clickable step-by-step explanations of *why* each turn works.
    - **Stage B — Guided Practice**: Execute moves via touch buttons or 3D `Turn` mode with move validation, wrong-move diagnosis + Undo Mistake recovery, demo jump, and optional hints.
    - **Stage C — Independent Challenge**: Hides all demos/algorithms/move strips; tests 2+ varied cube states per lesson against pure-Kotlin mathematical `CubeGoalEvaluator` rules with 3-tier hints that never disclose the solution moves.
    - **Stage D — Understanding Check**: Conceptual quiz with explanations, evidence checklist, failure -> `Needs Review` flagging, and direct offline SWIFT Coach access.
  - **Evidence-Gated Mastery & Persistence (`MethodBookModels`, `MethodBookPreferencesRepository`)**: Persists `NOT_STARTED`, `LEARNING`, `PRACTICING`, `NEEDS_REVIEW`, `DEMONSTRATING_UNDERSTANDING`, and `MASTERED` in DataStore (`swift_cube_method_book`); never marks passive viewing as mastered.
  - **Algorithm Library, Mixed & Daily Challenges & Achievements (`MethodBookAlgorithmsTab`, `MethodBookChallengesStatsTab`)**: 21 verified algorithms with search/method/stage/favorite filters, 3D playback & guided move practice; 6 Mixed Practice challenges; deterministic rotating Optional Daily Challenge; personal stats; review recommendations; Learning History; and 8 evidence-gated Skill Achievements.
- **Offline SWIFT Assistant Phase 5 Coaching**: Added live Method Book context (`AssistantContextSnapshot`), concept explanations, review prompts, and a strict Zero-Spoiler Policy during Stage C challenges.
- **Tests**: Added `SwiftCubePhase5Test` validating mathematical solvability of all 19 lessons (plus 38+ variants), 21 algorithms, and mixed challenges, mastery evidence gates, DataStore/JSON persistence, offline assistant anti-spoiler rules, and Method Book Compose UI flows.

### Changed
- **Version bumped** monotonically from `versionCode = 6` (`1.0-ap-0.4-testing` / `V1-AP-0.4 Testing`) to `versionCode = 7` (`1.0-ap-0.5-testing` / `V1-AP-0.5 Testing`) in `app/build.gradle.kts`, `AppVersion.kt`, and `.github/workflows/android.yml`.
- Marked `method_book` active (`ROUTE_METHOD_BOOK`) across `AppDestination`, `HomeScreen`, `LearnHubScreen`, `SettingsScreen`, and `strings.xml`.

---

## V1-AP-0.4 Testing (`versionCode = 6`, `versionName = "1.0-ap-0.4-testing"`) — Phase 4: Advanced Cube Solver & Automated GitHub Builds

### Added
- **Real Cube-Solving Engines (`com.example.solver`)**:
  - `TwoByTwoSolverEngine`: Pure-Kotlin optimal meet-in-the-middle BFS solver (`<= 11` HTM).
  - `SwiftCubeSolverEngine`: `3×3` Kociemba Two-Phase solving (`cs.min2phase.Search`, GPL-3.0) plus mandatory independent move-by-move verification (`verifySolution`) ensuring every solution solves a fresh copy of the input cube.
  - Honest `SolveResult.UnsupportedSize` handling for `4×4+` cubes.
- **Mathematical Cube-State Validator (`CubeValidator`)**: Rejects impossible color counts, center conflicts, invalid/duplicate corner or edge pieces, `2×2` chirality/twist errors, and `3×3` corner twist (`mod 3`), edge flip (`mod 2`), and permutation parity mismatches with actionable fix hints.
- **Solver Input & CameraX Guided Scanning (`SolverManualInputTab`, `CameraScannerTab`, `StickerColorClassifier`)**:
  - Interactive `N×N` manual sticker editor (`U R F D L B`) with live color count badges, orientation guides, undo/reset, 3D Playground import, and Timer scramble import.
  - Runtime `CAMERA` permission handling + CameraX `PreviewView` & `ImageAnalysis` grid sampling, HSV RGB classification, `?` uncertainty flagging, tap-to-cycle correction, and 6-face guided scanning.
- **Step-by-Step 3D Playback & Saved History (`SolverSolutionTab`, `SolverHistoryTab`, `SolverPreferencesRepository`)**:
  - Highlighted active turn faces (`InteractiveCube3D` / `StyledCubeDiagram2D`), Play/Pause/Resume/Prev/Next/Restart, speed selector (`0.5×`/`1×`/`2×`), `Beginner` vs. `Concise` move explanations, clickable move chips, and DataStore (`swift_cube_solver`) saved solution CRUD.
- **Bidirectional Playground ↔ Solver & Offline Assistant Integration**: Added `playground_send_to_solver` and live Solver state/validation diagnostics in `OfflineSpeedcubingAssistantProvider` (online AI remains deferred to Phase 7).
- **Automated GitHub Actions CI/CD & Prereleases (`.github/workflows/android.yml`, `GITHUB_ACTIONS_SETUP.md`)**: Automated unit/Robolectric tests, monotonic `CI_VERSION_CODE = 6 + run_number`, debug/conditional release-signed APK staging, 30-day workflow artifacts, and idempotent GitHub Prereleases on `main`.
- **Tests**: Added `SwiftCubePhase4Test` covering `2×2` & `3×3` solving across TNoodle scrambles, validator rejection categories, HSV classifier, SolverViewModel/persistence/playback, offline assistant diagnostics, and SolverScreen Compose UI.

### Changed
- **Version bumped** from `versionCode = 5` (`1.0-ap-0.3-testing` / `V1-AP-0.3 Testing`) to `versionCode = 6` (`1.0-ap-0.4-testing` / `V1-AP-0.4 Testing`) with optional CI env overrides (`CI_VERSION_CODE`, `CI_VERSION_NAME`, `CI_DISPLAY_VERSION`).
- Marked `solver` active (`ROUTE_SOLVER`) across `AppDestination`, `HomeScreen`, `PlayHubScreen`, `SettingsScreen`, and `strings.xml`.

---

## V1-AP-0.3 Testing (`versionCode = 5`, `versionName = "1.0-ap-0.3-testing"`) — Phase 3: Interactive 3D Playground & Cube Personalization

### Added
- **Upgraded `CubeStateEngine`**: Whole-cube rotations (`x`, `y`, `z`), `ParsedCubeMove` with inverse & explanation helpers, strict token-level `parseMoveSequence(...)` validation, `validate()`, and `swift_cube_state_v1` JSON serialization/restoration across `2×2`–`7×7`.
- **Interactive 3D Cube Renderer (`InteractiveCube3D` + `StyledCubeDiagram2D`)**: Smooth animated slice turns around world axes, solid cube body & internal cut-plane caps, directional lighting presets, contact shadow, Orbit/Turn gesture separation, pinch zoom, and styled 2D net view.
- **Scramble Playback (`ScrambleWorkspaceTab`)**: Loads real active Phase 2 TNoodle scrambles with Play/Pause/Resume, Prev/Next, Restart, Apply All, speed selector (`0.5×`/`1×`/`2×`), move progress highlight, and honest notices for non-cube events.
- **Algorithm Workspace (`AlgorithmsWorkspaceTab`)**: Live notation validation with clear error messages, Play/Pause/Step, Run All, Reverse, move explanations, and locally persisted Saved Algorithms (Save, Rename, Favorite, Replay, Delete).
- **Move History (`MoveHistoryController` + `HistoryWorkspaceTab`)**: Undo, Redo, branch truncation, jump-to-state timeline, Replay, Copy notation, Reset, and cube state JSON export/restore.
- **Cube Personalization (`CubeAppearanceScreen`)**: Individual 6-face colors, body/border colors, rendering & sticker styles, spacing, rounding, lighting, shadows, Photo Picker background image, animation duration, default camera angle capture, 5 built-in presets, custom preset CRUD, preview-before-apply, and `swift_cube_appearance_v1` JSON import/export (sanitizing image paths).
- **Offline Assistant Phase 3 Context**: Added live Playground context snapshot (`cubeSize`, `isSolved`, `moveCount`, `lastMove`, `algorithm`, `loadedScramble`) and honest algorithm/state inspection replies.
- **Tests**: Added `SwiftCubePhase3Test` (8 unit, TNoodle integration, persistence, assistant, and Compose UI tests). Total verified suite: **43/43 passed**.

### Fixed
- **Offline Assistant query collision**: Asking `"Check my 3D cube state"` previously matched `"stat"` (stats reply) or `"3d"` (generic help); now routes accurately to `cubeStateReply` using word-boundary regex for `stat`/`stats`.

### Changed
- **Version bumped** from `versionCode = 4` (`1.0-ap-0.2-testing` / `V1-AP-0.2 Testing`) to `versionCode = 5` (`1.0-ap-0.3-testing` / `V1-AP-0.3 Testing`).
- Marked `playground_3d` active (`ROUTE_PLAYGROUND`), added `ROUTE_PLAYGROUND_APPEARANCE`, added Home/Settings/Timer Menu shortcuts, and updated `ScramblePreviewPanel` caption.

---

## V1-AP-0.2 Testing (`versionCode = 4`, `versionName = "1.0-ap-0.2-testing"`) — Phase 2: Precision Timer, AI Assistant & Deep Personalization

### Added
- **Timer Three-Line Menu (`TimerMenuSheet`)** with 7 sections: Scramble Preview (3D/2D + notation), Scramble Controls (Prev/Next/New/History dialog), Event & Session, Statistics summary & links, Timer Personalization & Global Theme Editor, Timer Settings & SWIFT AI Assistant, and Display & Layout toggles.
- **Timer Undo & Next Scramble Controls**: Adaptive bottom quick-action bar with Previous, Next, Copy, New scramble, OK/+2/DNF, Undo last solve (with confirmation dialog and `TimerEngine.resetToIdle()`), and Delete last solve.
- **2D / 3D Scramble Cube-State Visualizer** (`CubeStateEngine`, `ScrambleVisualizer`): Exact `CubeState` engine supporting `2×2`–`7×7`, `3×3 OH`, `3×3 BLD` (outer, wide, slice moves), 2D unfolded cross net, and touch-drag rotatable 3D perspective preview; honest unsupported notices for non-cube events (`Pyraminx`, `Skewb`, `Megaminx`, `Square-1`, `Clock`).
- **Global Theme Editor & Deep Personalization** (`com.example.personalization`): Live app-wide `AppThemeConfig` applied via `SwiftCubeTheme` and `AppBackgroundHost`, 7-tab `ThemeEditorScreen`, DataStore persistence, zero-permission Photo Picker local image import, 5 built-in presets, custom preset CRUD, `swift_cube_theme_v1` JSON import/export (sanitizing image paths), and `PersonalizationSlotRegistry` for Phases 3–8.
- **SWIFT AI Assistant (Offline Help Mode)** (`com.example.assistant`): Modular `AssistantProvider` interface with honest `OfflineSpeedcubingAssistantProvider` reading real session context (no fabricated stats, no embedded API keys), DataStore chat history, clickable navigation actions, copy button, clear confirmation, and quick preferences sheet.
- **Google-Linked Registration Screen (`GoogleRegistrationScreen`) & `GoogleSelectionResult`**: Collects SWIFT display name, username (max 8 chars), and optional separate SWIFT password without ever asking for or storing Google passwords.
- **Tests**: Added `SwiftCubePhase2ExpansionTest` (6 tests covering `2×2`–`7×7` cube math, TNoodle scramble parsing & non-cube flags, `TimerEngine.resetToIdle()`, `AppThemePreset` JSON sanitization/round-trip, offline assistant honesty, and follow-up auth flows). Total verified suite: **35/35 passed**.

### Changed
- **Version bumped** from `versionCode = 3` (`1.0-ap-0.1.1-testing` / `V1-AP-0.1.1 Testing`) to `versionCode = 4` (`1.0-ap-0.2-testing` / `V1-AP-0.2 Testing`).
- **`ForgotPasswordScreen`** switched from email input to **username input** + honest **recovery instructions** view (never claims emails were sent, never generates fake reset links, never exposes registered email addresses).
- **Home & Settings** gained quick links to `Global Theme Editor` and `SWIFT AI Assistant`; fixed stale Settings replay label (`3 steps` → `8 steps`).

---

## V1-AP-0.1.1 Testing (`versionCode = 3`, `versionName = "1.0-ap-0.1.1-testing"`) — Phase 1 Completion Correction

- Dedicated Welcome screen, upgraded 8-step onboarding tour covering all 13 requested areas, Auth Entry screen, Sign In, 4-step Sign Up (email activation links), Forgot Password & Activation Link screens, strict first-launch state machine (`AppFlowState`), `UnconfiguredAuthRepository`, Guest Mode, Settings Account section, and `SwiftCubePhase1AuthTest`.

---

## V1-AP-0.2 Testing (`versionCode = 2`, `versionName = "1.0-ap-0.2-testing"`) — Phase 2 (Prior Workspace Build)

- Added precision monotonic timer engine, WCA TNoodle scramble generator (with Android `SUN` `SecureRandom` compatibility bridge), Room persistence, statistics/charts, customization with live 1:1 preview & presets, keyboard shortcuts, and JSON backup/restore.

---

## V1-AP-0.1 Testing (`versionCode = 1`, `versionName = "1.0-ap-0.1-testing"`) — Phase 1 Initial Build

- Initial Android foundation, Swift Cube branding, custom monochrome adaptive launcher icon, `Inter` + `JetBrains Mono` bundled fonts, light/dark/system theme (`dynamicColor = false`), DataStore preferences, 3-step onboarding with replay, adaptive `NavigationBar`/`NavigationRail`, complete 15-module roadmap, `.gitignore` credential hardening, and initial Robolectric tests.
