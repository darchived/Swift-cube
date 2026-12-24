# SWIFT CUBE — Project Status

**Current version:** `SWIFT CUBE V1-AP-0.1 Testing`  
**Gradle values:** `versionCode = 1` · `versionName = "1.0-ap-0.1-testing"`  
**Package ID (`applicationId`):** `com.stardevs.swiftcube` (Kotlin `namespace` remains `com.example` to keep generated `R`/`BuildConfig` and directory paths intact)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)  
**Current phase:** Phase 1 — Foundation and Design

---

## Completed in Phase 1

- **Brand & identity**: Updated `app_name` (`Swift Cube`), `rootProject.name`, `metadata.json`, `applicationId`, and `versionCode` / `versionName`. Created a monochrome geometric adaptive launcher icon with `#161616` background and density-specific PNG + circular PNG mipmaps (default `.webp` icons removed).
- **Monochrome design system**: Black, white, and neutral gray light/dark Material 3 color schemes with `dynamicColor = false` by default, restrained corner radii (`2.dp`–`10.dp`), hairline `1.dp` dividers, and bundled static Google Fonts (`Inter` + `JetBrains Mono` in `res/font/`).
- **Local preferences foundation**: DataStore-backed `PreferencesRepository` persisting theme mode (`Light` / `Dark` / `System`), onboarding completion, preferred event, and preferred method.
- **MVVM state management**: `AppViewModel` exposing `StateFlow<AppUiState>` collected lifecycle-safely via `collectAsStateWithLifecycle()`.
- **Onboarding flow**: 3-step monochrome setup flow (welcome, event/method defaults, appearance preview) with Skip, Back, Continue, Finish, and replay option in Settings.
- **Adaptive navigation shell**: `navigation-compose` shell switching automatically between `NavigationBar` (`< 600.dp`) and `NavigationRail` (`>= 600.dp`). Top-level tabs: `Home`, `Timer`, `Play`, `Learn`, `Settings`.
- **Complete 15-module architecture map**: Accessible routes for `Home`, `Timer`, `Scramble Generator`, `3D Playground`, `Solver`, `Method Book`, `Training`, `Statistics`, `Profile`, `Friends`, `Multiplayer`, `Community`, `Leaderboards`, `Achievements`, and `Settings`. Unimplemented modules display honest development-status screens with zero mock data or fake buttons.
- **Build hygiene**: Commented out unused template dependencies (`firebase-ai`, `firebase-bom`, App Check, Room, Retrofit/OkHttp/Moshi) to keep Phase 1 lean and fast to build. Preserved existing `signingConfigs`, `buildTypes`, Gradle wrapper, and plugin versions.
- **Unit & Robolectric tests**: Added `SwiftCubeFoundationTest` covering version metadata, module completeness, `ThemeMode` serialization, light/dark/system palette resolution, `AppViewModel` state transitions, onboarding + replay, portrait deep navigation/scrolling, landscape layout, and expanded tablet layout. Passed (`./gradlew :app:testDebugUnitTest` — 12/12 total tests across `SwiftCubeFoundationTest`, `ExampleRobolectricTest`, and `ExampleUnitTest`). Fixed a real UX issue caught during testing where onboarding retained scroll position between steps.
- **GitHub credential protection**: Hardened root `.gitignore` to exclude `debug.keystore.base64`, `*.jks`, `*.keystore`, `*.keystore.base64`, `*.p12`, `*.pfx`, `*.pepk`, and `key.properties` so signing credentials are never uploaded.

## Incomplete / Planned (Later Phases)

- **Phase 2 (`V1-AP-0.2 Testing`)**: Monotonic precision timer engine, authentic scramble generator, sessions, penalties (`+2`/`DNF`), Room local database, and live statistics.
- **Phase 3 (`V1-AP-0.3 Testing`)**: Interactive 3D Playground (real cube state model, turns, rotation, zoom, undo/redo, animation).
- **Phase 4 (`V1-AP-0.4 Testing`)**: Cube Solver (input, state validation, genuine solving engine, step-by-step playback).
- **Phase 5 (`V1-AP-0.5 Testing`)**: Method Book (Beginner, CFOP, Roux, ZZ, Petrus, verified algorithms, interactive demos).
- **Phase 6**: Training drills (OLL, PLL, F2L, Cross, recognition, custom sets).
- **Phase 7**: Firebase Auth (Google Sign-In + email/password), Cloud Firestore, Security Rules, App Check, sync, and guest-data merge.
- **Phase 8**: Profiles, full Settings expansion, export/import, logout, and reauthenticated account deletion.
- **Phase 9**: Friends, messaging, multiplayer battles, community, leaderboards, achievements, and clubs.
- **Phase 10–11**: Release signing pipeline, Web/PWA companion (separate repository), full QA, security audit, and Play Store preparation.

## Active vs. Deferred Dependencies

- **Active in Phase 1**: Compose BOM (`2026.06.01`), Material 3, Material Icons Core/Extended, Activity Compose, Core KTX, Lifecycle Runtime/ViewModel Compose, Navigation Compose (`2.8.9`), DataStore Preferences (`1.1.7`), Kotlin Coroutines.
- **Deferred (commented in `app/build.gradle.kts`)**: Room (`2.7.0`) for Phase 2; Retrofit/OkHttp/Moshi if remote APIs or JSON serialization are needed; Firebase BoM/Auth/Firestore/App Check/Credential Manager for Phase 7; `firebase-ai` (unused in Phase 1).

## Signing, Versioning & Play Protect Notes

- **Versioning rule**: Increment `versionCode` strictly on every release (`1, 2, 3, 4...`) and advance `versionName` (`1.0-ap-0.2-testing`, etc.) + `DISPLAY_VERSION` (`V1-AP-0.2 Testing`).
- **Release signing status**: No permanent release keystore is currently configured in this environment. The existing `signingConfigs.release` block reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from environment variables and remains untouched. **Preview builds in the cloud emulator use `debugConfig` — do not treat a debug build as a signed release APK.**
- **Generating a release keystore safely (owner action, outside Git)**:
  ```sh
  keytool -genkeypair -v -keystore swiftcube-release.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
  ```
  Store the `.jks` file and passwords outside the repository (e.g., encrypted secret storage / CI secrets).
- **Play Protect hygiene**: Zero sensitive permissions requested in `AndroidManifest.xml`, zero dynamic code loading, clean metadata (`Swift Cube`, <= 30 chars, no buzzwords/emojis), and consistent single-keystore signing once configured. Note: sideloaded APKs outside Google Play can still display a generic unrecognized-app prompt until distributed through Play Console or established signing reputation.

## Backup & Checkpoint Status

- **Git repository**: Not initialized in this workspace (`git status` reported no `.git` directory). Initialize Git and push to a private GitHub repository to create an external source-of-truth backup checkpoint.

## Known Issues & Environment Limitations

- **No physical device or ADB access in this agent environment**: UI verification was performed via Gradle compilation and Robolectric JVM Compose tests (`@Config(sdk = [36])`); manual verification on physical phone/tablet hardware and orientation checks on real devices remain pending owner review.
- **Release APK signing pending owner keystore**: Only debug compilation can run automatically in the container without `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD`.
- **Kotlin `namespace` kept as `com.example`**: Intentionally preserved to avoid unnecessary directory churn during Phase 1; `applicationId` is set to `com.stardevs.swiftcube`.

## Next Steps

- Review Phase 1 build in the streaming preview (phone & wide layouts, light/dark/system themes, onboarding, module map).
- Initialize Git + GitHub remote backup.
- Authorize **Phase 2 (`V1-AP-0.2 Testing`)** when ready to implement the monotonic precision timer, authentic scramble generator, Room storage, and live statistics.
