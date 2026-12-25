# SWIFT CUBE — Project Status

**Current version:** `SWIFT CUBE V1-AP-0.6 Testing` (Phase 6 — Training & Performance Lab)  
**Gradle values:** `versionCode = 8` · `versionName = "1.0-ap-0.6-testing"` (monotonic bump from Phase 5 `versionCode = 7`)  
**Package ID (`applicationId`):** `com.stardevs.swiftcube` (Kotlin `namespace` remains `com.example`)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)  
**Current phase:** Phase 6 — Training & Performance Lab (completed; awaiting owner review; Phase 7 Cloud/AI NOT started)

## Critical Content Repair & CI/CD Resolution (Completed)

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
  - Replaced release-signing hard-fail gate with graceful inspection: when release secrets are absent, packages and uploads a verified debug testing APK (`SWIFT-CUBE-V1-AP-0.6-Testing-build-${RUN_NUM}-debug.apk`) with an informative step summary.
- **Verification**: All 71 unit and Robolectric tests pass (`./gradlew :app:testDebugUnitTest`). Detailed audits documented in `/CONTENT_VALIDATION.md` and `/ALGORITHM_SOURCES.md`.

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

## Not Connected / Planned

- **Phase 7 and later phases**: Not started yet.
- **Firebase Authentication, Google Sign-In (Credential Manager), expiring email activation links, password recovery delivery, Firestore cloud sync, and Cloud AI provider**: Deferred until Phase 7.
- **Future phases**: Firebase Auth/Firestore/Sync & Online AI (Phase 7), Profiles & expanded Settings (Phase 8), Social/Battles/Community (Phase 9), release signing & distribution prep (Phases 10–11).

---

## Known Limitations

- **Version code monotonic rule**: `versionCode = 8` (`versionName = "1.0-ap-0.6-testing"`, `DISPLAY_VERSION = "V1-AP-0.6 Testing"`) because Phase 5 finished on `versionCode = 7`.
- **3D Benchmark scope**: `Cube3DRenderBenchmark` measures host-JVM CPU geometry/lighting/projection/sort pipeline preparation rather than physical device GPU rasterization.
- **Foundation scope honesty**: Method Book Roux, ZZ, and Petrus tracks remain core-foundation tracks rather than complete full-case lookup tables.
- **No `.git` / remote in container**: `NO_GIT` inside the build container prevents running remote GitHub Actions or creating GitHub Releases directly from here.
- **Production release signing & CameraX hardware**: `signingConfigs.release` awaits CI keystore secrets (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`); local preview APK stays debug-signed. Physical device camera optics remain unverified in JVM/Robolectric tests.
- **Backup**: Pre-Phase-6 local backup stored in `/tmp/swift_cube_pre_phase6_backup/`.
