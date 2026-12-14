#!/usr/bin/env bash
# Source this file in CI; run number is monotonic within the release workflow.
VERSION=$(tr -d '\r\n' < VERSION)
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
if [[ "$GITHUB_REF_TYPE" == tag ]]; then
  [[ "$GITHUB_REF_NAME" == "v$VERSION" ]] || { echo 'Tag must match VERSION exactly' >&2; exit 1; }
  RELEASE_VERSION="$VERSION"
  PRERELEASE=false
else
  RELEASE_VERSION="$VERSION-dev.$GITHUB_RUN_NUMBER"
  PRERELEASE=true
fi
RELEASE_TAG="v$RELEASE_VERSION"
VERSION_CODE=$((1000 + GITHUB_RUN_NUMBER))
