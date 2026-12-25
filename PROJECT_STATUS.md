# SWIFT CUBE — Project Status

**Current version:** `SWIFT CUBE V1-AP-0.2 Testing` (Phase 2 — Precision Timer, AI Assistant & Deep Personalization)  
**Gradle values:** `versionCode = 4` · `versionName = "1.0-ap-0.2-testing"`  
**Package ID (`applicationId`):** `com.stardevs.swiftcube` (Kotlin `namespace` remains `com.example`)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)  
**Current phase:** Phase 2 — Precision Timer, AI Assistant & Deep Personalization (awaiting owner review; Phase 3 NOT started)

---

## Completed in Phase 2 (`V1-AP-0.2 Testing`, `versionCode = 4`)

- **Precision Timer & Three-Line Menu** (`TimerScreen`, `TimerMenuSheet`, `TimerDisplayCanvas`, `TimerViewModel`, `TimerEngine`):
  - Three-line `Menu` button opening a 7-section modal bottom sheet: (1) Scramble Preview (3D/2D + notation), (2) Scramble Controls (Prev/Next/New/History picker dialog), (3) Event & Session, (4) Statistics overview & links, (5) Timer Personalization & Global Theme Editor links, (6) Timer Settings & SWIFT AI Assistant links, (7) Display & Layout toggles (Fullscreen, show/hide scramble text, show/hide cube preview, scramble placement).
  - Bottom quick-action bar with adaptive layout for narrow phones, Previous/Next/Copy/New scramble buttons, OK/+2/DNF penalties, Undo last solve (`resetToIdle()` + Room deletion with confirmation dialog), and Delete last solve.
- **2D / 3D Scramble Cube-State Visualizer** (`CubeStateEngine`, `ScrambleVisualizer`):
  - Mathematically exact `CubeState` engine supporting `2×2`–`7×7`, `3×3 OH`, and `3×3 BLD` (outer, wide `Uw`/`3Uw`/lowercase, slices `M`/`E`/`S`), standard WCA colors.
  - Lightweight 2D unfolded cross net and touch-drag rotatable back-face-culled 3D cube preview driven directly by the real `CubeState`, with reset view button.
  - Honest unsupported-event notices for `Pyraminx`, `Skewb`, `Megaminx`, `Square-1`, and `Clock` (never draws fake cube diagrams).
- **Global Theme Editor & Deep Personalization** (`com.example.personalization`):
  - Live-updating app-wide `AppThemeConfig` persisted via DataStore (`swift_cube_app_theme`) controlling backgrounds (solid/gradient/zero-permission local image + zoom/offset/overlay), surfaces, nav bars, borders, corner radius, panel opacity, interactive colors, icons, bundled typography family/scale/letter spacing/headline weight, reduced motion, and assistant display settings.
  - 5 built-in presets (`SWIFT Mono`, `Pure Obsidian`, `Paper Light`, `Graphite Slate`, `Carbon Compact`) + custom preset CRUD (Save New, Apply, Rename, Duplicate, Delete, Reset Default, Export/Import `swift_cube_theme_v1` JSON stripping arbitrary image paths).
  - Default `SWIFT Mono` keeps the monochrome black/white/neutral-gray identity.
  - `PersonalizationSlotRegistry` prepared for Phases 3–8.
- **SWIFT AI Assistant (Offline Help Mode)** (`com.example.assistant`):
  - Modular `AssistantProvider` interface with honest `OfflineSpeedcubingAssistantProvider` clearly labeled **`Offline Help Mode · No cloud AI model connected`** (zero embedded API keys, zero fake AI models, zero fabricated stats).
  - Reads real active event, session, scramble, solve count, best single, Ao5/Ao12/mean, penalties, preferred method, and `AppVersion`.
  - Covers cube notation, real scramble breakdown, real vs. empty stats analysis, WCA inspection rules, Beginner/CFOP/Roux practice plans, app status/backup/auth troubleshooting, copy response, clickable real navigation actions, DataStore chat history (latest 120 messages), clear confirmation, and quick assistant preferences sheet.
- **Phase 2 Follow-Up Auth Updates**:
  - `ForgotPasswordScreen` updated to **username input** + honest **recovery instructions** view (never claims an email was sent, never generates fake reset links, never exposes registered email addresses).
  - Added `GoogleIdentity` / `GoogleSelectionResult` (`Selected`, `Cancelled`, `Unavailable`, `Error`) contract and `GoogleRegistrationScreen` for new Google-linked SWIFT accounts (display name, username max 8 chars, optional separate SWIFT password + confirmation; never asks for/stores Google passwords; never shows fake saved accounts).
- **Verified tests**: `./gradlew :app:testDebugUnitTest` passed **35/35 tests** (0 failed, 0 errors, 0 skipped): `ExampleRobolectricTest`: 1, `ExampleUnitTest`: 1, `SwiftCubeFoundationTest`: 10, `SwiftCubePhase1AuthTest`: 7, `SwiftCubePhase2ExpansionTest`: 6, `SwiftCubePhase2Test`: 10. `compile_applet` succeeded.

## Preserved Existing Work

- Complete Phase 1 Welcome → 8-step Onboarding → Auth Entry → Sign In / 4-step Sign Up / Activation Link / Guest → Dashboard flow, monochrome design, custom adaptive icon, Room database, TNoodle engine (`TnoodleSecureRandomProvider` bridge), signing configs, `applicationId`, `.env`, and `.gitignore`.
- Phase 3 (full interactive 3D cube manipulation playground) has **not** been started.

## Not Connected / Planned

- **Firebase Authentication, Google Sign-In (Credential Manager), expiring email activation links, password recovery delivery, Firestore cloud sync, and Cloud AI provider**: Not provisioned yet in this build.
- **Future phases**: 3D Playground (Phase 3), Solver (Phase 4), Method Book (Phase 5), Training (Phase 6), Firebase Auth/Firestore/Sync (Phase 7), Profiles & expanded Settings (Phase 8), Social/Battles/Community (Phase 9), release signing & distribution prep (Phases 10–11).

## Known Limitations

- **Version code note**: Prior workspace builds already used `versionCode = 1`, `2`, and `3`, so this Phase 2 release increments to **`versionCode = 4`** (`versionName = "1.0-ap-0.2-testing"`, `DISPLAY_VERSION = "V1-AP-0.2 Testing"`).
- **Debug preview APK only**: Output stays at `app/build/outputs/apk/debug/app-debug.apk` (preserving AI Studio preview installer compatibility) and is **debug-signed**, NOT release-signed.
- **TNoodle license (GPL-3.0)**: Review GPL-3.0 obligations before public distribution.
- **No physical device/ADB access**: Live Android ART rendering, touch latency, haptics, audio tones, Photo Picker, hardware keyboard, and runtime `E/Puzzle` log verification remain unverified on real hardware.
- **GitHub backup**: No `.git` repository is initialized in this workspace; backup/push must be completed by the owner via AI Studio's GitHub panel.
