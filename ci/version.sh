#!/usr/bin/env bash
# Resolve from stable reachable tags and conventional commits.
next_version() {
  local base='' tag major minor patch message bump=patch
  local stable_re='^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$'
  local breaking_re='^[a-zA-Z]+(\([^)]*\))?!:|^BREAKING[ -]CHANGE:'
  local feature_re='^feat(\([^)]*\))?:'
  while IFS= read -r tag; do
    if [[ "$tag" =~ $stable_re ]]; then base="$tag"; break; fi
  done < <(git tag --merged HEAD --sort=-version:refname)
  local range=HEAD
  if [[ -n "$base" ]]; then range="$base..HEAD"; else base=v1.7.0; fi
  IFS=. read -r major minor patch <<< "${base#v}"
  while IFS= read -r message; do
    if [[ "$message" =~ $breaking_re ]]; then bump=major; break
    elif [[ "$message" =~ $feature_re ]]; then bump=minor; fi
  done < <(git log --format=%B "$range")
  case "$bump" in
    major) major=$((major+1)); minor=0; patch=0;;
    minor) minor=$((minor+1)); patch=0;;
    patch) patch=$((patch+1));;
  esac
  printf '%s.%s.%s\n' "$major" "$minor" "$patch"
}
if [[ "${1:-}" == --next ]]; then next_version; exit 0; fi
# Use values frozen by the orchestrator; never recalculate mid-run.
if [[ -n "${CI_RELEASE_VERSION:-}" ]]; then
  RELEASE_VERSION="$CI_RELEASE_VERSION"
  VERSION_CODE="${CI_VERSION_CODE:?Missing resolved version code}"
  PRERELEASE="${CI_PRERELEASE:?Missing resolved release type}"
else
  stable_re='^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$'
  if [[ "${GITHUB_REF_TYPE:-branch}" == tag ]]; then
    [[ "$GITHUB_REF_NAME" =~ $stable_re ]] || { echo 'Expected stable tag vMAJOR.MINOR.PATCH' >&2; exit 1; }
    RELEASE_VERSION="${GITHUB_REF_NAME#v}"
    PRERELEASE=false
  else
    RELEASE_VERSION="$(next_version)-dev.${GITHUB_RUN_NUMBER:?Missing run number}"
    PRERELEASE=true
  fi
  VERSION_CODE=$((1000 + GITHUB_RUN_NUMBER))
fi
RELEASE_TAG="v$RELEASE_VERSION"
[[ "$VERSION_CODE" =~ ^[0-9]+$ && "$VERSION_CODE" -le 2100000000 ]] || { echo 'Invalid version code' >&2; exit 1; }
