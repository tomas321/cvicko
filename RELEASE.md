# Vydanie Android APK

APK sa zostavuje v GitHub Actions (`.github/workflows/release-apk.yml`) a prikladá sa ku GitHub Release. iOS sa nevydáva.

## Jednorazová príprava

1. Vytvor podpisový kľúč: `./scripts/android-keystore.sh` (potrebuje `keytool` z JDK). Kľúč je eliptická krivka ECDSA P-256 (secp256r1), ktorú Android podpisovanie podporuje. Neskôr sa dá vymeniť cez rotáciu kľúča (APK Signature Scheme v3, `apksigner rotate`) bez preinštalovania appky.
2. Pridaj 4 secrets, ktoré skript vypíše (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).

   | Secret | Čo to je |
   |---|---|
   | `ANDROID_KEYSTORE_BASE64` | Celý súbor s kľúčom (`cvicko-release.jks`) prevedený na text (`base64 -w0 cvicko-release.jks`), lebo GitHub secret môže byť len text. Workflow si z neho súbor obnoví. |
   | `ANDROID_KEYSTORE_PASSWORD` | Heslo, ktorým je zamknutý celý súbor s kľúčom (zadáš ho v skripte). |
   | `ANDROID_KEY_ALIAS` | Meno kľúča vnútri súboru (súbor môže mať viac kľúčov). Skript používa `cvicko`. |
   | `ANDROID_KEY_PASSWORD` | Heslo samotného kľúča. Skript nastaví rovnaké ako heslo súboru. |

   Workflow ich odovzdá Gradlu ako premenné `CVICKO_KEYSTORE` (cesta k obnovenému súboru), `CVICKO_KEYSTORE_PASSWORD`, `CVICKO_KEY_ALIAS` a `CVICKO_KEY_PASSWORD`. Ručne ich nastavuješ len pri podpísanom builde u seba.
3. Kľúč (`cvicko-release.jks`) si bezpečne odlož a necommituj ho. Všetky verzie musia byť podpísané tým istým kľúčom, inak sa aktualizácia nenainštaluje cez starú verziu.

## Nová verzia

```bash
./scripts/release.sh 0.2.0
```

Skript vytvorí tag `v0.2.0` a pushne ho. Workflow spustí testy, zostaví podpísané `cvicko-0.2.0.apk` a vytvorí Release s automatickými poznámkami. Verzia sa dá spustiť aj ručne: GitHub → Actions → Vydanie APK → Run workflow.

`versionName` je verzia z tagu, `versionCode` = major·10000 + minor·100 + patch (0.2.0 → 200), takže každá vyššia verzia sa nainštaluje ako aktualizácia.

## Inštalácia do telefónu

Na Androide otvor GitHub → Releases → najnovšia verzia → `cvicko-X.Y.Z.apk`. Pri prvej inštalácii povoľ prehliadaču inštaláciu z neznámych zdrojov.
