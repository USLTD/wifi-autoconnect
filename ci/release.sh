#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
source ci/version.sh
# All three APKs must exist before publishing; never create empty releases.
for app in wifi-autoconnector portal-test portal-capture; do
  test -s "dist/$app-$RELEASE_VERSION.apk"
  test -s "dist/$app.json"
done
python3 - "$RELEASE_VERSION" "$RELEASE_TAG" "$PRERELEASE" <<'PY'
import json,sys,pathlib,os,hashlib
version,tag,pre=sys.argv[1:]
d=pathlib.Path('dist')
records=[json.loads((d/(a+'.json')).read_text()) for a in ('wifi-autoconnector','portal-test','portal-capture')]
for rec in records:
    assert hashlib.sha256((d/rec['file']).read_bytes()).hexdigest()==rec['sha256']
(d/'latest.json').write_text(json.dumps({'version':version,'tag':tag,'prerelease':pre=='true','commit':os.environ['GITHUB_SHA'],'assets':records},indent=2)+'\n')
PY
(cd dist && sha256sum ./*.apk latest.json > SHA256SUMS.txt)
previous=''
while IFS= read -r tag; do
  [[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || continue
  [[ "$tag" != "$RELEASE_TAG" ]] || continue
  if git merge-base --is-ancestor "$tag" "$GITHUB_SHA"; then previous="$tag"; break; fi
done < <(git tag --sort=-version:refname)
{
  printf '## WI-FI AutoConnector %s\n\n' "$RELEASE_VERSION"
  printf 'Commit: `%s`\n\n' "$GITHUB_SHA"
  printf '## Changelog\n\n'
  if [[ -n "$previous" ]]; then git log --no-merges --format='- %s (%h)' "$previous..$GITHUB_SHA"; else git log --no-merges --format='- %s (%h)' "$GITHUB_SHA"; fi
  printf '\n## Assets\n\n- WI-FI AutoConnector (universal APK)\n- Portal Test (universal APK)\n- Portal Capture (universal APK)\n- latest.json and SHA256SUMS.txt\n'
} > "$RUNNER_TEMP/release-notes.md"
if gh release view "$RELEASE_TAG" >/dev/null 2>&1; then
  echo "Release $RELEASE_TAG already exists; refusing to replace published assets."
  exit 0
fi
args=(--target "$GITHUB_SHA" --title "WI-FI AutoConnector $RELEASE_TAG" --notes-file "$RUNNER_TEMP/release-notes.md")
if [[ "$PRERELEASE" == true ]]; then args+=(--prerelease --latest=false); else args+=(--verify-tag --latest); fi
gh release create "$RELEASE_TAG" dist/*.apk dist/latest.json dist/SHA256SUMS.txt "${args[@]}"
