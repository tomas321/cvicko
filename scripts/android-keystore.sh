#!/usr/bin/env bash
# Jednorazovo vytvorí podpisový kľúč pre release APK (ECDSA P-256) a vypíše hodnoty pre GitHub secrets.
# Kľúč si odlož (napr. do správcu hesiel). Bez neho sa nová verzia nenainštaluje cez starú.
set -euo pipefail

out="${1:-cvicko-release.jks}"
alias="cvicko"
read -r -s -p "Heslo ku kľúču (min. 6 znakov): " pass; echo

keytool -genkeypair -v -keystore "$out" -alias "$alias" -keyalg EC -groupname secp256r1 -sigalg SHA256withECDSA -validity 36500 \
  -storepass "$pass" -keypass "$pass" -dname "CN=Cvicko"

cat <<MSG

Hotovo: $out
Pridaj v GitHub → Settings → Secrets and variables → Actions tieto secrets:
  ANDROID_KEYSTORE_BASE64   = obsah príkazu: base64 -w0 $out   (na macOS: base64 -i $out)
  ANDROID_KEYSTORE_PASSWORD = tvoje heslo
  ANDROID_KEY_ALIAS         = $alias
  ANDROID_KEY_PASSWORD      = tvoje heslo
Alebo cez gh CLI:
  base64 -w0 $out | gh secret set ANDROID_KEYSTORE_BASE64
  gh secret set ANDROID_KEYSTORE_PASSWORD
  gh secret set ANDROID_KEY_ALIAS --body $alias
  gh secret set ANDROID_KEY_PASSWORD
MSG
