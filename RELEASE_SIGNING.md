# Production Signing & Recovery Guide — SWIFT CUBE v1.0.0

- **Publisher:** ST3RLIGHT
- **Team:** STARDEVS
- **Application ID:** `com.stardevs.swiftcube`
- **Key Alias:** `upload`
- **Current Signing Status in This Environment:** **No production keystore present** (`debug.keystore` only — debug builds are **NOT** production-ready).

---

## 1. Three Distinct Signing Identities

| Identity | Purpose | Managed By | Update-Compatible With |
|---|---|---|---|
| **Debug signing (`debug.keystore`)** | Local testing & unconfigured CI previews | Ephemeral / dev machine | Same debug key only |
| **Upload signing (`upload` key)** | Signs production APK & AAB uploaded to Play Console / direct releases | **ST3RLIGHT** (private `.jks`, never committed) | All direct APK releases signed with the same upload key |
| **Google Play App Signing key** | Final signing key delivered to Play Store users | Google Play (HSM-backed) | All Play Store updates permanently |

> **Never silently replace the production upload key.** Changing it breaks in-place updates for every existing direct-APK user and requires an upload-key reset with Google Play support for Play Store tracks.

---

## 2. Generating ST3RLIGHT's Production Upload Keystore

Run locally on a secure machine controlled by ST3RLIGHT (never inside a public repo or shared container):

```bash
bash scripts/generate-release-keystore.sh swift-cube-upload.jks
```

Recommended storage:
1. Store the original `swift-cube-upload.jks` + strong password in an encrypted password manager.
2. Create an AES-256 encrypted offline backup (`gpg --symmetric --cipher-algo AES256 swift-cube-upload.jks`) in two separate physical/cloud-encrypted locations.
3. Verify the backup checksum (`sha256sum swift-cube-upload.jks`) and test restoring + running `keytool -list` before publishing.

---

## 3. GitHub Actions Secrets Required

Add these under **GitHub Repository → Settings → Secrets and variables → Actions**:

- `RELEASE_KEYSTORE_BASE64`: single-line base64 of `swift-cube-upload.jks`
- `STORE_PASSWORD`: keystore password
- `KEY_PASSWORD`: `upload` key password
- `EXPECTED_CERT_SHA256`: expected uppercase SHA-256 fingerprint of the `upload` certificate (used by CI to reject accidental signing-identity changes)

---

## 4. Firebase Google Sign-In Production Requirement

Once the production upload key (and Google Play App Signing key, if publishing via Play) exists:
1. Open Firebase Console (`gen-lang-client-0230227005`) → Project Settings → Android app `com.stardevs.swiftcube`.
2. Add the production **SHA-1** and **SHA-256** fingerprints.
3. Re-download `app/google-services.json` (do **not** commit private service account keys).

---

## 5. One-Time Migration From Testing APKs (`V1-AP-0.7.1`) to `v1.0.0`

Testing/debug builds are signed with `debug.keystore` (or ephemeral CI debug keys). Android **rejects** installing a production-signed `v1.0.0` directly over a debug-signed testing APK.

Safe user migration path (never silently delete user data):
1. In the testing app, open **Timer → Settings → Export JSON Backup** and save the file off-app (or sign in with Google and run **Account → Sync Now**).
2. Uninstall the debug/testing build.
3. Install production-signed `SWIFT CUBE v1.0.0`.
4. Sign in with Google (or **Timer → Settings → Import JSON Backup**) to restore all sessions and solves.
5. Every future production release (`v1.0.1`, `v1.1.0`, …) with the same upload key and strictly higher `versionCode` will install directly over `v1.0.0` with **zero uninstall** and **zero data loss**.

---

## 6. Key Recovery Procedure

- **If CI secret is lost or corrupted:** Restore `swift-cube-upload.jks` from ST3RLIGHT's encrypted offline backup, verify SHA-256 matches `EXPECTED_CERT_SHA256`, and re-upload `RELEASE_KEYSTORE_BASE64`.
- **If the upload key itself is lost or compromised (Google Play):** Use ST3RLIGHT's encrypted backup if available; otherwise submit an upload-key reset request in Google Play Console using a newly generated key's PEM certificate (`keytool -export -rfc`). Users on Play Store continue receiving seamless updates because Google holds the App Signing key.
