#!/usr/bin/env bash
# One-time: creates the release APK signing key (ECDSA P-256) and prints the values for the GitHub secrets.
# Keep the key safe (e.g. in a password manager). Without it a new version will not install over the old one.
set -euo pipefail

out="${1:-cvicko-release.jks}"
alias="cvicko"
read -r -s -p "Key password (at least 6 characters): " pass; echo

keytool -genkeypair -v -keystore "$out" -alias "$alias" -keyalg EC -groupname secp256r1 -sigalg SHA256withECDSA -validity 36500 \
  -storepass "$pass" -keypass "$pass" -dname "CN=Cvicko"

cat <<MSG

Done: $out
Add these secrets in GitHub → Settings → Secrets and variables → Actions:
  ANDROID_KEYSTORE_BASE64   = output of: base64 -w0 $out   (on macOS: base64 -i $out)
  ANDROID_KEYSTORE_PASSWORD = your password
  ANDROID_KEY_ALIAS         = $alias
  ANDROID_KEY_PASSWORD      = your password
Or with the gh CLI:
  base64 -w0 $out | gh secret set ANDROID_KEYSTORE_BASE64
  gh secret set ANDROID_KEYSTORE_PASSWORD
  gh secret set ANDROID_KEY_ALIAS --body $alias
  gh secret set ANDROID_KEY_PASSWORD
MSG
