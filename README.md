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
