# SWIFT CUBE — Architecture Documentation

## Stack

- **Language**: Kotlin (`2.4.21`)
- **UI**: Jetpack Compose (`Compose BOM 2026.06.01`) + Material 3
- **Navigation**: `androidx.navigation:navigation-compose` (`2.8.9`) + state-driven `SwiftCubeRootRouter`
- **Preferences**: `androidx.datastore:datastore-preferences` (`1.1.7`) — separate stores for core prefs, timer settings, global app theme (`swift_cube_app_theme`), assistant history (`swift_cube_assistant`), and 3D playground (`swift_cube_playground`)
- **Local database**: `androidx.room:room-runtime` & `room-ktx` (`2.7.0`) via KSP (`2.3.14`)
- **Scramble engine**: `org.worldcubeassociation.tnoodle:lib-scrambles` (`0.19.2`, GPL-3.0) with `TnoodleSecureRandomProvider` Android compatibility bridge
- **Testing**: JUnit 4, Robolectric (`4.16.1`, SDK 36), Compose UI Test
- **Build**: AGP `9.1.1`, `compileSdk 37`, `targetSdk 37`, `minSdk 24`

## Identity & Versioning

- `applicationId`: `com.stardevs.swiftcube`
- `namespace`: `com.example` (kept unchanged so generated `R`/`BuildConfig` and paths remain stable)
- `versionCode`: `5` (incremented past prior workspace builds `1`, `2`, `3`, and `4`)
- `versionName`: `"1.0-ap-0.3-testing"`
- `BuildConfig.DISPLAY_VERSION`: `"V1-AP-0.3 Testing"`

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

## Package Layout

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host wiring live global AppThemeConfig + ViewModels
├── SwiftCubeApplication.kt          # Installs TNoodle SecureRandom bridge & AppContainer
├── assistant/
│   ├── AssistantModels.kt           # AssistantProvider contract, message, action, real context snapshot
│   ├── OfflineSpeedcubingAssistantProvider.kt # Honest Offline Help Mode provider
│   ├── AssistantRepository.kt       # DataStore bounded conversation history (<= 120 messages)
│   ├── AssistantViewModel.kt        # Chat state & provider orchestration
│   └── AssistantScreen.kt           # Offline badge, real shortcuts, copy, clear confirm, quick prefs
├── auth/
│   ├── AuthModels.kt                # SessionMode, AppFlowState, GoogleIdentity, GoogleSelectionResult
│   ├── AuthRepository.kt            # AuthRepository contract + honest UnconfiguredAuthRepository
│   └── AuthValidators.kt            # Pure Kotlin email, username (<=8), password (8-16) & strength
├── core/
│   ├── AppContainer.kt              # Manual DI (prefs, auth, timer, theme, assistant, playground, scramble, backup)
│   ├── AppVersion.kt                # BuildConfig-backed version metadata
│   └── PreferencesRepository.kt     # DataStore (themeMode, onboarding, sessionMode, language, defaults)
├── playground/
│   ├── PlaygroundModels.kt          # Appearance config, 5 built-in presets, JSON import/export, SavedAlgorithm
│   ├── MoveHistoryController.kt     # Single-source-of-truth undo/redo/jump/branch timeline
│   ├── PlaygroundPreferencesRepository.kt # DataStore persistence + Photo Picker private image copy
│   ├── InteractiveCube3D.kt         # Animated slice-turn 3D Canvas cube, lighting, shadows, Orbit/Turn + 2D net
│   ├── PlaygroundViewModel.kt       # Engine, scramble playback, algorithms, history & presets state
│   ├── PlaygroundScreen.kt          # Adaptive Playground screen (side-by-side wide / stacked phone)
│   ├── PlaygroundWorkspaceTabs.kt   # Moves, Scramble, Algorithms & History workspace tabs
│   └── CubeAppearanceScreen.kt      # Dedicated cube personalization & preset manager with live 3D preview
├── model/
│   ├── AppDestination.kt            # 15-module registry + timer/theme/assistant routes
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
│   │   ├── CubeStateEngine.kt       # Exact NxN cube model (2x2-7x7, wide, slices) + unsupported flags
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

## Release Pipeline Policy

- Preserve `signingConfigs.release` and `signingConfigs.debugConfig` in `app/build.gradle.kts`.
- Supply `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` via environment secrets for distributable release builds.
- Never commit `.jks` files, `debug.keystore.base64`, `.env`, or credentials to version control.
