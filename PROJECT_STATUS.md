# SWIFT CUBE — Project Status

**Current version:** `SWIFT CUBE V1-AP-0.3 Testing` (Phase 3 — Interactive 3D Playground & Cube Personalization)  
**Gradle values:** `versionCode = 5` · `versionName = "1.0-ap-0.3-testing"`  
**Package ID (`applicationId`):** `com.stardevs.swiftcube` (Kotlin `namespace` remains `com.example`)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)  
**Current phase:** Phase 3 — Interactive 3D Playground & Cube Personalization (completed; awaiting owner review; Phase 4 Cube Solver NOT started)

---

## Completed in Phase 3 (`V1-AP-0.3 Testing`, `versionCode = 5`)

- **Interactive NxN Cube Engine** (`com.example.timer.cube.CubeStateEngine`):
  - Exact facelet state model for `2×2`, `3×3`, `4×4`, `5×5`, `6×6`, and `7×7` cubes.
  - Supports outer (`U D R L F B`), wide (`Uw`, `3Uw`, lowercase), slice (`M E S`), and whole-cube rotations (`x y z`), clockwise/counterclockwise/double/inverse moves, move explanations, strict token-level validation (`MoveParseResult`), state validation (`validate()`), and `swift_cube_state_v1` JSON serialization/restoration.
- **Interactive 3D Cube Renderer & Camera** (`com.example.playground.InteractiveCube3D`):
  - Solid-body Compose `Canvas` 3D cube with back-face culling, internal cut-plane caps during animated slice turns, directional lighting presets (`Studio`, `Soft`, `High Contrast`, `Flat`), subtle contact shadow, custom sticker spacing/rounding/borders/colors, and optional 2D net view (`StyledCubeDiagram2D`).
  - Explicit **Orbit / Turn** mode toggle separating camera drag-orbit (all 6 faces) and two-finger pinch zoom from hit-tested facelet turn gestures.
- **Scramble Playback** (`PlaygroundViewModel`, `ScrambleWorkspaceTab`):
  - Integrates directly with real active Phase 2 TNoodle scrambles from the Timer.
  - Play/Pause/Resume, Prev/Next, Restart, Apply All, speed selector (`0.5×` / `1×` / `2×`), current move highlight, progress bar, and Reset. Honest unsupported notices shown for non-cube puzzles (`Pyraminx`, `Skewb`, `Megaminx`, `Square-1`, `Clock`).
- **Algorithm Workspace** (`AlgorithmsWorkspaceTab`, `PlaygroundViewModel`):
  - Notation input with real-time error reporting (token index + reason), Execute All, Play/Pause/Step, Reverse/Inverse, inline move explanations, Save/Rename/Delete/Favorite/Replay saved algorithms persisted in DataStore.
- **Move History** (`MoveHistoryController`):
  - Guaranteed single source of truth (`baseState + moves.take(cursor)`) with Undo, Redo, branch truncation on divergence, jump-to-any-state timeline, Replay, Copy notation, Reset, and state JSON export/restore.
- **Advanced Cube Personalization** (`CubeAppearanceScreen`, `PlaygroundModels`, `PlaygroundPreferencesRepository`):
  - Individual customization of all 6 face colors, body/border colors, rendering styles (`Classic`, `Stickerless`, `Flat Matte`, `Minimal Mono`), sticker styles (`Standard`, `Rounded`, `Sharp`, `Borderless`), border width, spacing, rounding, viewport backgrounds (`Theme`, `Solid`, `Gradient`, zero-permission Photo Picker `Image`), lighting, shadows, animation duration, default camera angle capture, and turn-gesture toggle.
  - 5 built-in presets + custom preset CRUD (Save, Preview before apply, Apply, Rename, Duplicate, Delete, Reset, Export/Import `swift_cube_appearance_v1` JSON stripping arbitrary image paths).
  - Separate DataStore (`swift_cube_playground`) preserves Room solve history and Phase 2 timer customization untouched.
- **Offline SWIFT AI Assistant Integration**:
  - Updated `AssistantContextSnapshot` and `OfflineSpeedcubingAssistantProvider` to read real live Playground state (cube size, solved status, move count, last move, loaded scramble, active algorithm parsed/reversed honestly).
  - Fixed substring routing bug where `"cube state"` collided with `"stat"` (now checks cube-state queries first and uses word-boundary regex for `stat`/`stats`).
  - Remains strictly **Offline Help Mode · No cloud AI model connected** (online AI deferred to Phase 7).
- **Verified tests**: `./gradlew :app:testDebugUnitTest` passed **43/43 tests** (0 failed, 0 errors, 0 skipped): `ExampleRobolectricTest`: 1, `ExampleUnitTest`: 1, `SwiftCubeFoundationTest`: 10, `SwiftCubePhase1AuthTest`: 7, `SwiftCubePhase2ExpansionTest`: 6, `SwiftCubePhase2Test`: 10, `SwiftCubePhase3Test`: 8. `compile_applet` succeeded.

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

- **Phase 4 (Cube Solver) and later phases**: Not started yet.
- **Firebase Authentication, Google Sign-In (Credential Manager), expiring email activation links, password recovery delivery, Firestore cloud sync, and Cloud AI provider**: Not provisioned yet in this build (online AI deferred to Phase 7).
- **Future phases**: Solver (Phase 4), Method Book (Phase 5), Training (Phase 6), Firebase Auth/Firestore/Sync & Online AI (Phase 7), Profiles & expanded Settings (Phase 8), Social/Battles/Community (Phase 9), release signing & distribution prep (Phases 10–11).

## Known Limitations

- **Version code note**: Prior workspace builds already used `versionCode = 1`, `2`, `3`, and `4` (`V1-AP-0.2 Testing`), so this Phase 3 release increments to **`versionCode = 5`** (`versionName = "1.0-ap-0.3-testing"`, `DISPLAY_VERSION = "V1-AP-0.3 Testing"`).
- **Debug preview APK only**: Output stays at `app/build/outputs/apk/debug/app-debug.apk` (`22M`, preserving AI Studio preview installer compatibility) and is **debug-signed**, NOT release-signed.
- **TNoodle license (GPL-3.0)**: Review GPL-3.0 obligations before public distribution.
- **Non-cube 2D/3D diagrams**: Pyraminx, Skewb, Megaminx, Square-1, and Clock show honest unsupported notices rather than inaccurate cube diagrams.
- **No physical device/ADB access**: Live Android ART rendering, 60fps slice-turn smoothness, touch-gesture feel, Photo Picker, hardware keyboard, and runtime `E/Puzzle` log verification remain unverified on real hardware.
- **Backup**: Pre-Phase-3 local snapshot copied to `/tmp/swift_cube_pre_phase3_backup/`. No `.git` repository is initialized in this workspace (`NO_GIT`); owner should push via AI Studio's GitHub panel.
