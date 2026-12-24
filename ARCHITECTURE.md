# SWIFT CUBE — Architecture Documentation

## Stack

- **Language**: Kotlin (`2.4.21`)
- **UI**: Jetpack Compose (`Compose BOM 2026.06.01`) + Material 3
- **Navigation**: `androidx.navigation:navigation-compose` (`2.8.9`)
- **Preferences**: `androidx.datastore:datastore-preferences` (`1.1.7`)
- **Testing**: JUnit 4, Robolectric (`4.16.1`, pinned to SDK 36), Compose UI Test
- **Build**: AGP `9.1.1`, `compileSdk 37`, `targetSdk 37`, `minSdk 24`

## Identity & Versioning

- `applicationId`: `com.stardevs.swiftcube`
- `namespace`: `com.example` (kept unchanged so generated `R`/`BuildConfig` and existing paths stay stable)
- `versionCode`: integer incremented on every release (`1` for Phase 1)
- `versionName`: `"1.0-ap-0.1-testing"`
- `BuildConfig.DISPLAY_VERSION`: `"V1-AP-0.1 Testing"`

`com.example.core.AppVersion` is the single runtime source of truth for version display inside the UI.

## Package Layout

```text
app/src/main/java/com/example/
├── MainActivity.kt              # Edge-to-edge host, dynamic bar contrast, onboarding gate
├── SwiftCubeApplication.kt      # Owns manual AppContainer singleton
├── core/
│   ├── AppContainer.kt          # Lightweight manual DI (no Hilt/Dagger overhead)
│   ├── AppVersion.kt            # BuildConfig-backed version metadata
│   └── PreferencesRepository.kt # DataStore persistence interface + implementation
├── model/
│   ├── AppDestination.kt        # Complete 15-module platform registry & routes
│   ├── CubingDefaults.kt        # Event/method preference options
│   └── ThemeMode.kt             # LIGHT, DARK, SYSTEM enum
└── ui/
    ├── AppViewModel.kt          # MVVM StateFlow combining preferences + replay flag
    ├── components/
    │   └── SwiftCubeComponents.kt # Monochrome Canvas brand mark & hairline UI primitives
    ├── navigation/
    │   └── SwiftCubeNavHost.kt  # Adaptive NavigationBar / NavigationRail + NavHost
    ├── onboarding/
    │   └── OnboardingScreen.kt  # 3-step setup flow with persistent save
    ├── screens/
    │   ├── HomeScreen.kt        # Swiss monochrome dashboard with honest empty states
    │   ├── HubScreens.kt        # Play, Learn, Social hubs + full 15-module Roadmap
    │   ├── ModuleStatusScreen.kt# Honest development-status view for planned modules
    │   └── SettingsScreen.kt    # Persistent theme/event/method, replay onboarding, build info
    └── theme/
        ├── Color.kt             # Neutral monochrome light & dark palettes
        ├── Spacing.kt           # 4dp/8dp grid & restrained corner radii
        ├── Theme.kt             # SwiftCubeTheme (dynamicColor = false by default)
        └── Type.kt              # Bundled Inter + JetBrains Mono typography
```

## Design System Rules

- Default identity uses **black, white, and neutral grays only**.
- `dynamicColor` defaults to `false` so Android 12+ wallpaper tinting does not override the brand palette.
- Elevation relies on crisp `1.dp` hairline borders (`outlineVariant`) instead of shadows or gradients.
- Typography pairs local static `Inter` (UI/display) with `JetBrains Mono` (version labels, indices, tabular numeric placeholders).
- All interactive controls maintain `>= 48.dp` minimum touch targets and accessibility labels (`contentDescription`).

## Adaptive Layout & State Preservation

- `SwiftCubeAppShell` uses `BoxWithConstraints` (not hardcoded display dimensions) to switch between bottom `NavigationBar` (`< 600.dp`) and side `NavigationRail` (`>= 600.dp`).
- Content columns constrain line width via `Modifier.widthIn(max = 840.dp)` and center horizontally on tablets/landscape.
- `enableEdgeToEdge()` works with `WindowInsets.statusBars`, `WindowInsets.navigationBars`, and `WindowInsets.safeDrawing`.
- Theme mode, onboarding state, and cubing defaults persist in DataStore; transient step selections use `rememberSaveable` so orientation changes never lose state.

## Data Persistence Roadmap

1. **Phase 1 (Active)**: `DataStore` preferences (theme mode, onboarding state, preferred event/method).
2. **Phase 2**: Add `Room` database with explicit schema migrations (no destructive fallbacks) for local guest sessions, solves, scrambles, and derived statistics.
3. **Phase 7**: Provision Firebase Auth (Google Sign-In via Credential Manager + email/password) and Cloud Firestore with Security Rules and App Check. Provide a clean guest-to-account merge path.

## Release Pipeline Policy

- Preserve `signingConfigs.release` and `signingConfigs.debugConfig` in `app/build.gradle.kts`.
- Supply `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` via environment secrets when building distributable release artifacts.
- Never commit `.jks` files or credentials to version control.
