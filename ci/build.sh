#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
source ci/version.sh
app=${1:?App required}
case "$app" in tbilisi-autoconnect|portal-test|portal-capture) ;; *) exit 2;; esac
: "${ANDROID_KEYSTORE_BASE64:?Missing signing secret}"
: "${ANDROID_KEYSTORE_PASSWORD:?Missing signing secret}"
: "${ANDROID_KEY_ALIAS:?Missing signing secret}"
: "${ANDROID_KEY_PASSWORD:?Missing signing secret}"
umask 077
ANDROID_KEYSTORE=$(mktemp "$RUNNER_TEMP/wifi-signing.XXXXXX")
trap 'rm -f "$ANDROID_KEYSTORE"' EXIT
printf '%s' "$ANDROID_KEYSTORE_BASE64" | base64 --decode > "$ANDROID_KEYSTORE"
unset ANDROID_KEYSTORE_BASE64
export ANDROID_KEYSTORE APP_VERSION_CODE="$VERSION_CODE"
export APP_VERSION_NAME="$RELEASE_VERSION"
# Companion tools retain their own manifest versions.
if [[ "$app" != tbilisi-autoconnect ]]; then unset APP_VERSION_NAME; fi
bash "$app/build.sh"
mkdir -p dist
asset="$app-$RELEASE_VERSION.apk"
cp "$app/build/$app.apk" "dist/$asset"
apksigner verify --verbose --print-certs "dist/$asset"
aapt2 dump badging "dist/$asset" | sed -n '1p' > "$RUNNER_TEMP/$app.badging"
python3 - "$app" "$asset" "$RUNNER_TEMP/$app.badging" <<'PY'
import sys, pathlib, hashlib, json, re
app, asset, badging = sys.argv[1:]
p=pathlib.Path('dist') / asset
fields=dict(re.findall(r"(\w+)='([^']*)'",pathlib.Path(badging).read_text()))
record={'app':app,'file':asset,'package':fields['name'],'versionName':fields['versionName'],'versionCode':int(fields['versionCode']),'size':p.stat().st_size,'sha256':hashlib.sha256(p.read_bytes()).hexdigest()}
(pathlib.Path('dist') / (app+'.json')).write_text(json.dumps(record,indent=2)+'\n')
PY
