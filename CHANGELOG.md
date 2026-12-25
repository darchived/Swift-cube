# Changelog — SWIFT CUBE

## V1-AP-0.1.1 Testing (`versionCode = 3`, `versionName = "1.0-ap-0.1.1-testing"`) — Phase 1 Completion Correction

### Added
- **Dedicated Welcome screen** (`WelcomeScreen`) for first-time users with branding, intro, flow summary, and `Continue` button.
- **Upgraded 8-step interactive onboarding tour** (`OnboardingScreen`) introducing all 13 requested areas honestly (`Home`, `Settings`, `Timer`, `Scramble Generator`, `3D Playground`, `Solver`, `Method Book`, `Training`, `Statistics`, `Profiles`, `Friends and Social`, `Multiplayer Battles`, `Community`) with `Next`, `Previous`, `Skip Tour`, `Finish`, progress bars, `BackHandler`, architectural previews, and setup steps.
- **Authentication Entry screen** (`AuthEntryScreen`) offering `Sign In`, `Create Account`, and `Continue as Guest`.
- **Sign In screen** (`SignInScreen`) with email/password validation, show/hide toggle, Forgot Password, Google Sign-In option, loading state, honest backend error handling, and back navigation.
- **4-step Sign Up screen** (`SignUpScreen`): Email → Language → Username (max 8 chars, allowed chars, reserved/inappropriate checks) → Password (8–16 chars, no spaces, show/hide, strength indicator) & Confirm password, built around expiring single-use **email activation links** (no manual codes).
- **Forgot Password & Activation Link screens** (`ForgotPasswordScreen`, `ActivationLinkScreen`) supporting `PENDING`, `VERIFIED`, `ALREADY_VERIFIED`, `EXPIRED`, `INVALID`, and `ALREADY_USED` link statuses.
- **Auth architecture**: `AppFlowState`, `SessionMode`, `AccountProfile`, `AuthRepository` / `UnconfiguredAuthRepository`, `AuthValidators`, `GuestDataMigrationHook`, and `SwiftCubeRootRouter`.
- **Settings Account section**: Displays honest Guest/Authenticated session status, `Sign In` / `Create Account` entry for guests, and `Sign Out` when connected.
- **Automated tests**: Added `SwiftCubePhase1AuthTest` (7 test suites covering validation rules, first-launch routing, returning users, forged-session protection, unconnected backend honesty, activation link states, guest mode, Settings account entry, and portrait/landscape UI navigation).

### Changed
- First-launch flow strictly enforces `Welcome → Onboarding → Authentication Entry → Sign In / Create Account / Guest → Dashboard`.
- DataStore persists `onboardingCompleted`, `sessionMode`, and `preferredLanguage` separately; never stores passwords or unverified `AUTHENTICATED` flags.
- Preserved existing Phase 1 identity, themes, navigation, signing configs, `applicationId` (`com.stardevs.swiftcube`), and prior Phase 2 timer/scramble files intact without starting new Phase 2+ features.

---

## V1-AP-0.2 Testing (`versionCode = 2`, `versionName = "1.0-ap-0.2-testing"`) — Phase 2 (Prior Workspace Build)

- Added precision monotonic timer engine, WCA TNoodle scramble generator (with Android `SUN` `SecureRandom` compatibility bridge), Room persistence, statistics/charts, customization with live 1:1 preview & presets, keyboard shortcuts, and JSON backup/restore.

---

## V1-AP-0.1 Testing (`versionCode = 1`, `versionName = "1.0-ap-0.1-testing"`) — Phase 1 Initial Build

- Initial Android foundation, Swift Cube branding, custom monochrome adaptive launcher icon, `Inter` + `JetBrains Mono` bundled fonts, light/dark/system theme (`dynamicColor = false`), DataStore preferences, 3-step onboarding with replay, adaptive `NavigationBar`/`NavigationRail`, complete 15-module roadmap, `.gitignore` credential hardening, and initial Robolectric tests.
