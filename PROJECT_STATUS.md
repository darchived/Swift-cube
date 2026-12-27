# SWIFT CUBE — Project Status

**Current version:** `SWIFT CUBE v1.0.4-beta` (Front-Cam Auto Track, Community & Roles, Editable HUD/Bars)  
**Gradle values:** `versionCode = 17` · `versionName = "1.0.4-beta"` (`displayVersion = "v1.0.4-beta"`)  
**Publisher:** ST3RLIGHT · **Team:** STARDEVS  
**Package ID (`applicationId`):** `com.stardevs.swiftcube` (Kotlin `namespace` remains `com.example`)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)  
**Current phase:** `v1.0.4-beta` — Front-Cam/Webcam Auto Track HUD, Community + Profile Roles, Editable HUD & Bars Engine — **Debug & Diagnostic APKs + Automated Tests Passed** (`164/164 tests passed, 0 fail, 0 err, 0 skip`; physical front camera/USB webcam hardware, remote GitHub push/CI trigger, and production release keystore signing remain unavailable inside this cloud container).

## v1.0.4-beta — Front-Cam Auto Track, Community & Roles, Editable HUD/Bars (`versionCode = 17`)

- **Front-Camera Auto Track + External Webcam + Landscape Lock (`CameraTimerScreen.kt`, `CameraTimerViewModel.kt`)**: Defaulted to `AutoTrackCameraLens.FRONT` with horizontal mirror compensation, selectable `BACK` & `EXTERNAL` USB webcam, `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` lock, `35–45 cm` guidance, `WALLPAPER_BACKDROP` default, distraction-free `RUNNING` mode, and clean Result HUD. Fixed unconditional `.clickable` semantics merging on non-`RUNNING` phases and added a synchronous `saveInFlight` guard to prevent duplicate auto-save / manual-save races.
- **Community, Profile Flex & Display Roles (Learn/Method Book Removed from Active UI/Nav)**: Removed `ROUTE_LEARN` and `ROUTE_METHOD_BOOK` from active navigation, Home, Settings, onboarding, tour (now `Dashboard / Timer / Play / Community / Settings`), and assistant actions (14 active modules). Added Firestore-backed + local DataStore fallback **Community**, **Profile & Roles** (`DisplayRole` chips + custom tag, live Room PBs, recent solves), **Leaderboards**, and **Feed** with zero fabricated cubers/posts.
- **Editable HUD & Bars Engine**: Connected `HudBarShape` (`TILE`, `ROUNDED`, `BUBBLE`), `HudBarFillStyle` (`TRANSPARENT`, `GLASS`, `FILLED`), `hudFillOpacity`, and `secondaryColorHex` into `Theme.kt`, `HairlinePanel`, `NavigationRail`/`NavigationBar`, 11 theme presets, `PersonalizationCenterSections.kt`, and `ThemeEditorScreen.kt`.
- **Verification & Staged APKs (`public/build-outputs/`)**:
  - `164/164` unit & Robolectric tests passed (`0` failures, `0` errors, `0` skipped); `compile_applet` succeeded.
  - `public/build-outputs/SWIFT-CUBE-v1.0.4-beta-debug.apk` (`com.stardevs.swiftcube`, `versionCode=17`, `versionName=1.0.4-beta`, `34M`, SHA-256 `f3a1f6797da208ac50c7502ecf3e893445023f009a7dc824a2b99c4e29f36a89`, V2 debug-signed).
  - `public/build-outputs/SWIFT-CUBE-v1.0.4-beta-diagnostic.apk` (`com.stardevs.swiftcube.diagnostic`, `versionCode=17`, `versionName=1.0.4-beta-diag`, `34M`, SHA-256 `c12739521aba4d41c5aad5e8c1d23450037e8ce304824ccaaa4e9fc5c121444b`, V2 debug-signed).
  - Checksums written to `public/build-outputs/SHA256SUMS.txt`.

## v1.0.3 — Auto Track HUD Alignment, CI Fixes & Staged APKs (`versionCode = 16`)

- **MP4-Matched Landscape Auto Track HUD (`CameraTimerScreen.kt`)**:
  - Updated `LandscapeAutoTrackHud` to match the uncluttered floating landscape HUD from the reference MP4s: subtle full-bleed wallpaper/camera vignette (`0.14f`–`0.18f`), transparent gradient `AutoTrackTopActionBar` with crimson status pill + white monospace scramble, unobstructed left floating 3D cube, right-center `OK / +2 / DNF / HIDE` pills directly above large white tabular `tnum` timer digits (`72sp–128sp`), and a compact floating bottom pill dock (`LandscapeHudBottomDock`) keeping all setup/scramble-check/inspection/solve actions off the central timer arena.
- **CI & Gradle Configuration Cache Stabilization (`app/build.gradle.kts`, `Cube3DRenderBenchmark.kt`, `SwiftCubePhase6Test.kt`)**:
  - Removed the `doFirst` Gradle script closure on `processDebugGoogleServices` (replaced with `MissingGoogleServicesStrategy.ERROR` while keeping `processDiagnosticGoogleServices` disabled) so `:app:testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleDiagnostic` pass with Gradle Configuration Cache enabled.
  - Eliminated GC-spillover flakes in `Cube3DRenderBenchmark` (measuring zero-allocation `CubeRenderFrameBuffer` before legacy allocations + larger small-workload frame counts + 5-run noise filtering in `SwiftCubePhase6Test`), achieving `7.35x` overall speedup (`0` failures across `24 suites, 158 tests`).
- **Staged APKs (`public/build-outputs/`)**:
  - `public/build-outputs/SWIFT-CUBE-v1.0.3-debug.apk` (`com.stardevs.swiftcube`, `versionCode=16`, `versionName=1.0.3`, SHA-256 `6fd9680a08a3cb5c7e93ec9189bf8b4efa27a14466178ad5e39d7cc9f05c807d`, V2 debug-signed).
  - `public/build-outputs/SWIFT-CUBE-v1.0.3-diagnostic.apk` (`com.stardevs.swiftcube.diagnostic`, `versionCode=16`, `versionName=1.0.3-diag`, SHA-256 `aa41300f7a0ca6b602282358b0ed1ad191f235638934f543425743efa3540d5b`, V2 debug-signed).
  - Checksums written to `public/build-outputs/SHA256SUMS.txt`.

## Phase 10 — Complete Recovery, Auth Repair, Auto Track Rebuild & Learn Book Replacement (`versionCode = 15`)

- **Firebase Auth, Google Sign-In & 6-State Backend Status (`AuthEntryScreen.kt`, `SignInScreen.kt`, `SignUpScreen.kt`, `BackendStatus.kt`, `AppContainer.kt`)**:
  - Wired real Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) + Firebase Auth directly into `AuthEntryScreen`, `SignInScreen`, and `SignUpScreen` (`Continue with Google`), decoupled `FirebaseAuth` startup initialization from Firestore availability, removed unprovisioned email/password & expiring activation-link promises, and preserved Guest Mode + Guest-to-Cloud migration.
  - Replaced 4-state backend reporting with explicit 6-state `BackendStatus` (`CONNECTED`, `CONNECTING`, `OFFLINE`, `CONFIGURATION_MISSING`, `AUTHENTICATION_REQUIRED`, `AUTHENTICATION_FAILED`) surfaced consistently across Settings and Auth diagnostics.
- **Top-Level Auto Track Settings & Landscape HUD (`SettingsScreen.kt`, `AutoTrackSettingsScreen.kt`, `CameraTimerScreen.kt`, `CameraTimerHudComponents.kt`)**:
  - Added dedicated top-level Auto Track section in `SettingsScreen` + `AutoTrackSettingsScreen` and rebuilt the `CameraTimerScreen` landscape/portrait HUD with `AppBackgroundHost` wallpaper or live camera frames, top scramble strip + status badge, floating 3D cube, large tabular `tnum` timer digits + `OK / +2 / DNF / HIDE` penalty/visibility pills, corner 2D `ScrambleDiagram2D` net, and toggleable uncluttered CameraX preview drawer.
- **Upgraded Optical Tracking & WCA Workflow (`CubeFrameAnalyzer.kt`, `PhysicalCubeMoveRecognizer.kt`, `CameraTimerViewModel.kt`)**:
  - Added specular glare outlier rejection and adaptive neutral white-balance calibration in `CubeFrameAnalyzer`, 1-corner glare tolerance and improved turn disambiguation in `PhysicalCubeMoveRecognizer`, active solve penalty toggle + calibration status in `CameraTimerViewModel`, and full `SCRAMBLE_CHECK -> INSPECTION (8s TTS) -> AUTO-START -> LIVE TRACKING -> AUTO-STOP -> Room/DataStore sync + fresh scramble` flow.
- **Learn Book Stage A Rebuild & Vivid 3D Yellow (`CubeAppearance.kt`, `Cube3DRenderEngine.kt`, `LessonInteractiveStageA.kt`, `MethodBookLessonScreen.kt`, `MethodBookViewModel.kt`, `BeginnerCurriculum.kt`, `CfopCurriculum.kt`)**:
  - Restored vivid lemon-yellow 3D stickers (`CubeColor.YELLOW = 0xFFFFF000L`, updated `BuiltInCubePresets`, `CubeAppearanceCache.litColorPacked` maintaining `>= 0.90f` luminance on shaded oblique faces).
  - Replaced static Stage A walls of text with interactive Concept Spotter checks (`LessonTeachingGuide.buildUnderstandCard(...).spotterCheck`), live interactive `OBSERVE` Sandbox with real-time `CubeGoalEvaluator` checklist & 3D Turn support, and rewritten beginner-friendly `BeginnerCurriculum` & `CfopCurriculum` guidance.
- **Verification**:
  - `JUNIT SUMMARY: 24 suites, 158 tests, 0 fail, 0 err, 0 skip` (`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDiagnostic --no-configuration-cache --console=plain` -> `BUILD SUCCESSFUL`).
  - Added/updated Phase 10 test suites: `BackendStatusTest.kt`, `SwiftCubePhase1AuthTest.kt`, `Phase10AuthAndStatusTest.kt`, `Phase10AutoTrackTest.kt`, `Phase10LearnBookAuditTest.kt`, `Phase10TimerDataBackupTest.kt`.
  - Prohibited patterns (`signInAnonymously`, `signInWithEmailAndPassword`, `READ_EXTERNAL_STORAGE`, `READ_MEDIA_`) in `app/src/main/`: `0 matches`.
  - Debug APK (`com.stardevs.swiftcube`, `versionCode=15`, `versionName=1.0.2`): SHA-256 `c3eaaeacf85b162695db6e5727adc77348167c76043f40409f3d26d8e6ae5535` (verified via `apksigner` `CN=Android Debug`, SHA-1 `0fa32a950ca6056c2fa6040f6fb56933f77babba`).
  - Diagnostic APK (`com.stardevs.swiftcube.diagnostic`, `versionCode=15`, `versionName=1.0.2-diag`): SHA-256 `11eb1be33c2c0c3efe59d209df463f1ed008dbd6176a437d5f01c810e0cf4029` (verified via `apksigner` `CN=Android Debug`).
  - **BLOCKED**: Production upload keystore release signing (`RELEASE_KEYSTORE_BASE64`), remote `git push` / GitHub Actions workflow execution, and physical-device/ADB/CameraX/TTS/Credential Manager runtime verification.

## v1.0.2 — Critical Recovery, AR Timer & Backend Diagnostics (`versionCode = 15`)

- **Startup & DataStore IOException Recovery**:
  - Hardened all remaining feature DataStore repositories (`TimerPreferencesRepository`, `CameraSolveRepository`, `TrainingPreferencesRepository`, `SolverPreferencesRepository`, `AssistantRepository`, `MethodBookPreferencesRepository`, `ExternalTimerRepository`, `PlaygroundPreferencesRepository`) with safe `.catch { IOException -> emptyPreferences() }` handlers and JSON recovery, plus corrupted-DataStore tests in `StartupStabilityTest.kt`.
- **Complete AR Timer Workflow (`TimerSettingsScreen`, `TimerScreen`, `CameraTimerViewModel`, `CameraTimerScreen`)**:
  - Exposed **"AR Timer"** switch (`ar_timer_switch`), **"8s Inspection Voice Alert"** (`ar_timer_voice_switch`), **"Verify Scramble Before Inspection"** (`ar_timer_scramble_verify_switch`), camera permission + App Settings + Open AR Timer shortcuts in `TimerSettingsScreen.kt` (persisted via `TimerBehaviorSettings` DataStore JSON).
  - Gated the AR camera button on `TimerScreen` & `TimerMenuSheet` behind `arTimerEnabled`.
  - Implemented full AR state machine: optional `SCRAMBLE_CHECK` (front-face 9/9 color match + Confirm Scrambled) -> optional `INSPECTION` countdown (`15s` WCA, `+2`/`DNF` overtime rules, one-time `"8 seconds left"` spoken cue via Android `TextToSpeech` + `VoiceAlertSequence`, false-positive suppression for hand motion/holding/shake/occlusion/lighting jumps) -> auto-start on first confirmed physical turn -> auto-stop on solved -> Room & DataStore solve/delete sync -> fresh WCA scramble generation.
  - Added honest **"AR Timer"** / **"3×3 Front-Face Optical · Local · No video saved"** disclosure, App Settings intent, and Retry Camera action.
- **Explicit 4-State Backend Diagnostics (`BackendStatus.kt`, `AppContainer.kt`, `AppViewModel.kt`, `SettingsScreen.kt`, `AuthSharedComponents.kt`)**:
  - Replaced ambiguous `"Not connected yet"` / `"BACKEND NOT CONNECTED"` messages with accurate `BackendStatus`: `CONNECTED` (`Connected`), `OFFLINE` (`Offline` / `BACKEND OFFLINE`), `NOT_CONFIGURED` (`Not configured` / `FIREBASE NOT CONFIGURED`, honest `.diagnostic` disclosure), and `AUTH_UNAVAILABLE` (`Authentication unavailable` / `AUTHENTICATION UNAVAILABLE`).
- **CI Workflow v1.0.2 Repair (`.github/workflows/android.yml`)**:
  - Eliminated stale `v1.0.1-beta` references in APK/AAB filenames, release tags, titles, and notes (`v1.0.2`, `versionCode >= 15`), added `apksigner verify --print-certs` for debug & diagnostic APKs, debug keystore SHA-1 mismatch warning vs `app/google-services.json`, and `RELEASE_READINESS_v1.0.2.txt`.
- **Verification**:
  - `JUNIT SUMMARY: 20 suites, 145 tests, 0 fail, 0 err, 0 skip` (includes `ArTimerFeatureTest.kt` [6 tests], `BackendStatusTest.kt` [3 tests], `StartupStabilityTest.kt` [9 tests], and `PersonalizationV102Test.kt` [16 tests]).
  - Prohibited patterns (`signInAnonymously`, broad storage permissions, stale `"Not connected yet"` / `"BACKEND NOT CONNECTED"` UI strings): `0`. Workflow `v1.0.1` occurrences: `0`.
  - Debug APK (`com.stardevs.swiftcube`, `versionCode=15`, `versionName=1.0.2`): `35,505,596 bytes`, SHA-256 `2e47211a14e54c7989783856830f44a91dd275dd123b13f286cd806648eab120` (V2 verified `CN=Android Debug`, SHA-1 `0fa32a950ca6056c2fa6040f6fb56933f77babba`, matching `app/google-services.json`).
  - Diagnostic APK (`com.stardevs.swiftcube.diagnostic`, `versionCode=15`, `versionName=1.0.2-diag`): `35,387,290 bytes`, SHA-256 `e730e2d3067d981a9333590f846bab4edf12b395b85e4b1f0e3df0ce30d18c5b` (V2 verified `CN=Android Debug`).
  - Debug AAB: `30,453,430 bytes`, SHA-256 `9987249dae850c99736da7e1e20fb60122d5fd04b97fe9e8f1dd0ef527b25f95`.
  - **BLOCKED**: Release APK/AAB signing (no production upload keystore secrets in container), remote `git push` / GitHub Actions execution (`NO_GIT`), and physical-device/ADB/CameraX/TTS speaker testing.

## v1.0.2 — Personalization Engine (`versionCode = 15`)

- **Personalization Center & Live Draft Preview**:
  - Extended `AppThemeConfig`, `PersonalizationModels.kt`, `AppThemePreferencesRepository.kt`, and `ThemeViewModel.kt` with `previewConfig`/`effectiveConfig` live draft preview (`updatePreview`, `applyPreview`, `cancelPreview`, `BackHandler` unsaved-change prompt), DataStore `IOException` recovery, JSON migration + clamping, and unused-only wallpaper cleanup (`deleteBackgroundImageIfUnused`).
  - Replaced the legacy Theme Editor with the 9-tab Personalization Center (`Appearance`, `Wallpapers`, `Auto Track`, `Timer`, `Surfaces`, `Type`, `Layout`, `Assistant`, `Themes`) via `PersonalizationCenterSections.kt` and `ThemeEditorScreen.kt`.
- **Accents, Curated Wallpapers & Zero-Permission Photo Picker**:
  - Added 8 WCAG contrast-checked accent presets (`SWIFT White`, `Blue`, `Purple`, `Green`, `Red`, `Orange`, `Gold`, `Custom` hex input) in `Theme.kt` that style UI controls without altering Rubik's Cube sticker colors.
  - Added 10 locally rendered monochrome/dark wallpapers (`BuiltInWallpaperLayer` in `AppBackgroundHost.kt`), zero-permission Photo Picker import (`ActivityResultContracts.PickVisualMedia`), downscaling + private internal storage, brightness/opacity/Android 12+ blur controls, and automatic recovery (`recoverMissingWallpaper`) to `Pure Black` if a local file is missing.
- **Auto Track & Timer Appearance**:
  - Connected `CameraTimerScreen.kt` to live `effectiveConfig`: 3D tracked cube scale (`0.65×–1.45×`), X/Y offset, rendering styles (`Standard`, `Clean Outline`, `Subtle Edge`), lighting/shadow sliders, environment modes (`Live Camera`, `Darkened View`, `Wallpaper Frame` keeping CameraX `ImageAnalysis` active), optional telemetry toggle, compact 2D `ScrambleDiagram2D` net synced to authoritative `CubeState`, and wide/landscape multi-column layout.
  - Connected `TimerDisplayCanvas.kt` and `CameraTimerScreen.kt` to timer size, precision, and `Standard` / `Minimal` layout without altering `TimerEngine` timing math.


## Startup Stability Recovery & Side-by-Side Diagnostic Build

- **Optional Firebase & Local-Only Fallback**:
  - `AppCheckInitializer.kt` returns `AppCheckInitResult`, checks `FirebaseApp.getApps(context)` / `FirebaseApp.initializeApp(context)` null-safety before `getInstance()`, and catches `Throwable` without bypassing App Check when configured.
  - `AppContainer.kt` exposes nullable `cloudRepository: SwiftCubeCloudRepository?` + `backendAvailabilityReason: String?` and falls back to `UnconfiguredAuthRepository(reason)` + `OfflineSpeedcubingAssistantProvider()` when Firebase is missing or fails to initialize.
  - `GuestDataMigrationManager.kt` accepts nullable `cloudRepository` and fails honestly without modifying local Room data when offline/unconfigured.
  - `SwiftCubeApplication.kt`, `PreferencesRepository.kt`, `AppViewModel.kt`, and `MainActivity.kt` guard JCA provider init, DataStore `IOException` reads, auth/connectivity startup reads, and container lookup (with safe `StartupRecoveryScreen` fallback).
- **Side-by-Side Diagnostic Build & Stable CI Debug Signing**:
  - Added `diagnostic` buildType in `app/build.gradle.kts` (`applicationIdSuffix = ".diagnostic"`, `versionNameSuffix = "-diag"`, `signingConfig = signingConfigs.getByName("debugConfig")`, `matchingFallbacks += listOf("debug")`), distinct launcher label in `app/src/diagnostic/res/values/strings.xml` (`Swift Cube Diag`), and scoped `processDiagnosticGoogleServices` skip (leaving `debug` and `release` untouched).
  - Updated `.github/workflows/android.yml` to replace ephemeral `debug.keystore` generation+deletion with persistent `actions/cache@v4` (`.ci-keystore/debug.keystore`) plus optional `DEBUG_KEYSTORE_BASE64` secret, and to build/verify/stage both `debug` (`com.stardevs.swiftcube`) and `diagnostic` (`com.stardevs.swiftcube.diagnostic`) APKs with `SHA256SUMS.txt`.
- **Verification**:
  - `JUNIT SUMMARY: 17 suites, 119 tests, 0 fail, 0 err, 0 skip` (includes 8 new Robolectric tests in `StartupStabilityTest.kt`).
  - `compile_applet`: Build succeeded. Prohibited patterns: `0 matches` in `app/src/main/java/com/example/`.
  - Debug APK (`com.stardevs.swiftcube`, `versionCode=14`, `versionName=1.0.1-beta`): `34,934,519 bytes`, SHA-256 `c5fdd1c9acb3d5d6093c042429e97a0efc7c456f6032337f6aa1ea06b7338ae0` (debug-signed V2).
  - Diagnostic APK (`com.stardevs.swiftcube.diagnostic`, `versionCode=14`, `versionName=1.0.1-beta-diag`): `34,758,722 bytes`, SHA-256 `18e67a3e3af2b870d577528c206b7f9e90c25cd913b818bbf1c53e9434ddbce0` (debug-signed V2).
  - Debug AAB: `30,317,799 bytes`, SHA-256 `3847e5f7ced49e407e08021c946e73618553040a4d354ccb5184b7dd7abeb6d1`.
  - Signing cert (`CN=Android Debug, O=Android, C=US` — **NOT production**): SHA-1 `0F:A3:2A:95:0C:A6:05:6C:2F:A6:04:0F:6F:B5:69:33:F7:7B:AB:BA`, SHA-256 `E4:3E:7E:1E:29:40:B1:36:AB:D2:E6:18:5C:0D:7B:2D:4F:4F:93:AA:4A:0D:EF:E8:68:02:82:14:44:A2:7E:EB`.
  - **BLOCKED**: No `.git` / GitHub remote access in this container (cannot inspect/merge `darchived/Swift-cube` PR #2 or trigger remote CI), no production upload keystore, and no emulator/ADB/physical device for install or launch verification.

## Phase 9 — `v1.0.1 beta` (`versionCode = 14`)

- **Cube Color & Piece Highlighting Fixes**:
  - Updated `CubeColor.YELLOW` from amber-orange (`0xFFF9A825`) to true bright yellow (`0xFFFFE600`) and updated built-in colored presets (`0xFFFFEA00`, `0xFFE8D000`) and swatch list in `PlaygroundModels.kt`.
  - Updated `CubeFocusMask` (`ORTEGA_FIRST_FACE`) to dynamically target the dominant bottom-face color instead of hardcoding `CubeColor.WHITE`.
- **Unified 5-Section Tour (Replaced Old 8-Step & 6-Step Tours)**:
  - Replaced `OnboardingScreen.kt` and aligned `HomeGuidedTour.kt` to cover **exact 5 sections**: `Dashboard`, `Timer`, `Play`, `Learn`, `Settings`.
  - Removed all stale `"Upcoming · Phase"`, `"Planned — not implemented"`, and `"Firebase backend not connected yet"` strings from tour, `HubScreens.kt`, `TimerMenuSheet.kt`, and `OfflineSpeedcubingAssistantProvider.kt`.
- **Timer Defaults & Optional Two-Finger Touch Activation**:
  - Defaulted scramble preview mode to **`2D`** across `TimerSettings.kt` (`scramblePreviewMode = "2d"` + `fromJson` fallback) and `ScrambleVisualizer.kt` (`fromKey` fallback `TWO_D`).
  - Added pure testable `TwoFingerTouchTracker.kt`, `TouchActivationMode` (`ONE_FINGER` default, `TWO_FINGER` optional) in `TimerSettings.kt` with JSON round-trip persistence, wired into `TimerDisplayCanvas.kt` / `TimerScreen.kt`, and exposed in `TimerSettingsScreen.kt` without duplicating existing toggles.
- **Method Book UI Cleanup, Larger Centered 3D Cube & Ludo Sequential Voice Coach**:
  - Enlarged centered 3D cube viewport in `MethodBookLessonScreen.kt` (`0.45f`, `250.dp..380.dp` in portrait; wider left column on landscape/tablets).
  - Removed numbered `STAGE X OF 6` headers and removed the `"Continue to Guided Practice (Stage 4)"` button; cleaned stage tab strip labels.
  - Hardened `LessonTeachingGuide.effectiveProgressiveHints` to avoid raw `"Reference sequence:"` spoiler dumps in Hint 3.
  - Added `com.example.ludo.LudoGuidanceManager` (`TextToSpeech` + `UtteranceProgressListener` single-message FIFO sequential queue with dedup, mute, replay, skip, dismiss, and dispose teardown) and compact monochrome `LudoGuidanceBar.kt` wired below the cube viewport.
- **Version Note**: Prompt header specifies `v1.0.1 beta` while body mentions `v1.0.0`; bumped monotonically to `versionCode = 14`, `versionName = "1.0.1-beta"`, `displayVersion = "v1.0.1 beta"` (`app/build.gradle.kts`, `AppVersion.kt`, `.github/workflows/android.yml`, `metadata.json`).
- **Verification**:
  - Phase 9 baseline: `16 suites, 111 tests, 0 fail, 0 err, 0 skip`; superseded by Recovery build above (`17 suites, 119 tests`).
  - Prohibited patterns & stale tour/Method Book strings: `0 matches` in `app/src/main/`.
  - **BLOCKED**: Production upload keystore signing, Play Store publication, and physical-device/ADB/TTS speaker verification cannot run in this cloud container.

## Phase 8 — `v1.0.0` Release Candidate (`versionCode = 13`)

- **Release Identity & Signing Tooling**:
  - Updated `app/build.gradle.kts` (`baseVersionCode = 13`, `baseVersionName = "1.0.0"`, `baseDisplayVersion = "v1.0.0"`) without modifying `signingConfigs` or `debug.keystore`.
  - Updated `AppVersion.kt`, `strings.xml`, `metadata.json`, `RELEASE_NOTES_v1.0.0.md`, `CHANGELOG.md`, and `.github/workflows/android.yml` (`:app:bundleRelease`, `apksigner verify`, optional `EXPECTED_CERT_SHA256` pin, `jarsigner -verify`, `SHA256SUMS.txt`).
  - Added `/scripts/generate-release-keystore.sh` and `/RELEASE_SIGNING.md` so ST3RLIGHT can generate and control the permanent PKCS12 RSA-4096 upload keystore locally.
  - **BLOCKED**: Only `debug.keystore` exists inside this cloud environment; no production keystore, encrypted off-device backup, Play App Signing setup, or physical-device/ADB install & upgrade test can be performed here.
- **First-Time Adaptive Home Guided Tour (`HomeGuidedTour.kt`, `HomeScreen.kt`)**:
  - Added real-bounds Canvas spotlight cutout tour asking **"Want a tour?"** (**Yes** / **No**) on first Home visit, covering Workspace, Timer, Play & Solve, Learn & Train, AI Assistant, and Theme Editor with **Previous** / **Next** / **Skip**, `BackHandler`, **Tour Complete** (**Done**), and **Replay guided tour** in Settings → General.
- **Account Safety, Zero-Permission Avatar & Privacy Controls (`AccountDangerDialog.kt`, `AccountManagementScreen.kt`)**:
  - Added `DeleteAccountConfirmationDialog` requiring exact (case-insensitive trimmed) display name or username match before enabling permanent deletion.
  - Added zero-permission Android Photo Picker (`PickVisualMedia.ImageOnly`) local avatar storage (`filesDir/profile_avatar.jpg`), Account ID row, `Cloud sync enabled`, `Offline-only AI Assistant`, and local/synced notifications switches.
- **Organized 16-Section Advanced Settings (`SettingsScreen.kt`, `SettingsComponents.kt`, `AssistantViewModel.kt`)**:
  - Reorganized Settings into 16 working sections (Account, General, Timer/Inspection/Scramble, Cube, Appearance & Personalization, AI Assistant Online/Offline, Notifications/Cloud Sync/Privacy, Accessibility, Storage and Cache, About with ST3RLIGHT/STARDEVS/`v1.0.0`/`versionCode 13`).
  - Wired `AssistantViewModel.setOfflineOnlyMode(Boolean)` to enforce offline-only local coaching and skip cloud writes when toggled on.
- **Play Policy Check**: `AndroidManifest.xml` declares zero broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`).

## Completed in `V1-AP-0.7.1 Testing` (`versionCode = 12`)

- **CI Workflow & Test Fixes (`.github/workflows/android.yml`, `Phase7FirebaseTest.kt`, `SwiftCubePhase6Test.kt`)**:
  - Fixed unquoted heredoc backticks in `Publish GitHub Prerelease` that would crash bash command substitution on `main`.
  - Added `Print failed test details` (`if: failure()`) JUnit XML reporter step so any CI test failure is immediately visible in logs.
  - Preserved `performScrollTo()` fixes in `Phase7FirebaseTest.kt`, added deterministic `sessionKey` preservation test, and aligned `SwiftCubePhase6Test` overall benchmark floor (`> 1.2x`) to avoid shared 2-vCPU CI runner flakes.
- **Cloud Sync & Streaming Reliability (`SolveRepository.kt`, `GuestDataMigrationManager.kt`, `AssistantViewModel.kt`)**:
  - Preserved remote `createdAtMs` when pulling cloud sessions into Room so subsequent syncs compute the exact same `CloudSyncKeys.sessionKey(...)` instead of duplicating sessions across devices.
  - Guarded `AssistantViewModel.bindAuthenticatedUser` against overwriting optimistic in-flight user messages while streaming replies.
- **Hardened Firestore Rules & Server-Side AI Cost Cap (`firestore.rules`, `firestore.test.js`)**:
  - Tightened `assistant_usage` rules to cap `maxDailyLimit <= 30` on create and block updates beyond `existing().maxDailyLimit` server-side.
  - Expanded emulator rules suite to **4/4 passing** (unauth denial, atomic username reservation/swap/collision, soft-delete tombstones, cross-user isolation, and daily AI cap boundary) and deployed live via `fax.DeployRules` (`{}`).
- **Verification**: 0 matches in prohibited-pattern audit; `debug.keystore` SHA-1 matches `google-services.json`; **4/4** Firestore emulator tests passed; **95/95** unit & Robolectric tests passed (0 fail, 0 err, 0 skip); debug APK built & staged at `public/build-outputs/SWIFT-CUBE-V1-AP-0.7.1-Testing-debug.apk` (**34,745,472 bytes**, SHA-256 `ecd450373526d2ba0eb297411c1d89e4fd5826d7fecb921f32de9ac0a0cafb05`, debug-signed only).

## Completed in `V1-AP-0.7.0 Testing` (`versionCode = 11`)

- **Firebase Provisioning (`gen-lang-client-0230227005`)**:
  - Provisioned named Cloud Firestore Enterprise database (`ai-studio-android-swiftcub-0a70c02d-3eec-4480-ac20-3697b3301d41`), Firebase Auth (Google Sign-In), Firebase AI Logic, and App Check (`recaptcha_site_key`).
  - Wrote `/firebase-blueprint.json`, hardened Eight-Pillar `/firestore.rules`, single-database `/firebase.json` (port `8085`), and `/firestore.test.js`.
- **Real Google Sign-In & Account Management (`com.example.auth`, `com.example.ui.auth`)**:
  - Implemented `FirebaseAuthRepository` with Jetpack `CredentialManager` (`GetSignInWithGoogleOption` interactive + `GetGoogleIdOption` silent auto sign-in, one option per request, `Context?.findActivity()`, `NonCancellable` sign-out, cancellation safety). Zero `signInAnonymously()` or `signInWithEmailAndPassword()` calls.
  - Added atomic `/usernames/{usernameLower}` reservation & username change batches, `AccountManagementScreen` (`ROUTE_ACCOUNT`), `key(uid)` scoping in `SwiftCubeRootRouter`, and Guest Mode preservation.
- **Cloud Firestore Sync & Safe Guest Data Migration (`com.example.cloud`)**:
  - Implemented `FirestoreErrorHandler`, zero-trust `CloudModels`, `ConnectivityObserver`, `SwiftCubeCloudRepository` bound strictly to `R.string.firestore_database_id` with offline cache, and non-destructive `GuestDataMigrationManager`.
- **Online AI Assistant via Firebase AI Logic + App Check (`com.example.assistant`)**:
  - Implemented `configureAppCheck(this, intent)` in `MainActivity.onCreate()` before `setContent`.
  - Implemented `FirebaseAiAssistantProvider` (`gemini-4-hydrogen` `ThinkingLevel.LOW` 25s → transient failover `gemini-3.5-flash-lite` `ThinkingLevel.MINIMAL` 35s), streaming `startChat`/`sendMessageStream`, Zero Spoiler Policy, daily usage guard, and seamless fallback to `OfflineSpeedcubingAssistantProvider`.

## Completed in `V1-AP-0.6.2 Testing` (`versionCode = 10`)

- **Timer Inspection Touch-Isolation Bug Fix (`TimerDisplayCanvas.kt`, `TimerScreen.kt`)**:
  - Removed the outer `pointerInput(Unit)` wrapper around `TimerVisualPreviewSurface` that previously used `awaitFirstDown(requireUnconsumed = false)` and triggered 15s inspection when tapping unrelated controls.
  - Strictly isolated inspection/timing gestures to `timer_touch_surface` wrapping only the timer digits pad (`requireUnconsumed = true`), with modal-open guards cancelling accidental holds and blocking press/key events. Verified via Compose UI tests in `Phase6MasterFeaturesTest`.
- **Customizable Monochrome Outlined Timer Dashboard (`TimerSettings.kt`, `TimerPreset.kt`, `TimerDisplayCanvas.kt`, `TimerCustomizationScreen.kt`)**:
  - Added layout presets (`CLASSIC`, `DETAILED_DASHBOARD`, `COMPACT`, `CUSTOM`), `TimerDashboardPanel` visibility toggles & reordering (`TIMER` locked visible), `panelCornerRadiusDp`, `panelSpacingDp`, `toolbarOutlined`, and real Room-backed Goals, Canvas Trend sparkline, and Distribution histogram panels.
  - Added backward-compatible JSON serialization/deserialization persisted in DataStore.
  - Responsive portrait, landscape, and tablet (`>= 560.dp`, `>= 840.dp`) layouts. (No PC/desktop build exists.)
- **External Physical Timer Support (`com.example.externaltimer`)**:
  - Added least-privilege BLE declarations in `AndroidManifest.xml` (`bluetooth_le` optional, `BLUETOOTH_SCAN` `neverForLocation`, `BLUETOOTH_CONNECT`, legacy `maxSdkVersion="30"`).
  - Implemented `GanTimerPacketParser` (framed `0xFE` & compact state packets, `[min:u8, sec:u8, ms:u16le]`, malformed/truncated rejection), real `BluetoothLeScanner`/`BluetoothGatt` client (`ExternalTimerManager`), DataStore persistence (`swift_cube_external_timer`), `ExternalInputDebouncer`, Bluetooth/USB HID `KeyEvent` routing, live button test pad, safe disconnect handling preserving active solves & touchscreen fallback, and `ExternalTimerScreen` (`timer/external`).
  - Honest compatibility disclosures: `GAN Smart Timer`/`Halo` & `StackmatLink` (BLE GATT implemented, physical hardware testing pending), `QiYi Smart Timer` (`LIMITED_UNVERIFIED`), direct TRRS Stackmat audio (`REQUIRES_ADAPTER`).
- **Method Book Scrambled Starts & Step Navigation (`BeginnerCurriculum.kt`, `CfopCurriculum.kt`, `LessonTeachingGuide.kt`, `MethodBookLessonStagesUi.kt`)**:
  - Fixed `beg_daisy_cross` & `beg_daisy_v1` to start scrambled (`z2 F2 R2 B2 L2 F' R B' L`) with matching 4-move lifting sequence (`L' B R' F`).
  - Fixed `adv_cfop_01_cross` mismatch to `z2 D' L F2 R D` → `D' R' F2 L' D` matching 5 `demoSteps` and reaching `BOTTOM_CROSS_SOLVED`.
  - Added `Skip to Demo` on Stage 1 (`UNDERSTAND`) and `Previous` on Stage 2 (`OBSERVE`); Stage 3 (`DEMONSTRATE`) retains Replay/Prev/Play/Next/Speed/Move Chips.
- **Open-Source Research Updates (`/CAMERA_SOLVE_ARCHITECTURE.md`)**:
  - Evaluated `qtzx06/nntimer` (no public repo found) and `Parth-fintech/Gesture-Recognition-for-Rubik-s-Cube` (MIT, Python desktop reference only) alongside `SohamJ2005/rubiks-cube-move-recognition`, `Yoshi-tech/ChromaCube`, and `google-ai-edge/mediapipe`, plus BLE timer protocol notes.
- **Tests, 3D CPU Benchmark & Debug APK**:
  - Bumped `app/build.gradle.kts`, `SwiftCubeFoundationTest.kt`, and `.github/workflows/android.yml` to `versionCode = 10` / `1.0-ap-0.6.2-testing` / `V1-AP-0.6.2 Testing`.
  - `85/85` unit & Robolectric tests passing (`Phase6MasterFeaturesTest` 5/5; `SwiftCubePhase6Test` had 1 transient JIT flake on `Camera Orbit Drag (3×3)` in the batch run and passed 9/9 cleanly on rerun).
  - Host-JVM `Cube3DRenderBenchmark` speedups (10 scenarios): Single Turn 3×3 (`0.048` → `0.015 ms/f`, **3.17x**), Consecutive 20× 3×3 (`0.056` → `0.037`, **1.51x**), Long Alg 5×5 (`0.162` → `0.045`, **3.59x**), Orbit Drag 3×3 (`0.039` → `0.012`, **3.39x**), Pinch Zoom 3×3 (`0.039` → `0.009`, **4.21x**), 2×2 (`0.019` → `0.010`, **1.86x**), 3×3 (`0.040` → `0.018`, **2.16x**), 4×4 (`0.076` → `0.027`, **2.76x**), 5×5 (`0.210` → `0.053`, **3.98x**), 6×6 (`0.238` → `0.073`, **3.25x**).
  - Debug APK: `public/build-outputs/SWIFT-CUBE-V1-AP-0.6.2-Testing-debug.apk` (**25M**, SHA-256 `68235f1af6a4b54462a96a8b1e158dfea447aaf2d81cf9b1634f5b90f7fc3870`, debug-signed only).

## Completed in `V1-AP-0.6.1 Testing` (`versionCode = 9`)

- **Live Camera Solve Tracking & Analysis (`com.example.cameratimer`)**:
  - Optional rear-camera solve mode (`ROUTE_TIMER_CAMERA`) accessible from the Timer top bar and Timer Menu sheet; manual timer untouched.
  - **100% clean live `PreviewView`**: zero hand skeletons, dots, numbers, lines, debug rectangles, or confidence overlays over the camera preview.
  - Zero-allocation `YUV_420_888` frame analyzer (`CubeFrameAnalyzer`, throttled ~12–15 Hz), offline `NativeOpticalHandMotionTracker` (optional MediaPipe `hand_landmarker.task` honestly checked via `MediaPipeAssetStatus`), 4-frame `TemporalStickerSmoother`, deterministic `PhysicalCubeMoveRecognizer` (face turns, rotations, holding, repositioning, hand motion, occlusion, shake, lighting, out-of-frame, `NeedsCorrection` recovery with Confirm/Correct/Skip), and `LiveSolveAnalyzer` backed strictly by `CubeGoalEvaluator` & `CrossSolverEngine`.
  - Post-solve report sheet (`CameraPostSolveReportSheet`) saved metadata-only to DataStore (`swift_cube_camera_solves`) and Room (`SolveRepository`) — **zero raw video persisted**.
  - Opt-in Privacy Notice dialog and Developer Diagnostics modal sheet.
  - Open-source 3-repo evaluation, architecture, and APK signing conflict root-cause documented in `/CAMERA_SOLVE_ARCHITECTURE.md`.
- **Phase 5 Complete Method Book 6-Stage Rebuild & Piece Focus Mode (`com.example.methodbook`, `com.example.playground`)**:
  - Upgraded lesson progression to `1 Understand` → `2 Observe` → `3 Demonstrate` → `4 Guided` → `5 Challenge` → `6 Check` while keeping `LessonStage` DataStore keys 100% backward-compatible.
  - Added **"Other cube pieces: Normal / Black"** selector backed by piece-identity `CubeFocusMask` inside both the real 3D renderer (`Cube3DRenderEngine`, `InteractiveCube3D`) and 2D net diagram.
  - Replaced all 82 generic Hint 1 / Hint 2 placeholders with objective-specific, zero-spoiler guidance via `LessonTeachingGuide.effectiveProgressiveHints(variant)`.
- **Version Bump & CI Signing Conflict Warning**:
  - Bumped `app/build.gradle.kts` and `.github/workflows/android.yml` to `versionCode = 9` / `1.0-ap-0.6.1-testing` / `V1-AP-0.6.1 Testing`, and added an explicit `APK Update Signing Warning` in CI summaries when generating an ephemeral `debug.keystore`.

## Critical Content Repair & CI/CD Resolution (Completed Earlier)

- **Comprehensive Cubing Registry (`com.example.cubingdata`)**:
  - Full 57 OLLs (`VerifiedOllCatalog`) with verified 216/216 random-state probability orbit sum.
  - Full 21 PLLs (`VerifiedPllCatalog`) with verified 72/72 random-state probability orbit sum.
  - 17 verified triggers (`VerifiedTriggersCatalog`) with honest speedcubing declaration of T Trigger (`preservesF2l = false`).
- **Curriculum & Notation Guide (`com.example.methodbook`)**:
  - Corrected Beginner LBL Daisy demo setup to `z2` with `F2 R2 B2 L2` petals.
  - Corrected CFOP Advanced Cross and LL Optimization setup sequences.
  - Corrected Roux, ZZ, and Petrus sequences in `RouxZzOtherCurriculum`.
  - Enforced `>= 3` progressive hints on every single `ChallengeVariant`.
  - Added 3D Notation & Direction Guide dialog with camera-synced face labels and rotation arcs.
- **CI/CD Pipeline Resolution (`.github/workflows/android.yml`)**:
  - Standardized all GitHub Actions to stable official `@v4` releases.
  - Added runner ephemeral debug keystore generation for clean checkouts.
  - Replaced release-signing hard-fail gate with graceful inspection: when release secrets are absent, packages and uploads a verified debug testing APK with an informative step summary.
- **Verification**: All unit and Robolectric tests verified via `./gradlew :app:testDebugUnitTest` (including `CameraSolveTrackingTest` and expanded `ContentValidationTest`). Detailed audits documented in `/CONTENT_VALIDATION.md`, `/ALGORITHM_SOURCES.md`, and `/CAMERA_SOLVE_ARCHITECTURE.md`.

## Completed in Phase 6 (`V1-AP-0.6 Testing`, `versionCode = 8`)

- **3D Cube Rendering & Interaction Optimization (`com.example.playground.Cube3DRenderEngine`, `InteractiveCube3D`, `Cube3DRenderBenchmark`)**:
  - Precomputed static mesh geometry (`CubeMeshTemplate`) and appearance palettes (`CubeAppearanceCache`) per cube size (`2×2`–`7×7`) and appearance config.
  - Replaced per-frame `List<CubeQuad>` / `Offset` / `Path` / `Vec3` allocations with reusable pooled `CubeRenderFrameBuffer` (zero-allocation trig, depth sort, lighting, and hit-face tracking).
  - Replaced 16ms ViewModel `StateFlow` tick loops across Playground, Method Book, and Solver with single-emit `ActiveTurnAnimation` driven by local vsync `Animatable` in `InteractiveCube3D`.
  - Moved orbit rotation and pinch-zoom live gestures to draw-phase Compose float states (`pointerInput(Unit)`), committing camera state back to ViewModels on pointer-up, plus throttled `StyledCubeDiagram2D` appearance lookups.
  - Added reproducible `Cube3DRenderBenchmark` comparing the legacy per-frame pipeline against `CubeRenderFrameBuffer` across `2×2`–`7×7` turns, playback, orbit, and pinch zoom.
- **Training Dashboard & Goals (`com.example.training.TrainingDashboardTab`, `TrainingStatsAndPlanEngine`)**:
  - Displays today's training count, daily/weekly goal progress with inline goal editor, real Room Timer PBs (`Best Single`, `Ao5`, `Ao12`, `Mean`, `Consistency`), weak-area diagnostics, adaptive recommendations, and training session history—never fabricating metrics when empty.
- **Cross Trainer (`CrossSolverEngine`, `CrossTrainerTab`)**:
  - Generates `Starter` (2–4 move), `Standard` (5–6 move), and full `TNoodle 3×3` scrambles, plus exact optimal HTM (`<= 8` moves) Cross solutions from a precomputed 331,776-state BFS table.
  - Supports Inspect → Plan → Execute flow, live 3D/2D cube manipulation, move efficiency comparison (`moves` vs optimal HTM), multi-solution verification via `CubeGoalEvaluator.BOTTOM_CROSS_SOLVED`, retry, and 3-tier non-spoilering hints.
- **F2L, OLL & PLL Trainers (`TrainingCatalog`, `F2lAndLastLayerTabs`)**:
  - 8 mathematically verified F2L cases and 16 OLL/PLL cases with Watch & Learn 3D playback, Recognition Quiz, Practice, and Independent Challenge modes, favorites, accuracy/best-time tracking, and progressive hints.
- **Algorithm Execution & Inspection Trainers (`ExecutionAndInspectionTabs`)**:
  - Timed multi-round Algorithm Execution Lab sourcing both built-in drills and user-saved Playground algorithms, measuring TPS, consistency spread, and exact move/state accuracy.
  - Inspection & Planning Trainer with configurable 15s/10s/8s countdown for Cross Planning and Last-Layer Recognition Sprints—strictly isolated from the Phase 2 Room Timer database (`SolveRepository`).
- **Personalized Training Plans, Statistics & Offline Coach (`TrainingAnalyticsTab`, `OfflineSpeedcubingAssistantProvider`)**:
  - Adaptive difficulty tier (`EASY`/`MEDIUM`/`FULL_SCRAMBLE`), Canvas accuracy trend chart (with honest `< 2` points empty state), DataStore persistence (`swift_cube_training`), and live Phase 6 Training Coach with anti-spoiler protection during active challenges.
- **Versioning & CI Alignment**:
  - Monotonically bumped `app/build.gradle.kts` (`baseVersionCode = 8`, `1.0-ap-0.6-testing`, `V1-AP-0.6 Testing`) and `.github/workflows/android.yml` while preserving all existing signing configs and Phase 1–5 workflows.

---

## Preserved Existing Work (Phases 1–5)

- **Phase 1**: Welcome screen, 8-step Onboarding tour with replay, Auth Entry / Sign In / 4-step Sign Up / Forgot Password / Google Registration / Activation Link / Guest Mode, monochrome brand identity, custom adaptive icon, Room DB, signing configs, `.env.example`, `.gitignore`.
- **Phase 2**: Precision monotonic Timer, 3-line Menu sheet, WCA TNoodle scrambles (13 events + `TnoodleSecureRandomProvider`), Room history & WCA stats, Timer customization, Global Theme Editor (`swift_cube_app_theme`), Offline SWIFT AI Assistant (`swift_cube_assistant`).
- **Phase 3**: Interactive 3D Playground (`2×2`–`7×7`), Orbit/Turn separation, Scramble & Algorithm workspaces, Move History controller, Cube Appearance & Presets (`swift_cube_playground`).
- **Phase 4**: Real `2×2` BFS + `3×3` Kociemba Solver, strict mathematical validator & move-verification, manual sticker painter, CameraX 6-face scanner, step-by-step playback, DataStore history (`swift_cube_solver`), and GitHub Actions CI/CD workflow.
- **Phase 5**: Interactive Method Book (`com.example.methodbook`) with 6 methods, 19 4-stage lessons, 21 verified algorithms, Mixed/Daily Challenges, Skill Achievements, and evidence-gated mastery persistence (`swift_cube_method_book`).

---

## Not Connected / Future Scope

- **Not provisioned in this environment**: Email/Password Firebase Auth, SMTP email verification/activation links & password reset delivery, Cloud Functions, Firebase Storage, and FCM push notification delivery.

---

## Known Limitations

- **Version code monotonic rule**: `versionCode = 16` (`versionName = "1.0.3"`, `DISPLAY_VERSION = "v1.0.3"`), bumped monotonically from `versionCode = 15`.
- **3D Benchmark scope**: `Cube3DRenderBenchmark` measures host-JVM CPU geometry/lighting/projection/sort pipeline preparation rather than physical device GPU rasterization.
- **Foundation scope honesty**: Method Book Roux, ZZ, and Petrus tracks remain core-foundation tracks rather than complete full-case lookup tables.
- **No `.git` / remote in container**: No `.git` / remote repository access inside the build container prevents pushing changes or triggering remote GitHub Actions workflows directly from here.
- **Production release signing & physical hardware**: `signingConfigs.release` awaits CI keystore secrets (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`); local preview APKs stay debug-signed. Physical device Google Credential Manager Sign-In, CameraX optics, TTS voice alerts, BLE timers, and GPU rasterization remain unverified in JVM/Robolectric tests.
- **Backups**: Pre-Phase-6 local backup stored in `/tmp/swift_cube_pre_phase6_backup/`; pre-Phase-7 backup stored in `/tmp/swift_cube_pre_phase7_backup/`.
