# Portal Capture

A small, local-only diagnostic Android application for the open `Tbilisi Loves You` Wi-Fi network. Android 12+; Java, no Gradle, no third-party app libraries, no root, no Shizuku, no VPN. It does not automate authentication or capture other apps' traffic.

## Build on Termux (before joining the captive Wi-Fi)

```sh
pkg update
pkg install openjdk-21 aapt aapt2 apksigner curl unzip zip
termux-setup-storage
cd "$HOME"
unzip -o ~/storage/downloads/portal-capture-source.zip
cd portal-capture
bash build.sh
termux-open --view --content-type application/vnd.android.package-archive build/portal-capture.apk
```

Allow Termux to install unknown apps if prompted. Alternatively copy the APK to Downloads and open with Files. `bash build.sh` works from Nushell too. `ANDROID_JAR=/path/to/android.jar bash build.sh` can reuse API 35. The script downloads the official Android platform zip and, if no `d8` command is installed, Google's R8 jar. Native Termux aapt2, zipalign and apksigner are used; no x86 binaries. The first build needs internet. Keep `.cache/local-signing.p12` to install updates with the same signature; this is a personal test key, not for production distribution.

## Capture

1. Open Portal Capture, grant precise location while using the app, and enable device Location. This is required for SSID access. Connect to the open `Tbilisi Loves You` network.
2. Wait for Android's Sign in notification. Do **not** click Connect in Android's sign-in window. Dismiss/back out of that window without disconnecting, or open Portal Capture from the launcher.
3. Tap **Capture** in this app. If replacing a previous capture, confirm. It binds its own process to the target Wi-Fi, starts a local WebView network recorder, and navigates to the HTTP connectivity probe, which should redirect to `delta-comm.connect`.
4. Tap the portal's **Connect** button in the app's own browser. Do not enter any personal data/passwords. Wait about 5–10 seconds, preferably until the status says Wi-Fi validated.
5. Tap **Finish**, then **Save JSONL** to Downloads, or **Copy log** for small recordings. Attach the JSONL file for analysis after inspecting it. The app does not upload data. Capture stops if Wi-Fi is lost or the Activity is destroyed. It stores the most recent recording in private app storage, including if the process is killed. Starting a new capture replaces it with confirmation.

## Data and limitations

- CDP records network events, request headers, methods, URL, POST data when exposed by WebView, redirect responses and response bodies where available; bodies and individual requests are not guaranteed. The debugger attaches only to the same app's own WebView via its Unix abstract socket. No TCP debugger or forwarding. Enabled only during capture.
- If the local debugging endpoint cannot be reached, logs still include WebView resource metadata, document HTML, and JavaScript-observed click/form/fetch/XHR metadata (after the page loads). Android's WebView callbacks alone do not provide POST bodies or every redirect. Fallback is not packet capture or a complete HAR.
- Records are JSON Lines (one JSON object per line), not HAR. Max 16 MiB per recording; the clipboard is limited to 300 KB to avoid Android Binder size problems. Prefer file export.
- Captures contain raw portal URLs (possibly MAC/IP addresses and tokens), cookies, headers and HTML. Treat as private; review before sharing, and do not authenticate with passwords. Only use on networks you are permitted to use. Android's validation is observed, not forged. The app does not disable TLS checks or change Private DNS settings. The initial main-frame redirect must target the expected host or probe. HTTP is allowed because this portal uses it; only capture trusted portal interactions.
- If already validated, the Capture button is disabled. Wait until authentication is required again. If the probe returns no portal, verify that the system has not already signed in. If the WebView routes incorrectly despite process binding, temporarily disable mobile data/VPN and try again. No automatic changes are made to these settings.
- This project has not been compiled or run on a physical Android device in the authoring environment (Android SDK unavailable). Build and device compatibility are not guaranteed.
