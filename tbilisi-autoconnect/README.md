# Tbilisi AutoConnect 1.7 — background-host regression build

Android 12+, target SDK 34, compile SDK 35. Native Java; no external libraries. Package `ge.usltd.autoconnect`, version code 11. Keep v1.6 as the known-good device-tested baseline.

## Build on Termux

```sh
cd "$HOME"
unzip -o ~/storage/downloads/tbilisi-autoconnect-v1.7.zip
cd tbilisi-autoconnect
bash build.sh
termux-open --view --content-type application/vnd.android.package-archive build/tbilisi-autoconnect.apk
```

Dependencies: `pkg install openjdk-21 aapt aapt2 apksigner curl unzip zip`. Keep `.cache/local-signing.p12` to retain settings and logs during upgrade.

## Hosts

Both hosts call one `LoginEngine`, extracted from 1.6's Activity implementation. The original discovery endpoint, browser settings, navigation filters, separate readiness and click evaluations, 700 ms poll, network-bound HTTPS 204 check, single verification worker, and 45-second per-attempt limit are retained. The change to WebView creation is its supplied window context. Lifecycle and initialization error handling are factored into the hosts. No additional authentication mechanisms, token replay or hardcoded credentials.

- **Background login OFF:** same visible Activity flow as 1.6; open dashboard or tap notification.
- **Background login ON (default):** when a target captive network appears, the service offers an Activity login if the dashboard is focused; otherwise after a short grace period it starts a private, own-content-only virtual display and an Android Presentation window. After attachment and layout it starts the shared login engine. No screen mirroring, media projection, overlay permission, accessibility service or background Activity launch. A bounded partial wake lock is held during the background attempt; display, image sink, WebView and wake lock are released at completion, cancellation or watchdog expiry. The image sink discards frames; nothing is recorded. Private display dimensions are phone-like but not identical to the real Activity viewport.
- A background host setup error or failed normal authentication requests visible sign-in for that Wi-Fi connection. Failed FAST attempts can fall back to NORMAL; NORMAL preserves the operator's original delay. Use FAST only where the network operator permits shortened timing. Manual Retry resets the host fallback and mode preference. Turning Background login off cancels an active background attempt when the service next evaluates its state. Disconnecting or disabling monitoring cancels attempts. No simultaneous hosts share the process binding.

Android's existing foreground-service and location-permission requirements still apply, especially start-on-boot. OEM background restrictions, Doze, private-display behavior and WebView scheduling can affect unattended operation. This build is experimental until tested on the actual device. A visible Activity remains the fallback. No new manifest permissions.

## Regression test

1. Install over 1.6 using the same signing key. Keep mobile data enabled. Disable other portal automation apps.
2. Test with Background login OFF and app visible (fresh captive session). Confirm `Activity result: PASS`.
3. Test Background login ON, close dashboard, and reconnect to target Wi-Fi in a fresh captive session, preferably on the same AP. Do not tap the system portal notification. Look for `Launching private presentation`, `Background window attached`, then `Background result: PASS` and Android validation. A valid existing session does not exercise login.
4. Repeat with the screen locked, then test on other devices. If background host fails, open the notification/dashboard for the visible fallback. Compare logs for the two hosts on the same AP. Android may still show its own sign-in notification.
5. Export the verbose log. It can contain sensitive session data. No automatic upload.

The compact dark UI, NORMAL/FAST switch, diagnostics, log viewer, permissions and 16 MiB private log retention are retained. The only new UI setting is the Background login switch. Successful WebView response bodies and POST bodies are not available through the existing callbacks. The original discovery behavior is preserved, including possible POCO discovery issues.
