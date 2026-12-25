# SWIFT CUBE — Camera Solve Architecture & Research Report

**Version:** `SWIFT CUBE V1-AP-0.6.2 Testing` (`versionCode = 10`, `versionName = "1.0-ap-0.6.2-testing"`)  
**Module:** `com.example.cameratimer` (addition to Phase 6 — Training & Performance Lab)  
**Route:** `timer/camera` (`AppDestination.ROUTE_TIMER_CAMERA`)

---

## 1. Open-Source Research Comparison

| Repository | Purpose & Stack | Trained Weights / Android Ready | License | Decision in SWIFT CUBE |
|---|---|---|---|---|
| `SohamJ2005/rubiks-cube-move-recognition` | Python / PyTorch `r3d_18` video classifier + deterministic validation idea | Weights gitignored; **no** Android/TFLite port | **No `LICENSE` file** (all rights reserved) | **Do NOT copy code or weights.** Conceptually informed deterministic state validation only. |
| `Yoshi-tech/ChromaCube` | Referenced Flask/CV cube color concept | Could **not** verify active public repo or deps | **Unverified** | **Do NOT embed or copy.** Reused SWIFT CUBE's existing `StickerColorClassifier` instead. |
| `google-ai-edge/mediapipe` (`com.google.mediapipe:tasks-vision`) | Android `LIVE_STREAM` Hand Landmarker | Requires `hand_landmarker.task` (~7.5 MB, not bundled) + ~25 MB native libs | **Apache 2.0** (SDK) | **Optional future integration behind `HandMotionTracker` interface**; checked honestly via `MediaPipeAssetStatus`. Offline fallback `NativeOpticalHandMotionTracker` runs with zero bloat. |
| `qtzx06/nntimer` | Referenced neural timer project | **No public repository found** under `qtzx06` | **Not found / Unverified** | **Do NOT claim or integrate.** Documented honestly as unavailable. |
| `Parth-fintech/Gesture-Recognition-for-Rubik-s-Cube` | Python/desktop gesture-recognition prototype | No Android/TFLite runtime or bundled mobile weights | **MIT License** | **Reference only — not an Android drop-in.** Kept out of APK to avoid bloating native deps. |

### External Hardware Timer Protocol Research (`com.example.externaltimer`)
- **GAN Smart Timer / GAN Halo (BLE):** Service `0000fff0-0000-1000-8000-00805f9b34fb`, Notify `0000fff5-0000-1000-8000-00805f9b34fb`, Stored Time Read `0000fff2-0000-1000-8000-00805f9b34fb`. States: `GET_SET`, `HANDS_OFF`, `RUNNING`, `STOPPED`, `DISCONNECT`, `HANDS_ON`, `IDLE`; time payload `[min:u8, sec:u8, ms:u16le]`. References: `afedotov/gan-web-bluetooth`, `afedotov/gan-timer-protocol`, `cs0x7f/cstimer`.
- **Stackmat Gen 3/4/5:** Audio-jack serial (no native BLE). Supported wirelessly via open-source ESP32-S3 bridge `liusonwood/StackmatLink`, which emulates the GAN BLE protocol.
- **QiYi Smart Timer:** Uses a proprietary/custom BLE protocol (refs: `huizhiLLL/DCTimer-BLE`). Listed honestly as **Limited / Unverified** until tested on physical hardware.
- **Generic BT / USB HID Keyboard Timers:** Standard Android `KeyEvent` input (zero Bluetooth scan permission required), supported with configurable mapping and duplicate-input debouncing.

---

## 2. Clean Camera Preview Guarantee

The live CameraX `PreviewView` in `CameraTimerScreen` is **100% unobstructed**:
- Zero hand skeletons, finger dots, landmark numbers, bounding boxes, debug rectangles, or confidence overlays rendered on top of the camera feed.
- Live timer, TPS, verified CFOP stage badge, move count, and recovery prompts live **outside** the `PreviewView` surface.
- Frame timing (`avgFrameMs`, skipped frames, delegate mode, MediaPipe asset presence) is strictly hidden inside an **opt-in Developer Diagnostics modal sheet**.

---

## 3. Pipeline Architecture

1. **`CubeFrameAnalyzer` (Zero-Allocation YUV_420_888 Sampler)**
   - Throttled to ~12–15 Hz (`>= 66ms` spacing) on a background single-thread executor inside `CameraTimerViewModel.onCameraFrame(ImageProxy)`.
   - Reuses fixed `FloatArray`/`IntArray` buffers for:
     - A 12×12 luminance & YCbCr skin-ratio grid for invisible hand-motion/occlusion estimation.
     - A centered 3×3 block-averaged front-face sticker sample passed to `StickerColorClassifier.classifyRgb`.
   - Never copies, uploads, or stores raw video frames.

2. **`HandMotionTracker` & `NativeOpticalHandMotionTracker`**
   - Pure-Kotlin, offline CPU estimation of left/right hand motion energy, cube-region occlusion ratio, holding-only state, and global border camera shake.
   - `MediaPipeAssetStatus.isTaskAssetPresent(context)` honestly checks for optional `app/src/main/assets/hand_landmarker.task` without silently downloading models or faking landmarks.

3. **`TemporalStickerSmoother` & `PhysicalCubeMoveRecognizer`**
   - Rolling 4-frame majority-vote smoother rejects single-frame glare outliers.
   - Distinguishes:
     - **Face turns** (`R/L/U/D/F/B` incl. prime & double)
     - **Whole-cube rotations** (`x/y/z` incl. prime & double)
     - **Non-turn events**: `HOLDING`, `REPOSITIONING`, `HAND_MOTION_ONLY`, `OCCLUSION`, `CAMERA_SHAKE`, `LIGHTING_CHANGE`, `CUBE_OUT_OF_FRAME`
   - Simulates every valid outer turn and whole-cube rotation against the authoritative `CubeState`.
   - **No silent guessing:** If confidence is below threshold, multiple moves match the same front face, or no valid turn explains the observed change, emits `RecognitionOutput.NeedsCorrection` while preserving the last verified `CubeState` until the user selects **Confirm**, **Correct** (alternatives or manual move), or **Skip**.

4. **`LiveSolveAnalyzer`**
   - Detects CFOP stages (`Cross`, `F2L`, `OLL`, `PLL`, `Solved`) **strictly** via `CubeGoalEvaluator` on verified `CubeState` transitions — never by elapsed time.
   - Detects pauses `>= 750ms`, computes overall + 2s rolling peak TPS, compares Cross length against `CrossSolverEngine.findOptimalCross(start).size`, and marks solves `isVerifiedSolved = true` **only** when `startingStateValid && finalState.isSolved()`.

5. **Persistence & Privacy (`CameraSolveRepository` + `SolveRepository`)**
   - Saves **metadata-only JSON** (moves, timestamps, stage splits, pauses, suggestions, optimal ref) in DataStore `swift_cube_camera_solves` (capped at 100 entries).
   - Saves the solve record to Room `SolveRepository` (`NONE` penalty for verified solves, `DNF` for unverified stopped-early solves).
   - **Raw camera video is never written to disk or uploaded.**
   - In-screen Privacy Notice dialog discloses offline local-only processing and metadata storage.

---

## 4. APK Update Signing Conflict Diagnosis

- **Root Cause Identified:**
  - `applicationId` remains fixed at `com.stardevs.swiftcube`.
  - Local AI Studio builds sign with the workspace `/debug.keystore` (`androiddebugkey`, PKCS12, SHA-256 `E4:3E:7E:1E:29:40:B1:36:AB:D2:E6:18:5C:0D:7B:2D:4F:4F:93:AA:4A:0D:EF:E8:68:02:82:14:44:A2:7E:EB`).
  - Previously (and whenever `./debug.keystore` is absent on a clean runner), `.github/workflows/android.yml` generated a **fresh random ephemeral `debug.keystore`** via `keytool -genkeypair`.
  - Android refuses to install an update over an existing app with the same `applicationId` signed by a different certificate — even when `versionCode` is higher (`9 > 8`).
- **Resolution & Safe Guidance:**
  - Configure persistent signing secrets (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`) in GitHub Actions so all builds share one stable certificate.
  - Added an explicit `APK Update Signing Warning` to the CI `$GITHUB_STEP_SUMMARY` whenever an ephemeral debug key is generated.
  - Before installing a build signed with a different key over an existing installation, users should export a JSON backup from **Timer Settings** so solve history is never lost. Never commit keystores to Git.

---

## 5. Known Hardware & Verification Limitations

- Real physical camera optics, lighting variance, high-TPS finger-trick blur, and on-device CPU/FPS profiling require physical Android hardware and are **not** executed in this headless container (no ADB/emulator).
- Opposite-face (`B`) turns are physically invisible from a single fixed front camera angle without cube rotation or dual-angle capture; ambiguous front-face transitions trigger recovery rather than guessing.
