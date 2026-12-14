#!/usr/bin/env bash
set -euo pipefail
script="$(cd "$(dirname "$0")" && pwd)/version.sh"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
git init -q
git config user.name test
git config user.email test@example.invalid
git commit -qm 'initial' --allow-empty
git tag v1.7.0
git commit -qm 'fix: repair' --allow-empty
[[ $(bash "$script" --next) == 1.7.1 ]]
git commit -qm 'feat(adaptor): add support' --allow-empty
[[ $(bash "$script" --next) == 1.8.0 ]]
git tag v1.8.0-dev.1
[[ $(bash "$script" --next) == 1.8.0 ]]
git commit -qm 'feat!: breaking' --allow-empty
[[ $(bash "$script" --next) == 2.0.0 ]]
git tag v2.0.0
git commit -qm 'fix: repair again' --allow-empty
[[ $(bash "$script" --next) == 2.0.1 ]]
export GITHUB_REF_TYPE=tag GITHUB_REF_NAME=v2.1.0 GITHUB_RUN_NUMBER=5
source "$script"
[[ "$RELEASE_VERSION" == 2.1.0 && "$PRERELEASE" == false && "$VERSION_CODE" == 1005 ]]
export GITHUB_REF_TYPE=branch
source "$script"
[[ "$RELEASE_VERSION" == 2.0.1-dev.5 && "$PRERELEASE" == true ]]
CI_RELEASE_VERSION=9.0.0-dev.8 CI_VERSION_CODE=1008 CI_PRERELEASE=true
source "$script"
[[ "$RELEASE_VERSION" == 9.0.0-dev.8 && "$VERSION_CODE" == 1008 && "$PRERELEASE" == true ]]
echo 'Version tests passed.'
