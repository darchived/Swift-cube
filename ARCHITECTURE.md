# SWIFT CUBE — Architecture Documentation

## Stack

- **Language**: Kotlin (`2.4.21`)
- **UI**: Jetpack Compose (`Compose BOM 2026.06.01`) + Material 3
- **Navigation**: `androidx.navigation:navigation-compose` (`2.8.9`) + state-driven `SwiftCubeRootRouter`
- **Preferences**: `androidx.datastore:datastore-preferences` (`1.1.7`) — separate stores for core prefs, timer settings, global app theme (`swift_cube_app_theme`), assistant history (`swift_cube_assistant`), 3D playground (`swift_cube_playground`), solver (`swift_cube_solver`), Method Book progress (`swift_cube_method_book`), and Training Lab (`swift_cube_training`)
- **Local database**: `androidx.room:room-runtime` & `room-ktx` (`2.7.0`) via KSP (`2.3.14`)
- **Scramble & 3×3 Solve engine**: `org.worldcubeassociation.tnoodle:lib-scrambles` (`0.19.2`, GPL-3.0, includes `cs.min2phase.Search`) with `TnoodleSecureRandomProvider`
- **Camera**: `androidx.camera:camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view` (`1.5.0`)
- **Testing**: JUnit 4, Robolectric (`4.16.1`, SDK 36), Compose UI Test
- **Build**: AGP `9.1.1`, `compileSdk 37`, `targetSdk 37`, `minSdk 24`

## Identity & Versioning

- `applicationId`: `com.stardevs.swiftcube`
- `namespace`: `com.example` (kept unchanged so generated `R`/`BuildConfig` and paths remain stable)
- `versionCode`: `8` (monotonic progression from Phase 5 `7`; supports optional `CI_VERSION_CODE` override bounded `< 2_100_000_000`)
- `versionName`: `"1.0-ap-0.6-testing"` (supports optional `CI_VERSION_NAME` override)
- `BuildConfig.DISPLAY_VERSION`: `"V1-AP-0.6 Testing"` (supports optional `CI_DISPLAY_VERSION` override)

## First-Launch & Auth Flow Architecture

```text
Loading
  ├── onboardingCompleted == false
  │     ├── FirstLaunch  -> WelcomeScreen
  │     └── Onboarding   -> OnboardingScreen (8-step interactive tour)
  │                         (Complete / Skip ALWAYS -> AuthenticationEntry)
  └── onboardingCompleted == true
        ├── authRepository.currentUser() != null -> Authenticated(profile) -> Dashboard
        ├── sessionMode == GUEST                 -> Guest                  -> Dashboard (local)
        └── otherwise (LOGGED_OUT / unverified)  -> AuthenticationEntry
                                                      ├── SignInScreen
                                                      │     ├── ForgotPasswordScreen (username -> honest recovery instructions)
                                                      │     └── Google Account Selection -> GoogleRegistrationScreen (new accounts)
                                                      ├── SignUpScreen (4 steps -> ActivationLinkScreen)
                                                      └── Continue as Guest -> Guest Dashboard
```

## Method Book Mastery & Stage Engine (Phase 5)

```text
Stage A (Watch & Understand) ──> LEARNING
        │
        ▼ (execute every move physically on 3D cube / controls)
Stage B (Guided Practice)    ──> PRACTICING
        │
        ▼ (solve >= 2 distinct challenge variants without demo)
Stage C (Independent Challenge) ──> DEMONSTRATING_UNDERSTANDING
        │
        ├── Fail Understanding Quiz (< 100%) ──> NEEDS_REVIEW
        ▼ Pass Understanding Check (100%)
Stage D (Understanding Check)   ──> MASTERED (only when Stage B + >= 2 Stage C variants + Stage D all met)
```

## Package Layout

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host wiring live global AppThemeConfig + ViewModels
├── SwiftCubeApplication.kt          # Installs TNoodle SecureRandom bridge & AppContainer
├── assistant/
│   ├── AssistantModels.kt           # AssistantProvider contract + Timer/Playground/Solver/MethodBook snapshot
│   ├── OfflineSpeedcubingAssistantProvider.kt # Honest Offline Help Mode + Zero-Spoiler Challenge Coach
│   ├── AssistantRepository.kt       # DataStore bounded conversation history (<= 120 messages)
│   ├── AssistantViewModel.kt        # Chat state & provider orchestration
│   └── AssistantScreen.kt           # Offline badge, real shortcuts, copy, clear confirm, quick prefs
├── auth/
│   ├── AuthModels.kt                # SessionMode, AppFlowState, GoogleIdentity, GoogleSelectionResult
│   ├── AuthRepository.kt            # AuthRepository contract + honest UnconfiguredAuthRepository
│   └── AuthValidators.kt            # Pure Kotlin email, username (<=8), password (8-16) & strength
├── core/
│   ├── AppContainer.kt              # Manual DI (prefs, auth, timer, theme, assistant, playground, solver, methodBook, scramble, backup)
│   ├── AppVersion.kt                # BuildConfig-backed version metadata
│   └── PreferencesRepository.kt     # DataStore (themeMode, onboarding, sessionMode, language, defaults)
├── methodbook/
│   ├── MethodBookModels.kt          # Methods, 4 stages, MasteryStatus, LessonProgressRecord, JSON persistence
│   ├── CubeGoalEvaluator.kt         # Mathematical state evaluators (Cross, Layer 1, F2L, OLL, Roux/Petrus blocks, EO, Ortega)
│   ├── MethodBookCatalog.kt         # 6 methods, 19 4-stage lessons, 21 verified algorithms, 6 mixed challenges, 8 achievements
│   ├── MethodBookPreferencesRepository.kt # DataStore persistence (swift_cube_method_book)
│   ├── MethodBookViewModel.kt       # Stage A/B/C/D state machine, Before/After, wrong-move undo, hints, quiz, achievements
│   ├── MethodBookScreen.kt          # Top-level Method Book hub (Methods, Algorithms, Challenges & Stats)
│   ├── MethodBookMethodsTab.kt      # Method selector, honest scope notes, mastery bars, review alerts, lesson cards
│   ├── MethodBookLessonScreen.kt    # Adaptive split/stacked 3D/2D viewport, Orbit/Turn toggle, Playground handoff
│   ├── MethodBookLessonStagesUi.kt  # Stage A Watch, Stage B Guided, Stage C Independent, Stage D Check UI
│   ├── MethodBookAlgorithmsTab.kt   # Algorithm search, method/stage/favorites filters, detail 3D demo & move practice
│   └── MethodBookChallengesStatsTab.kt # Optional Daily Challenge, personal stats, Mixed Challenges, Achievements, History
├── playground/
│   ├── Cube3DRenderEngine.kt        # Precomputed CubeMeshTemplate, CubeAppearanceCache & pooled CubeRenderFrameBuffer
│   ├── Cube3DRenderBenchmark.kt     # Before-vs-after CPU pipeline benchmark across 2×2–7×7
│   ├── PlaygroundModels.kt          # Appearance config, 5 built-in presets, JSON import/export, SavedAlgorithm
│   ├── MoveHistoryController.kt     # Single-source-of-truth undo/redo/jump/branch timeline
│   ├── PlaygroundPreferencesRepository.kt # DataStore persistence + Photo Picker private image copy
│   ├── InteractiveCube3D.kt         # Vsync Animatable slice-turn 3D Canvas cube, draw-phase orbit/zoom + 2D net
│   ├── PlaygroundViewModel.kt       # Engine, scramble playback, algorithms, history & presets state
│   ├── PlaygroundScreen.kt          # Adaptive Playground screen + Send-to-Solver shortcut
│   ├── PlaygroundWorkspaceTabs.kt   # Moves, Scramble, Algorithms & History workspace tabs
│   └── CubeAppearanceScreen.kt      # Dedicated cube personalization & preset manager with live 3D preview
├── solver/
│   ├── SolverModels.kt              # SolverTab, DetailedValidationResult, SolveResult, MoveExplanation, SavedSolution
│   ├── CubeValidator.kt             # Mathematical cube validation (counts, centers, pieces, twist, flip, parity, min2phase)
│   ├── TwoByTwoSolverEngine.kt      # Pure-Kotlin optimal 2×2 BFS solver (<= 11 HTM)
│   ├── SwiftCubeSolverEngine.kt     # Unified 2×2/3×3 solver orchestrator + mandatory move-by-move verification
│   ├── StickerColorClassifier.kt    # Pure-Kotlin HSV RGB color classifier, uncertainty flags & lighting hints
│   ├── SolverPreferencesRepository.kt # DataStore persistence for saved solutions, explanation mode, playback speed
│   ├── SolverViewModel.kt           # Input, Playground/Scramble import, scan capture, async solve, playback, CRUD
│   ├── SolverManualInputTab.kt      # Validation banner, U R F D L B tabs, N×N sticker painter & color count palette
│   ├── CameraScannerTab.kt          # Runtime CAMERA request, CameraX Preview + ImageAnalysis sampling & '?' correction
│   ├── SolverPlaybackAndHistoryTabs.kt # Step playback, Beginner/Concise tips, clickable move chips, Saved history
│   └── SolverScreen.kt              # Adaptive Solver workspace (wide split / phone stacked) + 3D/2D face highlighting
├── training/
│   ├── TrainingModels.kt            # Tabs, difficulties, goals, TrainingSessionRecord, CasePracticeStat, analytics models
│   ├── CrossSolverEngine.kt         # Precomputed 331,776-state BFS exact optimal 3×3 Cross solver (<= 8 HTM)
│   ├── TrainingCatalog.kt           # Verified F2L, OLL, PLL cases & built-in execution drills
│   ├── TrainingPreferencesRepository.kt # Isolated DataStore persistence (swift_cube_training)
│   ├── TrainingStatsAndPlanEngine.kt # Honest analytics (Timer Room + Training + Method Book) & adaptive plan engine
│   ├── TrainingUiState.kt           # Unified immutable state across Dashboard, Cross, F2L, OLL/PLL, Execution, Inspection, Stats
│   ├── TrainingViewModel.kt         # Interactive drill engines, inspection countdown, move checks, isolation from Timer DB
│   ├── TrainingSharedComponents.kt  # Adaptive split/stacked viewport, move pad, progressive hints
│   ├── TrainingScreen.kt            # Training & Performance Lab shell + BackHandler
│   ├── TrainingDashboardTab.kt      # Today's summary, goals editor, real Timer PBs, weak areas, recommendations, history
│   ├── CrossTrainerTab.kt           # Difficulty/TNoodle Cross scrambles, optimal move comparison, Inspect->Plan->Execute
│   ├── F2lAndLastLayerTabs.kt       # F2L & OLL/PLL Recognition Quiz, Watch & Learn, Practice, Challenge modes
│   ├── ExecutionAndInspectionTabs.kt # Multi-round Algorithm Execution Lab & configurable Inspection/Planning Trainer
│   └── TrainingAnalyticsTab.kt      # Breakdown, adaptive tier card & Canvas accuracy trend chart
├── model/
│   ├── AppDestination.kt            # 15-module registry + timer/theme/assistant/playground/solver/method_book/training routes
│   ├── CubingDefaults.kt            # Event/method preference options
│   └── ThemeMode.kt                 # LIGHT, DARK, SYSTEM enum
├── personalization/
│   ├── AppThemeConfig.kt            # Global theme model + PersonalizationSlotRegistry
│   ├── AppThemePreset.kt            # 5 built-in themes + swift_cube_theme_v1 JSON import/export
│   ├── AppThemePreferencesRepository.kt # DataStore + private Photo Picker image copy
│   ├── AppBackgroundHost.kt         # Live global solid/gradient/image background layer
│   ├── ThemeViewModel.kt            # Live theme state + preset CRUD
│   ├── ThemeEditorControls.kt       # Accessible >=48.dp swatches, sliders, switches, chips
│   └── ThemeEditorScreen.kt         # 7-tab live global theme editor
├── timer/
│   ├── cube/
│   │   ├── CubeStateEngine.kt       # Exact NxN cube model (2x2-7x7, wide, slices, facelets, sticker mutation)
│   │   └── ScrambleVisualizer.kt    # 2D cross net & touch-rotatable back-face-culled 3D preview
│   ├── data/                        # Room DB, DAOs, repositories, BackupManager, TimerPreferences
│   ├── engine/                      # Monotonic TimerEngine (+ resetToIdle for Undo)
│   ├── model/                       # CubeEvent, SolvePenalty, TimerStats, TimerSettings, TimerPreset
│   ├── scramble/                    # ScrambleService + TnoodleSecureRandomProvider
│   └── ui/                          # TimerScreen, TimerMenuSheet, TimerDisplayCanvas, History/Stats, Settings, Customize
└── ui/
    ├── AppViewModel.kt              # Unified AppFlowState state machine + Auth actions
    ├── auth/                        # Welcome/AuthEntry/SignIn/SignUp/ForgotPassword/GoogleRegistration/ActivationLink
    ├── components/                  # Monochrome Canvas mark & hairline UI primitives
    ├── navigation/                  # SwiftCubeRootRouter + SwiftCubeNavHost
    ├── onboarding/                  # WelcomeScreen + 8-step OnboardingScreen
    ├── screens/                     # HomeScreen, HubScreens, ModuleStatusScreen, SettingsScreen
    └── theme/                       # SwiftCubeTheme supporting live AppThemeConfig overrides
```

## CI/CD & Release Pipeline Policy

- Automated pipeline: `.github/workflows/android.yml` (`GITHUB_ACTIONS_SETUP.md`).
- Preserve `signingConfigs.release` and `signingConfigs.debugConfig` in `app/build.gradle.kts`.
- Supply `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` via GitHub Actions secrets for signed release APKs (CI sets `KEYSTORE_PATH` dynamically inside runner temp and cleans up immediately).
- Never commit `.jks` files, `debug.keystore.base64`, `.env`, or credentials to version control.
