# SWIFT CUBE — Architecture Documentation

## Stack

- **Language**: Kotlin (`2.4.21`)
- **UI**: Jetpack Compose (`Compose BOM 2026.06.01`) + Material 3
- **Navigation**: `androidx.navigation:navigation-compose` (`2.8.9`) + state-driven `SwiftCubeRootRouter`
- **Preferences**: `androidx.datastore:datastore-preferences` (`1.1.7`)
- **Local database (existing timer module)**: `androidx.room:room-runtime` & `room-ktx` (`2.7.0`) via KSP (`2.3.14`)
- **Scramble engine (existing timer module)**: `org.worldcubeassociation.tnoodle:lib-scrambles` (`0.19.2`, GPL-3.0) with `TnoodleSecureRandomProvider` Android compatibility bridge
- **Testing**: JUnit 4, Robolectric (`4.16.1`, SDK 36), Compose UI Test
- **Build**: AGP `9.1.1`, `compileSdk 37`, `targetSdk 37`, `minSdk 24`

## Identity & Versioning

- `applicationId`: `com.stardevs.swiftcube`
- `namespace`: `com.example` (kept unchanged so generated `R`/`BuildConfig` and paths remain stable)
- `versionCode`: `3` (Phase 1 Completion Correction, incremented past prior workspace build `2`)
- `versionName`: `"1.0-ap-0.1.1-testing"`
- `BuildConfig.DISPLAY_VERSION`: `"V1-AP-0.1.1 Testing"`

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
                                                      │     └── ForgotPasswordScreen
                                                      ├── SignUpScreen (4 steps)
                                                      │     └── ActivationLinkScreen
                                                      └── Continue as Guest -> Guest Dashboard
```

- **Replay onboarding from Settings** uses `AppFlowState.Onboarding(isReplay = true)` and returns directly to the user's current active session (Guest/Authenticated) when completed or skipped.
- **Unverified auth protection**: `DataStorePreferencesRepository.setSessionMode(SessionMode.AUTHENTICATED)` refuses to persist an unverified authenticated flag locally, and `AppViewModel` always checks `AuthRepository.currentUser()` before entering `AppFlowState.Authenticated`.
- **Zero plaintext secrets**: No passwords, session tokens, or private keys are stored in DataStore or local preferences.

## Package Layout

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host rendering SwiftCubeRootRouter
├── SwiftCubeApplication.kt          # Installs TNoodle SecureRandom bridge & AppContainer
├── auth/
│   ├── AuthModels.kt                # SessionMode, AppFlowState, AccountProfile, languages, hooks
│   ├── AuthRepository.kt            # AuthRepository contract + honest UnconfiguredAuthRepository
│   └── AuthValidators.kt            # Pure Kotlin email, username (<=8), password (8-16) & strength
├── core/
│   ├── AppContainer.kt              # Manual DI (preferences, auth, timer, scramble, backup)
│   ├── AppVersion.kt                # BuildConfig-backed version metadata
│   └── PreferencesRepository.kt     # DataStore (theme, onboarding, sessionMode, language, defaults)
├── model/
│   ├── AppDestination.kt            # 15-module platform registry & routes
│   ├── CubingDefaults.kt            # Event/method preference options
│   └── ThemeMode.kt                 # LIGHT, DARK, SYSTEM enum
├── timer/                           # Preserved existing Precision Timer & TNoodle modules
└── ui/
    ├── AppViewModel.kt              # Unified AppFlowState state machine + Auth actions
    ├── auth/
    │   ├── AuthSharedComponents.kt  # Scaffold, honest backend notice, banners, password field
    │   ├── AuthEntryScreen.kt       # Sign In, Create Account, Continue as Guest
    │   ├── SignInScreen.kt          # Email/password, Forgot Password, Google option
    │   ├── SignUpScreen.kt          # 4-step registration (Email -> Language -> Username -> Password)
    │   └── ForgotPasswordScreen.kt  # ForgotPasswordScreen + ActivationLinkScreen
    ├── components/
    │   └── SwiftCubeComponents.kt   # Monochrome Canvas mark & hairline UI primitives
    ├── navigation/
    │   ├── SwiftCubeRootRouter.kt   # Top-level AppFlowState router
    │   └── SwiftCubeNavHost.kt      # Adaptive NavigationBar / NavigationRail + NavHost
    ├── onboarding/
    │   ├── WelcomeScreen.kt         # Dedicated first-launch Welcome screen
    │   └── OnboardingScreen.kt      # 8-step interactive tour covering all 13 requested areas
    ├── screens/
    │   ├── HomeScreen.kt            # Monochrome dashboard with honest guest/empty states
    │   ├── HubScreens.kt            # Play, Learn, Social hubs + 15-module Roadmap
    │   ├── ModuleStatusScreen.kt    # Honest development-status screen
    │   └── SettingsScreen.kt        # Account status/entry, theme, defaults, replay, build info
    └── theme/                       # Monochrome Color, Spacing, Theme (dynamicColor=false), Type
```

## Release Pipeline Policy

- Preserve `signingConfigs.release` and `signingConfigs.debugConfig` in `app/build.gradle.kts`.
- Supply `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` via environment secrets for distributable release builds.
- Never commit `.jks` files, `debug.keystore.base64`, `.env`, or credentials to version control.
