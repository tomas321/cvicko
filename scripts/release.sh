#!/usr/bin/env bash
# Vydanie novej verzie: ./scripts/release.sh 0.2.0
# Vytvorí tag v0.2.0 na aktuálnom commite a pushne ho. GitHub Actions zostaví APK a priloží ho k Release.
set -euo pipefail

version="${1:-}"
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "Použitie: $0 X.Y.Z   (napr. $0 0.2.0)" >&2
  exit 1
fi
if [[ -n "$(git status --porcelain)" ]]; then
  echo "Pracovný strom nie je čistý – najprv commitni zmeny." >&2
  exit 1
fi

tag="v$version"
git tag -a "$tag" -m "Cvičko $version"
git push origin "$tag"
echo "Tag $tag pushnutý. APK nájdeš o pár minút v GitHub → Releases."
