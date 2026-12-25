# SWIFT CUBE — GitHub Actions Automated Builds & Releases

This document explains how `.github/workflows/android.yml` builds, tests, packages, and publishes SWIFT CUBE Android APKs automatically.

---

## 1. Workflow Triggers

| Event | Condition | Behavior |
|---|---|---|
| `push` | All branches | Runs `:app:testDebugUnitTest`, builds APK, uploads artifact |
| `push` | `main` branch only | Runs tests & build, then publishes a **GitHub Prerelease** with the APK attached |
| `pull_request` | Targeting `main` | Runs tests & build, uploads APK artifact (no release created) |
| `workflow_dispatch` | Manual run from GitHub Actions tab | Runs tests & build, uploads APK artifact |

---

## 2. Automated Versioning

`app/build.gradle.kts` reads optional CI environment overrides on top of the Phase 5 baseline (`versionCode = 7`, `versionName = "1.0-ap-0.5-testing"`, `DISPLAY_VERSION = "V1-AP-0.5 Testing"`):

- `CI_VERSION_CODE = 7 + github.run_number` (strictly monotonic, guarded below `2_100_000_000`)
- `CI_VERSION_NAME = "1.0-ap-0.5-testing.<run_number>"`
- `CI_DISPLAY_VERSION = "V1-AP-0.5 Testing #<run_number>"`

Local developer and AI Studio preview builds keep `versionCode = 7` (`V1-AP-0.5 Testing`) when those env vars are unset. The workflow validates built APK `output-metadata.json` (`applicationId`, `versionCode`, and `versionName`) before staging any artifact or release.

---

## 3. Toolchain, SDK & APK Releases

- **Java & Actions Runtime**: JDK 21 (Temurin) with Node 24-compatible GitHub Actions (`actions/checkout@v6`, `actions/setup-java@v5`, `android-actions/setup-android@v4`, `gradle/actions/setup-gradle@v6`, `actions/upload-artifact@v6`, `actions/download-artifact@v7`).
- **Android SDK**: `android-actions/setup-android@v4` plus explicit `sdkmanager` license acceptance and installation of `platform-tools`, `platforms;android-37.0` (with fallback to `platforms;android-37`), and `build-tools;37.0.0`.
- Every workflow run that builds a signed release stages a verified APK named:
  - `SWIFT-CUBE-V1-AP-0.5-Testing-build-<run_number>-signed.apk`
- Artifacts remain downloadable from the workflow summary page for **30 days** (`swift-cube-signed-apk-<run_number>`).
- Test reports (`swift-cube-test-reports-<run_number>`) are uploaded even if a test fails (`14 days` retention).
- On pushes to `main` (only after tests, debug verification build, signed release build, `apksigner verify`, and `output-metadata.json` checks pass), the `release` job creates or idempotently updates a **Prerelease**:
  - Tag: `swift-cube-v1.0-ap-0.5-testing-build-<run_number>`
  - Title: `SWIFT CUBE 0.5 Testing — Build <run_number>`
  - Notes: automatically include display version, `versionName`, `versionCode`, commit SHA, UTC timestamp, test status, APK filename, Phase 5 highlights, signing status, and known limitations.
- **No silent debug substitution**: Debug APKs (`:app:assembleDebug`) use an ephemeral runner-only `debug.keystore` for build verification and are **never** staged, uploaded as release builds, or attached to GitHub Releases.

---

## 4. Required Repository Permissions

1. Open your GitHub repository → **Settings** → **Actions** → **General**.
2. Under **Workflow permissions**, ensure **Read and write permissions** is allowed (or keep default read while letting `.github/workflows/android.yml` request `contents: write` on the `release` job).
3. Top-level workflow permissions remain `contents: read` for least privilege.

---

## 5. Production Release Signing Setup (Required for Signed Release APKs & GitHub Releases)

Never commit `.jks`, `.keystore`, `.keystore.base64`, `.env`, or passwords to Git.

To enable signed release APKs in CI (`app/build.gradle.kts` `signingConfigs.release` expects `keyAlias = "upload"`):

1. Generate an upload keystore (if you do not already have one) and keep it strictly outside the repository:
   ```bash
   keytool -genkeypair -v -keystore my-upload-key.jks -storetype PKCS12 \
     -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Base64-encode your upload keystore locally without line breaks:
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
3. Add the following **Repository Secrets** under **Settings → Secrets and variables → Actions**:
   - `RELEASE_KEYSTORE_BASE64`: Base64 string of your `.jks`/`.p12` keystore (containing alias `upload`)
   - `STORE_PASSWORD`: Keystore password
   - `KEY_PASSWORD`: Key password for alias `upload`
4. When all 3 secrets are present:
   - CI decodes the keystore only to `${{ runner.temp }}/swift-cube-release.jks`, checks alias `upload` via `keytool`, runs `./gradlew :app:assembleRelease`, verifies signatures with `apksigner verify --print-certs`, verifies `output-metadata.json`, and immediately removes temporary keystores (`if: always()`).
   - No secret value is ever echoed to logs.
5. When any secret is absent:
   - CI reports the exact missing secret(s) in the workflow log and step summary and **fails release-producing runs (`push` / `workflow_dispatch`)** cleanly without silently substituting a debug APK or publishing a GitHub Release. (On `pull_request` runs where fork secrets are unavailable, signed release steps are skipped.)

---

## 6. Troubleshooting

- **`Build Debug APK` failed with missing `debug.keystore`**: `debug.keystore` is gitignored; the workflow automatically generates an ephemeral CI `debug.keystore` before `:app:assembleDebug` and removes it afterward.
- **`Require release signing secrets for release builds` failed**: Configure `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` in **GitHub Settings → Secrets and variables → Actions** using a keystore with key alias `upload`.
- **`Resource not accessible by integration` during `release` job**: Enable Actions read/write permission in GitHub repository **Settings → Actions → General → Workflow permissions**.
- **Test failure stops APK upload/release**: Download `swift-cube-test-reports-<run_number>` from the Actions run to inspect the failing test report.
- **`assembleRelease` fails with keystore alias error**: Verify your `.jks` file uses key alias `upload` matching `app/build.gradle.kts`.
