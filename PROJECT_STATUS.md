# SWIFT CUBE — Project Status

**Current version:** `SWIFT CUBE V1-AP-0.4 Testing` (Phase 4 — Advanced Cube Solver + Automated GitHub Builds & Releases)  
**Gradle values:** `versionCode = 6` · `versionName = "1.0-ap-0.4-testing"`  
**Package ID (`applicationId`):** `com.stardevs.swiftcube` (Kotlin `namespace` remains `com.example`)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)  
**Current phase:** Phase 4 — Advanced Cube Solver & Automated GitHub Builds (completed; awaiting owner review; Phase 5 Method Book NOT started)

---

## Completed in Phase 4 (`V1-AP-0.4 Testing`, `versionCode = 6`)

- **Real Cube-Solving Engines** (`com.example.solver`):
  - **2×2 Optimal BFS Solver** (`TwoByTwoSolverEngine`): Pure-Kotlin meet-in-the-middle / bidirectional solver computing genuine `<= 11` HTM optimal solutions directly from `CubeState`.
  - **3×3 Kociemba Two-Phase Solver** (`SwiftCubeSolverEngine` via bundled `cs.min2phase.Search` in TNoodle `scrambler-min2phase 0.19.2`, GPL-3.0).
  - **4×4+ Honest Deferral**: Larger cube sizes return `SolveResult.UnsupportedSize` and display an explicit unsupported notice (no fake solves).
- **Strict Mathematical Validator & Mandatory Solution Verification** (`CubeValidator`, `SwiftCubeSolverEngine.verifySolution`):
  - Rejects wrong color counts, invalid/duplicate/non-opposite centers, impossible corner/edge piece combinations, `2×2` mirrored corner chirality, `3×3` corner twist (`mod 3`), edge flip (`mod 2`), permutation parity mismatch, and `min2phase.Search().verify(...)` errors with plain-English fix hints.
  - Independently replays every move of every computed solution on a fresh copy of the original cube state and rejects anything that does not finish 100% solved.
- **Input Methods & CameraX Scanning** (`SolverManualInputTab`, `CameraScannerTab`, `StickerColorClassifier`):
  - Interactive `N×N` sticker painter (`U R F D L B`) with face orientation guides, live per-color count badges, undo, reset, 3D Playground import, and Timer scramble import.
  - Runtime `CAMERA` permission flow + real `CameraX` `PreviewView` and `ImageAnalysis` sampling grid with HSV RGB classifier, `?` uncertainty flagging, lighting feedback, tap-to-cycle sticker correction, and 6-face progress (`F -> R -> B -> L -> U -> D`).
- **Step-by-Step 3D Playback & Saved Solution History** (`SolverSolutionTab`, `SolverHistoryTab`, `SolverPreferencesRepository`):
  - Interactive 3D & 2D net playback highlighting active turn faces (`highlightedFace`), `Play` / `Pause` / `Resume` / `Prev` / `Next` / `Restart`, clickable move chips, speed selector (`0.5×`/`1×`/`2×`), and `Beginner` vs. `Concise` move explanations.
  - DataStore-backed saved solution history (`swift_cube_solver`) supporting Save, Open, Replay, Original 2D State preview, Rename, and Delete, plus bidirectional **3D Playground ↔ Cube Solver** transfer.
- **Offline SWIFT AI Assistant Integration**:
  - Updated `AssistantContextSnapshot` and `OfflineSpeedcubingAssistantProvider` with live Solver state, validation diagnostics, CameraX tips, step explanations, and beginner CFOP/stage concepts while keeping online AI deferred to Phase 7.
- **Automated GitHub Builds & Releases** (`.github/workflows/android.yml`, `GITHUB_ACTIONS_SETUP.md`):
  - Triggers on `push` (all branches), `pull_request` (`main`), and `workflow_dispatch`.
  - Runs `:app:testDebugUnitTest` (blocks release on failure), computes monotonic `CI_VERSION_CODE = 6 + run_number`, builds `:app:assembleDebug` and conditionally `:app:assembleRelease` when `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` secrets are present (explicitly labeling debug-only fallback when absent), stages `SWIFT-CUBE-V1-AP-0.4-Testing-build-<N>-*.apk`, and publishes idempotent GitHub Prereleases on pushes to `main`.

---

## Preserved Existing Work (Phases 1–3)

- **Phase 1**: Welcome screen, 8-step Onboarding tour with replay, Auth Entry / Sign In / 4-step Sign Up / Forgot Password / Google Registration / Activation Link / Guest Mode, monochrome brand identity, custom adaptive icon, Room DB, signing configs, `.env.example`, `.gitignore`.
- **Phase 2**: Precision monotonic Timer, 3-line Menu sheet, WCA TNoodle scrambles (13 events + `TnoodleSecureRandomProvider`), Room history & WCA stats, Timer customization, Global Theme Editor (`swift_cube_app_theme`), Offline SWIFT AI Assistant (`swift_cube_assistant`).
- **Phase 3**: Interactive 3D Playground (`2×2`–`7×7`), Orbit/Turn separation, Scramble & Algorithm workspaces, Move History controller, Cube Appearance & Presets (`swift_cube_playground`).

---

## Not Connected / Planned

- **Phase 5 (Method Book) and later phases**: Not started yet.
- **Firebase Authentication, Google Sign-In (Credential Manager), expiring email activation links, password recovery delivery, Firestore cloud sync, and Cloud AI provider**: Deferred until Phase 7.
- **Future phases**: Method Book (Phase 5), Training (Phase 6), Firebase Auth/Firestore/Sync & Online AI (Phase 7), Profiles & expanded Settings (Phase 8), Social/Battles/Community (Phase 9), release signing & distribution prep (Phases 10–11).

---

## Known Limitations

- **Version code baseline**: `versionCode = 6` (`versionName = "1.0-ap-0.4-testing"`, `DISPLAY_VERSION = "V1-AP-0.4 Testing"`), with CI override support.
- **No `.git` / remote in container**: `NO_GIT` in this build container means GitHub Actions cannot execute remotely from here; the workflow and YAML syntax are validated locally, and CI execution must be verified on GitHub after pushing.
- **Production release signing**: `app/build.gradle.kts` `signingConfigs.release` awaits owner upload keystore secrets (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`) in GitHub Actions; local preview APK (`app/build/outputs/apk/debug/app-debug.apk`) remains debug-signed.
- **CameraX hardware dependency**: Live camera color recognition depends on device camera hardware, calibration, and lighting; Robolectric/JVM environment cannot test physical camera optics (`UNVERIFIED` on hardware — manual sticker correction is provided).
- **4×4+ solving**: Deferred intentionally rather than producing slow or unreliable big-cube heuristics.
- **TNoodle license (GPL-3.0)**: Review GPL-3.0 obligations before public distribution.
- **Backup**: Pre-Phase-4 local backup stored in `/tmp/swift_cube_pre_phase4_backup/`.
