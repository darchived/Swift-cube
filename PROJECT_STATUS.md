# SWIFT CUBE — Project Status

**Current version:** `SWIFT CUBE V1-AP-0.5 Testing` (Phase 5 — Interactive Method Book)  
**Gradle values:** `versionCode = 7` · `versionName = "1.0-ap-0.5-testing"` (monotonic bump from Phase 4 `versionCode = 6`)  
**Package ID (`applicationId`):** `com.stardevs.swiftcube` (Kotlin `namespace` remains `com.example`)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)  
**Current phase:** Phase 5 — Interactive Method Book (completed; awaiting owner review; Phase 6 Training NOT started)

---

## Completed in Phase 5 (`V1-AP-0.5 Testing`, `versionCode = 7`)

- **Structured Method Library (`com.example.methodbook.MethodBookCatalog`)**:
  - Covers **Beginner Layer-by-Layer (5 lessons)**, **CFOP (5 lessons across Cross, F2L ×2, OLL, PLL)**, **Roux (3 core foundation lessons)**, **ZZ (2 core foundation lessons)**, **Petrus (2 core foundation lessons)**, and **Ortega 2×2 (2 lessons)** — **19 interactive lessons** across **6 methods** with prerequisites, difficulty ratings, and honest scope labels on foundation tracks.
- **Four-Stage Concept-First Learning Engine (`MethodBookViewModel`, `MethodBookLessonScreen`, `MethodBookLessonStagesUi`)**:
  - **Stage A — Watch & Understand**: Live `InteractiveCube3D` + `StyledCubeDiagram2D` viewport, Play/Pause/Prev/Next/Replay, `0.5×`/`1×`/`2×` speed, camera reset/orbit/zoom, `Before`/`After` mode, and clickable move strip explaining *why* each turn works and what pieces shift.
  - **Stage B — Guided Practice**: Physical move execution via move buttons or direct 3D `Turn` gestures, exact move verification, clear mistake diagnosis + mandatory Undo Mistake correction, demo jump, and non-forced hints.
  - **Stage C — Independent Challenge**: Completely hides demonstrations, move strips, and answer notation; tests **2+ varied cube states per lesson** against pure-Kotlin mathematical `CubeGoalEvaluator` rules (`BOTTOM_CROSS_SOLVED`, `FIRST_LAYER_SOLVED`, `F2L_SOLVED`, `TOP_CROSS_ORIENTED`, `OLL_FULL_FACE_SOLVED`, `ROUX_LEFT_1X2X3_SOLVED`, `PETRUS_2X2X2_DBL_SOLVED`, `EO_ALL_GOOD_OR_F2L`, `TOP_CORNERS_ORIENTED_2X2`, `SOLVED_UP_TO_AUF`, `SOLVED_FULL`) with 3-tier hints that never reveal the solution sequence.
  - **Stage D — Understanding Check**: Deterministic conceptual quiz with post-submission explanations, mastery evidence checklist, failure -> `Needs Review` flagging, and direct SWIFT Coach link.
- **Strict Evidence-Gated Mastery & Persistence (`MethodBookModels`, `MethodBookPreferencesRepository`)**:
  - Supports all 6 mastery states (`NOT_STARTED`, `LEARNING`, `PRACTICING`, `NEEDS_REVIEW`, `DEMONSTRATING_UNDERSTANDING`, `MASTERED`) persisted in DataStore (`swift_cube_method_book`). Watching Stage A never awards Mastery; `MASTERED` strictly requires Guided Practice + `>= 2` varied Stage C Independent completions + 100% Understanding Check.
- **Algorithm Library, Mixed/Daily Challenges & Verifiable Achievements (`MethodBookAlgorithmsTab`, `MethodBookChallengesStatsTab`)**:
  - **21 mathematically verified algorithms** with live search, method/stage/favorites filters, bookmarking, 3D playback, and guided practice mode.
  - **6 Mixed Practice & Recognition Challenges**, rotating **Optional Daily Challenge**, personal learning stats, review recommendations, **8 evidence-gated Skill Achievements**, and Learning History timeline.
- **Offline SWIFT Coach & App Integration**:
  - Updated `AssistantContextSnapshot` and `OfflineSpeedcubingAssistantProvider` with live Method Book state, review prompts, concept intuition (triggers/conjugates/Sune/ZZ/Petrus/Ortega), and a **Zero Spoiler Policy** when `methodBookInChallenge == true`.
  - Wired `ROUTE_METHOD_BOOK` across `HomeScreen`, `LearnHubScreen`, `SettingsScreen`, `SwiftCubeNavHost`, Playground handoff ("Open in 3D Playground"), and `strings.xml`.
- **Versioning & CI Alignment**:
  - Monotonically bumped `app/build.gradle.kts` (`baseVersionCode = 7`, `1.0-ap-0.5-testing`, `V1-AP-0.5 Testing`) and `.github/workflows/android.yml` while preserving all existing signing configs and Phase 1–4 workflows.

---

## Preserved Existing Work (Phases 1–4)

- **Phase 1**: Welcome screen, 8-step Onboarding tour with replay, Auth Entry / Sign In / 4-step Sign Up / Forgot Password / Google Registration / Activation Link / Guest Mode, monochrome brand identity, custom adaptive icon, Room DB, signing configs, `.env.example`, `.gitignore`.
- **Phase 2**: Precision monotonic Timer, 3-line Menu sheet, WCA TNoodle scrambles (13 events + `TnoodleSecureRandomProvider`), Room history & WCA stats, Timer customization, Global Theme Editor (`swift_cube_app_theme`), Offline SWIFT AI Assistant (`swift_cube_assistant`).
- **Phase 3**: Interactive 3D Playground (`2×2`–`7×7`), Orbit/Turn separation, Scramble & Algorithm workspaces, Move History controller, Cube Appearance & Presets (`swift_cube_playground`).
- **Phase 4**: Real `2×2` BFS + `3×3` Kociemba Solver, strict mathematical validator & move-verification, manual sticker painter, CameraX 6-face scanner, step-by-step playback, DataStore history (`swift_cube_solver`), and GitHub Actions CI/CD workflow.

---

## Not Connected / Planned

- **Phase 6 (Training) and later phases**: Not started yet.
- **Firebase Authentication, Google Sign-In (Credential Manager), expiring email activation links, password recovery delivery, Firestore cloud sync, and Cloud AI provider**: Deferred until Phase 7.
- **Future phases**: Training (Phase 6), Firebase Auth/Firestore/Sync & Online AI (Phase 7), Profiles & expanded Settings (Phase 8), Social/Battles/Community (Phase 9), release signing & distribution prep (Phases 10–11).

---

## Known Limitations

- **Version code monotonic rule**: `versionCode = 7` (`versionName = "1.0-ap-0.5-testing"`, `DISPLAY_VERSION = "V1-AP-0.5 Testing"`) because Phase 4 finished on `versionCode = 6`.
- **Foundation scope honesty**: Roux, ZZ, and Petrus tracks provide foundational intuition lessons and verifiable goal checks rather than full lookup tables (full 42-case CMLL, full 21 PLL, 57 OLL, and ZBLL sets are not included yet).
- **No `.git` / remote in container**: `NO_GIT` inside the build container prevents running remote GitHub Actions or creating GitHub Releases directly from here.
- **Production release signing & CameraX hardware**: `signingConfigs.release` awaits CI keystore secrets (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`); local preview APK stays debug-signed. Physical device camera optics remain unverified in JVM/Robolectric tests.
- **Backup**: Pre-Phase-5 local backup stored in `/tmp/swift_cube_pre_phase5_backup/`.
