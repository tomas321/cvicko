# Releasing the Android APK

The APK is built by GitHub Actions (`.github/workflows/release-apk.yml`) and attached to a GitHub Release. iOS is not released.

## One-time setup

1. Create the signing key: `./scripts/android-keystore.sh` (needs `keytool` from a JDK). The key is an elliptic-curve ECDSA P-256 (secp256r1) key, which Android app signing supports. It can be replaced later through key rotation (APK Signature Scheme v3, `apksigner rotate`) without reinstalling the app.
2. Add the 4 secrets that the script prints (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) under GitHub → Settings → Secrets and variables → Actions.

   | Secret | What it is |
   |---|---|
   | `ANDROID_KEYSTORE_BASE64` | The whole key file (`cvicko-release.jks`) converted to text (`base64 -w0 cvicko-release.jks`), because a GitHub secret can only hold text. The workflow turns it back into a file. |
   | `ANDROID_KEYSTORE_PASSWORD` | The password that locks the whole key file (you enter it in the script). |
   | `ANDROID_KEY_ALIAS` | The name of the key inside the file (a file can hold several keys). The script uses `cvicko`. |
   | `ANDROID_KEY_PASSWORD` | The password of the key itself. The script sets it to the same value as the file password. |

   The workflow passes them to Gradle as the environment variables `CVICKO_KEYSTORE` (path to the restored file), `CVICKO_KEYSTORE_PASSWORD`, `CVICKO_KEY_ALIAS` and `CVICKO_KEY_PASSWORD`. You only set these yourself for a signed local build.
3. Store the key file (`cvicko-release.jks`) and its password somewhere safe and never commit them. Every release must be signed with the same key, otherwise a new version will not install over the old one.

## New release

1. In `CHANGELOG.md`, rename `## [Unreleased]` to `## [0.2.0] - YYYY-MM-DD`, add a new empty `## [Unreleased]` above it and update the compare links at the bottom ([Keep a Changelog](https://keepachangelog.com/en/1.1.0/) format, [Semantic Versioning](https://semver.org/)). Commit the change.
2. Tag the release:

```bash
./scripts/release.sh 0.2.0
```

The script checks that `CHANGELOG.md` has a `0.2.0` section, creates the tag `v0.2.0` and pushes it. The workflow runs the tests, builds a signed `cvicko-0.2.0.apk` and creates a Release whose notes are the `0.2.0` section of `CHANGELOG.md`. You can also start it by hand: GitHub → Actions → Release APK → Run workflow.

A release candidate needs no changelog change: keep the entries under `## [Unreleased]` and run `./scripts/release.sh 0.2.0-rc1`. The script only checks that the tag does not exist yet and that 0.2.0 is higher than the latest final release (tags `vX.Y.Z` without `-rc`). It is tagged `v0.2.0-rc1`, published as a GitHub pre-release, and its notes are the `[Unreleased]` entries. Only the final release gets its own section.

`versionName` is the version from the tag and `versionCode` = (major·10000 + minor·100 + patch)·100 + N for `-rcN`, or + 99 for a final release (0.2.0-rc1 → 20001, 0.2.0 → 20099), so every higher version, including the final release after its candidates, installs as an update. Versions up to 0.1.1 used major·10000 + minor·100 + patch, which is lower than any version in the new scheme.

## Installing on the phone

On Android open GitHub → Releases → latest release → `cvicko-X.Y.Z.apk`. On the first install, allow your browser to install apps from unknown sources.
