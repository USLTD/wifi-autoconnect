#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
for x in java javac keytool jar aapt2 zipalign apksigner curl unzip zip; do
  command -v "$x" >/dev/null || { echo "Missing $x. On Termux: pkg install openjdk-21 aapt aapt2 apksigner curl unzip zip" >&2; exit 1; }
done
mkdir -p .cache build
ANDROID_JAR=${ANDROID_JAR:-}
if [[ -z "$ANDROID_JAR" ]]; then
  for sdk in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$HOME/android-sdk"; do
    if [[ -n "$sdk" && -f "$sdk/platforms/android-35/android.jar" ]]; then ANDROID_JAR="$sdk/platforms/android-35/android.jar"; break; fi
  done
fi
if [[ -z "$ANDROID_JAR" ]]; then
  ANDROID_JAR="$PWD/.cache/android-35.jar"
  if [[ ! -s "$ANDROID_JAR" ]]; then
    curl -fL --retry 2 https://dl.google.com/android/repository/platform-35_r02.zip -o .cache/platform.zip.part
    entry=$(unzip -Z1 .cache/platform.zip.part | grep -E '(^|/)android\.jar$' | head -n1)
    [[ -n "$entry" ]]
    unzip -p .cache/platform.zip.part "$entry" > "$ANDROID_JAR.part"
    jar tf "$ANDROID_JAR.part" >/dev/null
    mv "$ANDROID_JAR.part" "$ANDROID_JAR"
    rm .cache/platform.zip.part
  fi
fi
[[ -f "$ANDROID_JAR" ]] || { echo "ANDROID_JAR not found: $ANDROID_JAR" >&2; exit 1; }
if command -v d8 >/dev/null; then
  DEX=(d8)
else
  R8="$PWD/.cache/r8-8.3.37.jar"
  if [[ ! -s "$R8" ]]; then
    curl -fL --retry 2 https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.3.37/r8-8.3.37.jar -o "$R8.part"
    jar tf "$R8.part" >/dev/null
    mv "$R8.part" "$R8"
  fi
  DEX=(java -cp "$R8" com.android.tools.r8.D8)
fi
rm -rf build/classes build/dex
mkdir -p build/classes build/dex
rm -f build/base.apk build/aligned.apk build/tbilisi-autoconnect.apk build/tbilisi-autoconnect.apk.idsig
mapfile -t SOURCES < <(find src -name '*.java' -type f | sort)
javac -Xlint:-options -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" -d build/classes "${SOURCES[@]}"
jar cf build/classes.jar -C build/classes .
"${DEX[@]}" --min-api 31 --lib "$ANDROID_JAR" --output build/dex build/classes.jar
VERSION_ARGS=()
if [[ -n "${APP_VERSION_CODE:-}" ]]; then VERSION_ARGS+=(--version-code "$APP_VERSION_CODE"); fi
if [[ -n "${APP_VERSION_NAME:-}" ]]; then VERSION_ARGS+=(--version-name "$APP_VERSION_NAME"); fi
if (( ${#VERSION_ARGS[@]} )); then VERSION_ARGS+=(--replace-version); fi
aapt2 link -I "$ANDROID_JAR" --manifest AndroidManifest.xml "${VERSION_ARGS[@]}" -o build/base.apk
(cd build/dex && zip -q -j ../base.apk classes*.dex)
zipalign -f 4 build/base.apk build/aligned.apk
# CI/external signing is explicit; local builds retain their original key.
if [[ -n "${ANDROID_KEYSTORE:-}" ]]; then
  KEY="$ANDROID_KEYSTORE"
  : "${ANDROID_KEY_ALIAS:?Missing ANDROID_KEY_ALIAS}"
  : "${ANDROID_KEYSTORE_PASSWORD:?Missing ANDROID_KEYSTORE_PASSWORD}"
  : "${ANDROID_KEY_PASSWORD:?Missing ANDROID_KEY_PASSWORD}"
else
  if [[ "${CI:-false}" == true ]]; then echo 'CI requires signing credentials' >&2; exit 1; fi
  KEY="$PWD/.cache/local-signing.p12"
  if [[ ! -f "$KEY" ]]; then
    keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -storepass android -keypass android -alias portal -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=tbilisi-autoconnect Local Build'
    chmod 600 "$KEY"
  fi
  export ANDROID_KEY_ALIAS=portal ANDROID_KEYSTORE_PASSWORD=android ANDROID_KEY_PASSWORD=android
fi
apksigner sign --ks "$KEY" --ks-key-alias "$ANDROID_KEY_ALIAS" --ks-pass env:ANDROID_KEYSTORE_PASSWORD --key-pass env:ANDROID_KEY_PASSWORD --out build/tbilisi-autoconnect.apk build/aligned.apk
apksigner verify --verbose build/tbilisi-autoconnect.apk
printf '\nAPK: %s/build/tbilisi-autoconnect.apk\n' "$PWD"
