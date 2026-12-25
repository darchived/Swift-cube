# SWIFT CUBE — Project Status

**Current version:** `SWIFT CUBE V1-AP-0.1.1 Testing` (Phase 1 Completion Correction)  
**Gradle values:** `versionCode = 3` · `versionName = "1.0-ap-0.1.1-testing"`  
**Package ID (`applicationId`):** `com.stardevs.swiftcube` (Kotlin `namespace` remains `com.example`)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)  
**Current phase:** Phase 1 Correction — Complete First-Launch, Onboarding Tour, Authentication Entry & Guest Mode (awaiting owner review)

---

## Completed in Phase 1 Correction (`V1-AP-0.1.1 Testing`)

- **Dedicated Welcome screen** (`WelcomeScreen`): Branding, concise introduction, flow overview, and `Continue` button leading into the interactive tour.
- **Upgraded interactive onboarding tour** (`OnboardingScreen`): 8-step guided flow covering **all 13 requested areas** (`Home`, `Settings`, `Timer`, `Scramble Generator`, `3D Playground`, `Solver`, `Method Book`, `Training`, `Statistics`, `Profiles`, `Friends and Social`, `Multiplayer Battles`, `Community`) honestly with architectural previews, active/upcoming status tags, `Next`, `Previous`, `Skip Tour`, `Finish`, progress indicators, `BackHandler`, and event/method/theme setup.
- **Strict first-launch routing**: `Welcome → Onboarding → Authentication Entry → Sign In / Create Account / Guest → Dashboard`. Completing or skipping onboarding never opens the Dashboard directly for first-time or logged-out users. Replaying onboarding from Settings returns to the user's active session.
- **Dedicated Authentication Entry screen** (`AuthEntryScreen`): `Sign In`, `Create Account`, and `Continue as Guest` with honest backend-disconnected notice.
- **Sign In screen** (`SignInScreen`): Email, password (show/hide), Forgot Password, Google Sign-In option, inline validation, loading state, honest backend error handling, back navigation. Never fakes success or accepts arbitrary credentials.
- **Multi-step Sign Up screen** (`SignUpScreen`): Email → Language → Username (max 8 chars, allowed chars, reserved/inappropriate check, live counter) → Password (8–16 chars, no spaces, show/hide, strength meter) + Confirm password. Designed around expiring, single-use **email activation links** (no manual verification codes).
- **Forgot Password & Activation Link screens** (`ForgotPasswordScreen`, `ActivationLinkScreen`): Handles `PENDING`, `VERIFIED`, `ALREADY_VERIFIED`, `EXPIRED`, `INVALID`, and `ALREADY_USED` link states cleanly.
- **Authentication architecture & persistence separation**:
  - Explicit `AppFlowState` separating `Loading`, `FirstLaunch`, `Onboarding`, `AuthenticationEntry`, `SigningIn`, `Registering`, `ForgotPassword`, `EmailVerificationPending`, `Guest`, `Authenticated`, and `LoggedOut`.
  - `PreferencesRepository` separates `onboardingCompleted`, `sessionMode` (`LOGGED_OUT`/`GUEST`), and `preferredLanguage`. Never stores passwords, tokens, or an unverified `AUTHENTICATED` flag on disk.
  - `AuthRepository` interface with honest `UnconfiguredAuthRepository` default ready for Firebase Auth + Google Credential Manager drop-in in Phase 7.
  - `GuestDataMigrationHook` interface contract prepared for future guest-to-cloud merge without overwriting cloud records.
- **Guest Mode & Settings Account section**: Guests persist local session mode across restarts, access local tools, see honest guest status on Home & Settings, and can open `Sign In` / `Create Account` from Settings (returning safely to Dashboard on Back). Authenticated sessions display `Sign Out` when connected.
- **Verified tests**: `./gradlew :app:testDebugUnitTest` passed **29/29 tests** (`ExampleRobolectricTest`: 1, `ExampleUnitTest`: 1, `SwiftCubeFoundationTest`: 10, `SwiftCubePhase1AuthTest`: 7, `SwiftCubePhase2Test`: 10). `compile_applet` succeeded.

## Preserved Existing Work

- All Phase 1 monochrome identity, custom adaptive launcher icon, light/dark/system Material 3 themes (`dynamicColor = false`), bundled local fonts, adaptive `NavigationBar`/`NavigationRail`, and 15-module roadmap.
- Existing Phase 2 Timer & TNoodle scramble code (`com.example.timer.*`, including the Android `SUN` `SecureRandom` compatibility fix) was preserved intact; no new Phase 2+ features were started during this correction.

## Not Connected / Planned

- **Firebase Authentication, Google Sign-In (Credential Manager), and expiring email activation links**: Not provisioned in this build. Online auth actions transparently report that the backend is not connected yet.
- **Future phases**: 3D Playground (Phase 3), Solver (Phase 4), Method Book (Phase 5), Training (Phase 6), Firebase Auth/Firestore/Sync (Phase 7), Profiles & expanded Settings (Phase 8), Social/Battles/Community (Phase 9), release signing & distribution prep (Phases 10–11).

## Known Limitations

- **Debug preview APK only**: No permanent release keystore is configured in this environment. Output remains `app/build/outputs/apk/debug/app-debug.apk` (preserving AI Studio preview installer compatibility) with `versionCode = 3` and `versionName = "1.0-ap-0.1.1-testing"`.
- **TNoodle license (GPL-3.0)**: Existing dependency carried forward from prior work; review compliance before public distribution.
- **No physical device/ADB access**: Live Android ART rendering and touch/keyboard feel remain unverified on real hardware.
- **GitHub backup**: No remote Git push was executed by the agent (no `.git` repo initialized in this workspace).
