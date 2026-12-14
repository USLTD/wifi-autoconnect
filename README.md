# WI-FI AutoConnector

Native Android captive portal automation with a versioned, statically bundled adaptor API. Tbilisi Loves You (Cambium GET/POST) is the first adaptor; Cisco-style WebAuth is recognized but requires manual sign-in.

| Project | Role |
| --- | --- |
| `wifi-autoconnector` | Main Android app |
| `portal-test` | Diagnostic login tester |
| `portal-capture` | Manual portal capture tool |

## Local build

```bash
pkg install openjdk-21 aapt aapt2 apksigner curl unzip zip git gh
bash wifi-autoconnector/build.sh
```

The existing package ID `ge.usltd.autoconnect` and preferences are retained. For local upgrades, migrate your original .cache/local-signing.p12 to wifi-autoconnector/.cache/ before building. All APKs are universal.

See [Adaptor API v1](docs/adaptors.md). CI signing uses the existing four repository secrets; see [signing](ci/signing.md). Branch pushes publish prereleases and version tags publish stable releases. Never commit captures, logs, temporary credentials or signing keys.

## Automatic versioning

The latest reachable stable tag is the base (1.7.0 if no stable tag exists). Conventional commits determine the next version: breaking change = major, feat = minor, other changes = patch. Prerelease example: 1.8.0-dev.6. A stable tag vMAJOR.MINOR.PATCH is authoritative. All CI APKs receive the same version name and code; code = 1000 + orchestrator run number. No VERSION edits are required. Changelog, latest.json and SHA256SUMS.txt are included. Manual dispatch of Build and release APKs builds artifacts only. The reusable Build APKs workflow is invoked by that orchestrator so version codes share one run-number sequence.

To calculate and publish a stable release:

```bash
git pull --ff-only
git fetch --tags
version=$(bash ci/version.sh --next)
git tag -a "v$version" -m "WI-FI AutoConnector v$version"
git push origin "v$version"
```

Run `bash ci/test-adaptors.sh` and `bash ci/test-version.sh` to test the adaptor contract and version resolver locally.
