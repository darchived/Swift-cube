#!/usr/bin/env bash
set -euo pipefail

# SWIFT CUBE — ST3RLIGHT Production Upload Keystore Generator
# Run this LOCALLY on a trusted machine controlled by ST3RLIGHT.
# NEVER commit the generated keystore, passwords, or base64 output to GitHub.

KEYSTORE_FILE="${1:-swift-cube-upload.jks}"
KEY_ALIAS="upload"

if [ -e "$KEYSTORE_FILE" ]; then
  echo "ERROR: $KEYSTORE_FILE already exists. Refusing to overwrite an existing signing identity." >&2
  exit 1
fi

echo "=== ST3RLIGHT / STARDEVS — SWIFT CUBE Production Upload Key Setup ==="
echo "Output keystore: ${KEYSTORE_FILE}"
echo "Key alias:       ${KEY_ALIAS}"
echo ""
echo "You will be prompted to enter a strong store password and key details."
keytool -genkeypair \
  -v \
  -keystore "$KEYSTORE_FILE" \
  -storetype PKCS12 \
  -alias "$KEY_ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000

echo ""
echo "=== Public SHA-256 Certificate Fingerprint (safe to save in GitHub Secret EXPECTED_CERT_SHA256) ==="
keytool -list -v -keystore "$KEYSTORE_FILE" -alias "$KEY_ALIAS" | grep -E "SHA1:|SHA256:"

echo ""
echo "=== Next Steps (do NOT commit any secret files) ==="
echo "1. Create an encrypted backup copy (e.g., 2 separate offline encrypted drives / password manager):"
echo "     gpg --symmetric --cipher-algo AES256 ${KEYSTORE_FILE}"
echo "2. Base64-encode for GitHub Actions secret RELEASE_KEYSTORE_BASE64:"
echo "     base64 -w 0 ${KEYSTORE_FILE}   # (macOS: base64 -i ${KEYSTORE_FILE} | tr -d '\\n')"
echo "3. Set these GitHub Repository Secrets:"
echo "     - RELEASE_KEYSTORE_BASE64"
echo "     - STORE_PASSWORD"
echo "     - KEY_PASSWORD"
echo "     - EXPECTED_CERT_SHA256  (colon-stripped or standard uppercase SHA-256 fingerprint)"
echo "4. Register the SHA-1 / SHA-256 fingerprints in Firebase Console for com.stardevs.swiftcube"
echo "   so Google Sign-In works in production-signed builds."
echo "5. Delete any unencrypted temporary base64 text after saving to Secrets."
