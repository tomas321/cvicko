#!/usr/bin/env bash
# Publish a new version: ./scripts/release.sh 0.2.0 (or a pre-release such as 0.2.0-rc1)
# Creates the tag v0.2.0 on the current commit and pushes it. GitHub Actions builds the APK and attaches it to the Release.
set -euo pipefail

version="${1:-}"
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-rc[0-9]+)?$ ]]; then
  echo "Usage: $0 X.Y.Z[-rcN]   (e.g. $0 0.2.0 or $0 0.2.0-rc1)" >&2
  exit 1
fi
if [[ -n "$(git status --porcelain)" ]]; then
  echo "The working tree is not clean. Commit your changes first." >&2
  exit 1
fi

if ! grep -q "^## \[$version\]" CHANGELOG.md; then
  echo "CHANGELOG.md has no section for $version. Move the [Unreleased] entries to a '## [$version] - $(date +%F)' section and commit it first." >&2
  exit 1
fi

tag="v$version"
git tag -a "$tag" -m "Cvičko $version"
git push origin "$tag"
echo "Tag $tag pushed. The APK will be in GitHub → Releases in a few minutes."
