#!/usr/bin/env bash
# Maven-style release: sets versionName to the release version, commits and tags it,
# then moves to the next -SNAPSHOT version and pushes everything.
# GitHub Actions builds the signed APK from the tag and publishes the release.
# Usage: ./release.sh [RELEASE_VERSION [NEXT_SNAPSHOT_VERSION]]   (asks for missing values)
set -euo pipefail

GRADLE_FILE="app/build.gradle.kts"
SEMVER='^[0-9]+\.[0-9]+\.[0-9]+$'

[ "$(git rev-parse --abbrev-ref HEAD)" = "main" ] || { echo "Not on main"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Working tree not clean"; exit 1; }

git fetch --quiet --tags origin
[ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || { echo "main is not in sync with origin/main"; exit 1; }

CURRENT=$(sed -nE 's/^ *versionName = "(.*)"$/\1/p' "$GRADLE_FILE")
CODE=$(sed -nE 's/^ *versionCode = ([0-9]+)$/\1/p' "$GRADLE_FILE")
[ -n "$CURRENT" ] && [ -n "$CODE" ] || { echo "versionName/versionCode not found in $GRADLE_FILE"; exit 1; }

DEFAULT_RELEASE="${CURRENT%-SNAPSHOT}"
RELEASE="${1:-}"
if [ -z "$RELEASE" ]; then
    read -r -p "Release version [$DEFAULT_RELEASE]: " RELEASE
    RELEASE="${RELEASE:-$DEFAULT_RELEASE}"
fi
[[ "$RELEASE" =~ $SEMVER ]] || { echo "Invalid release version: $RELEASE"; exit 1; }
git rev-parse -q --verify "refs/tags/v$RELEASE" >/dev/null && { echo "Tag v$RELEASE already exists"; exit 1; }

IFS=. read -r MAJOR MINOR PATCH <<< "$RELEASE"
DEFAULT_SNAPSHOT="$MAJOR.$MINOR.$((PATCH + 1))-SNAPSHOT"
SNAPSHOT="${2:-}"
if [ -z "$SNAPSHOT" ]; then
    read -r -p "Next development version [$DEFAULT_SNAPSHOT]: " SNAPSHOT
    SNAPSHOT="${SNAPSHOT:-$DEFAULT_SNAPSHOT}"
fi
[[ "$SNAPSHOT" != *-SNAPSHOT ]] && SNAPSHOT="$SNAPSHOT-SNAPSHOT"
[[ "${SNAPSHOT%-SNAPSHOT}" =~ $SEMVER ]] || { echo "Invalid snapshot version: $SNAPSHOT"; exit 1; }

NEXT_CODE=$((CODE + 1))
echo
echo "  current:  $CURRENT (versionCode $CODE)"
echo "  release:  $RELEASE (versionCode $NEXT_CODE, tag v$RELEASE)"
echo "  next:     $SNAPSHOT"
read -r -p "Proceed? [y/N] " ANSWER
[[ "$ANSWER" =~ ^[yY]$ ]] || { echo "Aborted"; exit 1; }

set_version() {
    sed -i -E "s/^( *versionName = ).*$/\1\"$1\"/" "$GRADLE_FILE"
}

sed -i -E "s/^( *versionCode = ).*$/\1$NEXT_CODE/" "$GRADLE_FILE"
set_version "$RELEASE"
git commit -q -m "Release v$RELEASE" "$GRADLE_FILE"
git tag -a "v$RELEASE" -m "Release v$RELEASE"

set_version "$SNAPSHOT"
git commit -q -m "Prepare next development version $SNAPSHOT" "$GRADLE_FILE"

git push --atomic origin main "v$RELEASE"
REPO=$(git remote get-url origin | sed -E 's#^(git@github\.com:|https://github\.com/)##; s#\.git$##')
echo "Pushed v$RELEASE: https://github.com/$REPO/actions"
