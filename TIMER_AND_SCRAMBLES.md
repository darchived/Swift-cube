# Timer, Scrambles & Statistics Documentation

## 1. Timer Accuracy Architecture

- **Clock source**: `SystemClock.elapsedRealtimeNanos()` via `TimeSource` interface (never accumulates frame increments).
- **State machine**: `IDLE` → `INSPECTION` (optional) → `READY` → `RUNNING` → `STOPPED` → `SAVING` → `IDLE`.
- **Guards**:
  - Ignores duplicate press-down events while a pointer/key is already held.
  - Ignores stops within `100 ms` of start (prevents accidental double-tap stop).
  - Applies a `250 ms` post-stop lockout before re-arming `READY`.
- **Lifecycle safety**: `ON_PAUSE` during `READY` safely reverts to `IDLE`/`INSPECTION`. `ON_PAUSE` during `RUNNING` preserves `runStartNanos` so returning displays the true monotonic elapsed time.

## 2. Official Scramble Engine & License Notice

- **Library**: `org.worldcubeassociation.tnoodle:lib-scrambles:0.19.2` (Maven Central, official World Cube Association TNoodle scramble suite).
- **License**: **GNU General Public License v3.0 (GPL-3.0)**. Ensure compliance with GPL-3.0 source-availability obligations before distributing compiled builds publicly.
- **Bundled font licenses**: `Inter`, `JetBrains Mono`, `Roboto Mono`, `Space Grotesk`, `DM Sans`, and `IBM Plex Mono` are open-source Google Fonts bundled statically in `app/src/main/res/font/`.
- **Runtime-verified events (13 / 13 passed in `SwiftCubePhase2Test` on JVM/Robolectric)**:
  - `2×2×2` (`TWO`)
  - `3×3×3` (`THREE`)
  - `4×4×4` (`FOUR`)
  - `5×5×5` (`FIVE`)
  - `6×6×6` (`SIX`)
  - `7×7×7` (`SEVEN`)
  - `3×3×3 One-Handed` (`THREE`)
  - `3×3×3 Blindfolded` (`THREE_NI`)
  - `Pyraminx` (`PYRA`)
  - `Skewb` (`SKEWB`)
  - `Clock` (`CLOCK`)
  - `Megaminx` (`MEGA`)
  - `Square-1` (`SQ1`)
- Scrambles run on `Dispatchers.Default` off the UI thread. Any runtime failure returns `ScrambleResult.Unavailable` honestly instead of generating fake strings.

## 3. Statistics Calculation Rules

All statistics are calculated from immutable `rawTimeMs` + separate `SolvePenalty` (`NONE`, `PLUS_TWO`, `DNF`):
- **Effective duration**: `NONE` → `rawTimeMs`; `PLUS_TWO` → `rawTimeMs + 2000`; `DNF` → `null` (worst possible).
- **Mean of 3 (`Mo3`)**: Arithmetic mean of latest 3 solves. Any DNF makes Mo3 = DNF (`—`).
- **Trimmed Average (`Ao5`, `Ao12`, `Session Average`)**:
  - For `N <= 12`: drops `1` fastest and `1` slowest solve.
  - For `N > 12`: drops `ceil(N * 0.05)` from each end.
  - DNFs absorb worst drops first. If `dnfCount > trimCount`, average is DNF (`—`).
- **Improvement trend**: Compares mean of first 5 valid solves vs. latest 5 valid solves (requires `>= 10` solves). Negative delta = faster.

## 4. Background Image Privacy & Play Protect

- Uses the **zero-permission Android Photo Picker** (`ActivityResultContracts.PickVisualMedia`). No `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES` permissions are declared or requested.
- Selected images are downscaled (max `1600px`) and copied into app-private storage (`filesDir/timer_backgrounds/`) so they survive app restarts safely.

## 5. Scramble Cube-State Visualizer (2D & 3D)

- **Engine**: `CubeStateEngine.kt` applies exact sticker permutations for `2×2` through `7×7`, `3×3 OH`, and `3×3 BLD` (outer faces, wide turns `Uw`/`3Uw`/lowercase, and slices `M`/`E`/`S`).
- **Views**: `ScrambleDiagram2D` (unfolded cross net) and `ScramblePreview3D` (lightweight back-face-culled perspective projection with touch-drag rotation and reset button), accessible both inline on the Timer screen and inside the 3-line Timer Menu.
- **Honest non-cube handling**: `Pyraminx`, `Skewb`, `Megaminx`, `Square-1`, and `Clock` display an explicit unsupported notice instead of drawing fake cube diagrams. Full interactive 3D manipulation arrives in Phase 3.

## 6. Build & Release Signing

- Current debug preview APK: `app/build/outputs/apk/debug/app-debug.apk` (`versionCode = 4`, `versionName = "1.0-ap-0.2-testing"`, `DISPLAY_VERSION = "V1-AP-0.2 Testing"`, **debug-signed**).
- Gradle APK output path stays at `app/build/outputs/apk/debug/app-debug.apk` for AI Studio preview compatibility. Never treat the debug preview APK as a release-signed distributable.

