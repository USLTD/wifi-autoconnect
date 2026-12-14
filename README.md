# Wi-Fi AutoConnect

Native Android captive portal automation for Tbilisi Loves You. The main app is the v1.7 baseline; Cisco support and the planned adapter refactor are not implemented yet.

| Project | Baseline |
| --- | --- |
| `tbilisi-autoconnect` | AutoConnect 1.7 |
| `portal-test` | Portal Test 0.2 |
| `portal-capture` | Portal Capture 1.0 |

## Build locally (Termux)

```sh
pkg install openjdk-21 aapt aapt2 apksigner curl unzip zip git gh
bash tbilisi-autoconnect/build.sh
```

Each app has its own build script and README. Local builds preserve the per-project `.cache/local-signing.p12` key. The APKs contain no native libraries and are universal.

## CI and release

`Build APKs` builds the three APKs in parallel. `Release APKs` calls it on every branch push and `v*` tag push. Branch pushes publish versioned prereleases; stable tags must equal `v` plus `VERSION`. All three builds must succeed. Releases include commit changelogs, APKs, JSON metadata and SHA-256 checksums. No keys are generated in CI; missing secrets fail the build.

Required repository secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Use the same signing key for updates. See `ci/signing.md`.

Never commit captures, verbose logs, temporary credentials or signing keys. Unknown portals require manual login; do not override the provider's access requirements.
