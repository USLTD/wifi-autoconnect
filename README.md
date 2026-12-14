# WI-FI AutoConnector

[![Build and release APKs](https://github.com/USLTD/wifi-autoconnect/actions/workflows/release.yml/badge.svg?branch=main)](https://github.com/USLTD/wifi-autoconnect/actions/workflows/release.yml)
[![GitHub releases](https://img.shields.io/github/v/release/USLTD/wifi-autoconnect?include_prereleases&sort=semver)](https://github.com/USLTD/wifi-autoconnect/releases)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![Adaptor API](https://img.shields.io/badge/Adaptor%20API-v1-blue)](docs/adaptors.md)

A native Android application that automatically signs in to supported captive Wi-Fi portals. Network-specific authentication logic is implemented through bundled adaptors, while the application handles monitoring, browser sessions, connectivity verification and retries.

Written in Java, with no Gradle, root, Shizuku, accessibility service or VPN required.

**[Download APKs](https://github.com/USLTD/wifi-autoconnect/releases)** · [Adaptor development](docs/adaptors.md) · [Report an issue](https://github.com/USLTD/wifi-autoconnect/issues)

## Features

- Automatic detection of supported open Wi-Fi networks and captive portals.
- Foreground and background sign-in using the provider's original login page.
- Normal and opt-in fast modes, with normal-mode fallback on failed fast attempts.
- Independent HTTPS connectivity checks bound to the target Wi-Fi network.
- Automatic retries, optional start on boot and battery optimization diagnostics.
- Compact dark interface with connection status, diagnostics and exportable verbose logs.
- In-app updater for GitHub releases with stable/prerelease selection and verified APK installation.
- Extensible, versioned adaptor API with no additional APKs required.

## Supported networks

| Adaptor | Portal protocol | Support |
| --- | --- | --- |
| Tbilisi Loves You | Cambium cnPilot e600 (HTTP POST) | Implemented |
| Tbilisi Loves You | Cambium XV2-23T (HTTP GET) | Implemented |
| Tbilisi Loves You | Cisco-style WLC WebAuth | Detected; manual sign-in required |

The same SSID can be deployed using different hardware and authentication protocols. Protocol selection is based on the fresh portal redirect, not the access point's location, MAC prefix or subnet.

Cambium support is based on captured portal flows. The refactored adaptor is covered by automated tests; live compatibility may vary by access point. Unknown Wi-Fi networks are not automatically authenticated.

## Getting started

### Requirements

- Android 12 (API 31) or newer.
- An up-to-date Android System WebView.
- Precise location permission and enabled device Location, required by Android for Wi-Fi identification.
- Background location for start-on-boot operation. Notification permission and battery optimization exemption are recommended for reliable background operation.

### Installation

1. Open [Releases](https://github.com/USLTD/wifi-autoconnect/releases) and select the newest suitable release, including prereleases if testing the latest development build.
2. Download the `wifi-autoconnector-<version>.apk` asset and install it. Allow installation from the chosen source if Android prompts you.
3. Open the app, grant the requested permissions and enable **Auto-connect**.
4. Join a supported open Wi-Fi network using Android's Wi-Fi settings. The app handles the captive portal when authentication is required.

**Normal** mode uses the original portal timing. **Fast** mode is optional and should only be used where permitted by the network operator.

If background login is unsuccessful, open the app to use its foreground login host. For unsupported protocols, use Android's sign-in notification.

> Updating an existing installation requires the same signing certificate and an equal or higher version code. The package ID remains `ge.usltd.autoconnect`, preserving compatibility with the former Tbilisi AutoConnect app.

### In-app updates

Open the **Updates** tab, choose whether to include prereleases and tap **Check for updates**. Available updates display the release notes and download size. Download the update, then tap **Install update** and confirm in Android's package installer. Android may ask you to allow installation from this app first.

The updater uses a validated internet connection, checks the GitHub release metadata and SHA-256 checksum, and requires the APK's package name, version and signing certificate to match the expected update. It refuses older or differently signed APKs. No silent installation is performed.

## Repository layout

| Project | Description |
| --- | --- |
| [wifi-autoconnector](wifi-autoconnector/) | Main Android application and bundled adaptors |
| [portal-test](portal-test/) | Standalone portal authentication test harness |
| [portal-capture](portal-capture/) | Standalone tool for recording portal requests and responses |
| [docs](docs/) | Adaptor API documentation |
| [ci](ci/) | Build orchestration, signing, tests, versioning and release scripts |
| [tests](tests/) | Adaptor regression tests |

## Architecture

```mermaid
flowchart TD
    UI[Dashboard and diagnostics] --> Monitor[Network monitor]
    Monitor --> Registry[Adaptor registry]
    Monitor --> Engine[Shared login engine]
    Registry --> Provider[Tbilisi Loves You adaptor]
    Provider --> Session[Protocol-specific session]
    Session --> Engine
    Engine --> Host[Foreground or background WebView]
    Engine --> Verify[Network-bound HTTPS verification]
```

The core owns the Android service lifecycle, network binding, WebView hosting, retry policy and verification. An adaptor supplies network matching, portal recognition and a per-attempt protocol session. Adaptors are statically registered and included in the main APK.

See the [Adaptor API v1 documentation](docs/adaptors.md) for the interface contract and instructions for adding a provider.

## Building from source

### Termux

With a working internet connection, run the following in Bash:

```bash
pkg install git openjdk-21 aapt aapt2 apksigner curl unzip zip

git clone https://github.com/USLTD/wifi-autoconnect.git
cd wifi-autoconnect

bash wifi-autoconnector/build.sh
```

Install the resulting APK:

```bash
termux-open --view \
  --content-type application/vnd.android.package-archive \
  wifi-autoconnector/build/wifi-autoconnector.apk
```

Build the companion tools independently:

```bash
bash portal-test/build.sh
bash portal-capture/build.sh
```

The scripts use JDK tools, Android build tools and API 35. They reuse an installed Android SDK or download the platform JAR and D8/R8 when needed. Set `ANDROID_JAR` to an existing API 35 platform JAR to avoid downloading it.

Local builds retain a per-project signing key under `.cache/local-signing.p12`. To preserve upgrade compatibility when moving from the old project directory, copy its existing key into `wifi-autoconnector/.cache/` before building. Local manifest versions are defaults; CI injects the resolved release version and code.

### Tests

Run the adaptor, updater policy and versioning tests without an Android SDK:

```bash
bash ci/test-adaptors.sh
bash ci/test-version.sh
```

## CI and releases

GitHub Actions runs regression tests, then builds and signs all three universal APKs in parallel.

| Trigger | Result |
| --- | --- |
| Branch push | Versioned prerelease |
| Stable tag (`vMAJOR.MINOR.PATCH`) | Stable release |
| Manual workflow dispatch | Build artifacts only |

A release is published only after all three APK builds pass. Release assets include the main app, both companion tools, `latest.json` and `SHA256SUMS.txt`. Release notes contain the commit changelog.

### Versioning

The version resolver uses the highest reachable stable Git tag (or `1.7.0` as the initial baseline) and Conventional Commits since that tag.

| Commit convention | Version increment |
| --- | --- |
| `feat: ...` | Minor |
| `feat!: ...` or `BREAKING CHANGE:` | Major |
| Other changes, including `fix: ...` | Patch |

Development versions use `<next-version>-dev.<run-number>`. A stable tag supplies the exact stable version. Android CI version codes are calculated as `1000 + workflow run number`. All three APKs share the same resolved CI version.

Publish the next stable release from the intended release branch:

```bash
git pull --ff-only
git fetch --tags

version=$(bash ci/version.sh --next)
git tag -a "v$version" -m "WI-FI AutoConnector v$version"
git push origin "v$version"
```

### Signing

CI requires the following repository Actions secrets:

| Secret | Purpose |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded keystore |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Signing key alias |
| `ANDROID_KEY_PASSWORD` | Signing key password |

See [signing from Termux](ci/signing.md) for key generation and secret configuration. Never commit signing keys.

## Troubleshooting and diagnostics

- **Wi-Fi not detected:** check precise location permission, device Location and whether the network is supported.
- **Background login fails:** inspect the Diagnostics tab, review Android or manufacturer battery restrictions, and try foreground login.
- **Unsupported portal:** sign in manually. Use Portal Capture on a network you are authorized to use to investigate new variants.
- **Portal reports connected but internet verification fails:** the app requires independent connectivity verification; a portal success message alone is not sufficient.

Logs and captures may contain MAC/IP addresses, session tokens, cookies and request data. Inspect and redact them before sharing publicly. Do not commit raw captures or credentials.

## Contributing

Contributions to additional adaptors, compatibility fixes and diagnostic tooling are welcome. Follow the [adaptor development guide](docs/adaptors.md), use sanitized fixtures, and run both test scripts before submitting a pull request.
