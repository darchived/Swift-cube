# Changelog — SWIFT CUBE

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
