# Reference Material Analysis — SWIFT Timer / SWIFT CUBE

- **Developer:** ST3RLIGHT / ST3RLIGHT TEAM
- **Reviewed Materials:** 3 reference MP4 recordings + 1 screenshot supplied in `/public/assets/aistudio/`
- **Methodology:** Every MP4 was inspected frame-by-frame via `ffmpeg` storyboard grids and viewed directly. Facts directly visible in the footage are separated from engineering hypotheses.

---

## 1. Video-by-Video Analysis

### 1.1 `video_20261227_182233_5a782e4b.mp4` (`6.066s`, `480×1064`, 30 fps, 1.79 MB)
- **Observed behavior:**
  - Feature demonstrated: Active landscape Auto Track / AR solve screen.
  - Background: Full-bleed **animated live video wallpaper** (anime eyes/flowers) — **no raw camera feed is visible** on screen.
  - Left side: Large bold white tabular timer digits advancing live (`2.62 → 3.21 → 3.91 → 4.57 → 5.23 → 5.99 → 6.69 → 7.39 → 7.95`).
  - Center/Right side: Large floating transparent 3D cube rotating and changing sticker states in real time as the user turns layers in front of the phone.
  - Controls visible: Zero dark bars, zero bottom button dock, zero camera PIP window during active solve.
  - Animations: Smooth cube orientation and layer changes floating directly over the bright wallpaper.
- **Engineering hypothesis:**
  - The visual polish and zero-latency 360° state updates under dim lighting and rapid hand blur could come from either a **Bluetooth smart cube** or a specialized computer-vision/neural tracker. Observed pixels alone cannot prove whether a BLE cube or pure optical CV produced the state updates.

### 1.2 `video_20261227_182526_20c30556.mp4` (`3.534s`, `480×1064`, 30 fps, 1.01 MB)
- **Observed behavior:**
  - Feature demonstrated: Post-solve / idle result state after stopping at `9.45`.
  - Background: Same full-bleed animated wallpaper; zero raw camera feed.
  - Top bar: Tiny top-left red wordmark, top-center scramble strip (`B2 U2 L U F U2 ...`), tiny top-right menu icon, small vertical left-edge quick-icon pill.
  - Center: Giant bold white `9.45` with tiny `OK / +2 / DNF / HIDE` pills directly above.
  - Left side: Smaller tilted floating 3D cube **continuing to rotate smoothly in real time** to follow the user turning the solved cube through green, yellow, red, blue, and white faces.
- **Engineering hypothesis:**
  - Post-solve tracking keeps pose estimation active while the timer is stopped, smoothly shrinking and sliding the 3D cube to the left side while centering the result and penalty controls.

### 1.3 `video_20261227_183024_9f99c81a.mp4` (`4.899s`, `480×1064`, 30 fps, 1.41 MB)
- **Observed behavior:**
  - Feature demonstrated: Solve finish & auto-stop transition (`26.09 → 26.79 → 27.43 → 28.11 → 28.14`).
  - Active phase (`26.09`–`28.11`): Large white timer digits on the **left**, large floating live 3D cube on the **right**.
  - Completion (`28.14`): Timer stops automatically when solved; the 3D cube smoothly moves/shrinks to the **left**, the `28.14` result centers, and the top scramble strip + `OK / +2 / DNF / HIDE` pills appear above the digits.
- **Engineering hypothesis:**
  - Auto-stop triggers when the tracked deterministic cube state reaches a solved permutation.

### 1.4 `Screenshot_20261228_123142_f2c107e5.jpg` (User Bug Report)
- **Observed behavior:**
  - Displayed a raw dark front/rear camera feed of a desk/ceiling instead of the user's personalized wallpaper.
  - Static 3D cube appeared on the left with `0.00` on the right; user reported tracking did not respond.
- **Root cause verified in codebase:**
  1. Default/non-scanning mode showed raw camera instead of honoring `WALLPAPER_BACKDROP`.
  2. `CameraTimerHudComponents.kt` created `analyzerExecutor` outside `DisposableEffect` and shut it down on dispose, causing `RejectedExecutionException` on camera re-bind.
  3. A hidden `1.dp` `PreviewView` stalled headless analysis on Android; replaced with headless `ImageAnalysis`-only binding when `hiddenMinimized = true`.
  4. `CubeFrameAnalyzer` used a horizontally stretched rectangular ROI on landscape screens instead of a square ROI derived from the logical short side.
  5. `cameraState` (`yawDeg = -34f, pitchDeg = 26f`) was never driven by live analyzed frames (`CubePoseTracker` was missing).

---

## 2. Derived Requirements

### 2.1 AR & Camera Requirements
1. Default `WALLPAPER_BACKDROP` keeps the user's personalized image/live video wallpaper pure and full-bleed while CameraX front-camera `ImageAnalysis` runs headlessly off the main thread.
2. Live camera preview is shown explicitly when the user launches **Scan 6 Faces**, opens **Camera PIP**, or chooses `CAMERA_LIVE` / `CAMERA_DARKENED`.
3. Active solve layout (`RUNNING` / `INSPECTION`): **large white timer digits on LEFT**, **large floating 3D cube on RIGHT**.
4. Idle / paused / post-solve layout (`SETUP`, `PAUSED`, `REPORT`, `SCRAMBLE_CHECK`): **smaller tilted 3D cube on LEFT**, **giant white timer digits centered/right**, with `OK / +2 / DNF / HIDE` pills directly above in `PAUSED` / `REPORT`.
5. Real-time pose following via `CubePoseTracker`: centroid parallax + hysteresis-filtered center sticker face orientation + occlusion/shake hold recovery + manual orbit yield cooldown.
6. Guided 6-face optical scanner (`F -> R -> B -> L -> U -> D`) with aspect-correct square 3×3 alignment grid, live RGB/color preview dots, editable cells (tap to cycle color), lighting hints, and confidence/stability feedback.
7. **Honest hardware limitation disclosure:** A single front-facing phone camera **cannot physically observe the occluded rear (`B`) face simultaneously** and cannot match a BLE smart cube's exact 360° Hall-effect encoder accuracy in dark rooms or heavy motion blur without rotation or manual/scan calibration.

### 2.2 Personalization Requirements
- Preserve full personalized wallpaper host (`AppBackgroundHost`: solid, image, lossless live video wallpaper), HUD shape/fill/border styles, `Theme.kt` custom color overrides (fixed so `accentPreset` does not clobber custom `primaryColorHex`), and the 7-role RGB + Hex custom color designer (`UnlimitedCustomColorDesignerSection`).

### 2.3 Reference Analysis Deliverable Status
- [x] Video-by-video analysis (all 3 MP4s + bug-report screenshot)
- [x] ZIP/source inspection report (`ZIP_INSPECTION_REPORT.md`)
- [x] Feature inventory (included in `ZIP_INSPECTION_REPORT.md`)
- [x] Personalization requirements (Section 2.2 above)
- [x] AR requirements (Section 2.1 above)
- [x] Reusable source & asset inventory (`ZIP_INSPECTION_REPORT.md`)
- [x] Implementation plan (executed directly on disk)
- [x] Testing plan & results (`TEST_REPORT.md`)
