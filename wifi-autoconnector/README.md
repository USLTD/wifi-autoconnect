# WI-FI AutoConnector

Native Android captive portal automation. The package ID remains ge.usltd.autoconnect for compatible upgrades signed by the same certificate.

Build with `bash build.sh` (Termux dependencies: openjdk-21 aapt aapt2 apksigner curl unzip zip). APK: build/wifi-autoconnector.apk. Migrate the original .cache/local-signing.p12 to this directory before building if you want to update the old app. Normal mode is default; fast mode remains opt-in and should only be used where permitted by the network operator.

See [adaptor API](../docs/adaptors.md). Cisco-style WebAuth is recognized but requires manual Android sign-in.
