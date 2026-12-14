# Portal Test 0.2

Small native Java Android test harness for the open `Tbilisi Loves You` Wi-Fi portal. Android 12+; target API 34, compile API 35. No Gradle, root, Shizuku, VPN, Accessibility, or background service. The UI is intentionally basic: network status, test selector, Run/Stop/Copy/Clear, timestamped log and the original portal page in a WebView.

## Build in Termux

In a Bash shell, with working internet:

```sh
pkg update
pkg install openjdk-21 aapt aapt2 apksigner curl unzip zip
termux-setup-storage
cd "$HOME"
unzip -o ~/storage/downloads/portal-test-v0.2.zip
cd portal-test
bash build.sh
termux-open --view --content-type application/vnd.android.package-archive build/portal-test.apk
```

The script uses installed Android platform tools, downloads Android 35's platform JAR and a Java D8/R8 tool if not already available, compiles Java, builds DEX, packages, aligns, signs and verifies. Keep `.cache/local-signing.p12` to install later versions as updates. Set `ANDROID_JAR` to an existing API 35 SDK jar to avoid the platform download. If `zipalign` is missing, install the Termux package supplying it (normally `aapt`).

## Tests

Use one fresh unauthenticated Wi-Fi session per run. Do not assume disconnect/reconnect invalidates the operator's session. If the app says ALREADY ONLINE, the run is not valid. Wait until the portal actually requires login again. Do not change your MAC address to force another session. Run A or B first. Accelerated tests are intended only where the network operator permits such testing.

| Mode | Continue | Countdown | Brand transition |
| --- | --- | --- | --- |
| A | Manual | Original | Original |
| B | Automatic | Original | Original |
| C | Automatic | Original | Immediate |
| D | Automatic | At most 2 s | Original |
| E | Automatic | 0 s | Original |
| F | Automatic | 0 s | Immediate |

All modes retain the real session registration, brand-view request, session confirmation, dynamically generated login form, AP authentication, and server verification. No credential replay, hardcoded client identifiers, fabricated responses, or forced network validation. Mode C/F advances the visual transition callback; it does not omit the brand-view API request. This is a timing comparison, not a way to defeat server-side access control. If the server requires the full time, the shortened test can fail. The app does not retry the shortened flow automatically.

1. Grant precise location access and ensure Android Location is enabled (needed for SSID identification).
2. Join the open target Wi-Fi and wait for Sign In.
3. Open Portal Test; choose a mode; tap Run. In A, tap Continue on the actual portal page; in others leave the screen alone.
4. Keep the app in the foreground. Stop cancels a test; leaving the app also cancels it. After a pass/fail, Copy log. Logs from multiple runs accumulate until Clear or process exit.
5. Save the copied text externally or share it for analysis. No captured session token, MAC, IP, cookie, POST body or URL query is included in the test log.

## How the result is determined

- Identify the open SSID from a location-aware Wi-Fi `NetworkCallback`.
- Reject networks Android has already validated before starting. The initial HTTPS preflight is removed because it can stall on captive networks.
- Bind the process to the target Wi-Fi first, then load the original HTTP connectivity check in WebView, matching the successful capture. Require `delta-comm.connect`, the target SSID query parameter, and the session-provided private `ga_srvr` address on arrival. Only the portal and matching private AP login endpoint are allowed by the WebView navigation/resource callbacks (these callbacks are not a complete security sandbox; some redirects may not be intercepted).
- Recognize the captured Cambium page structure, then perform the chosen test using the page's actual click handler. No JavaScript bridge or WebView debugging is exposed. Automatic modes disable touch to prevent accidental double-clicks.
- Record observed request stages, portal UI status, and HTTP errors. WebView callbacks may omit some POST requests or redirect hops. These are diagnostics, not authentication proof.
- A PASS requires an exact HTTPS 204 with normal TLS validation, through the target `Network` rather than the default network, without following redirects. Request Android to re-evaluate connectivity afterward. Verification is polled approximately every 0.7 seconds (plus network response time); measured time is an upper bound, not precise server completion time. Manual click time is approximated by the first observed brand-view request. The test stops after 45 seconds.
- An already authenticated session that Android has not yet validated, or one that becomes active independently during the test, could still confound the result. Use a fresh captive session. Avoid the Android sign-in window or other portal apps during runs. A failed Google probe can also cause a false negative even if the portal authenticated correctly.

## Scope and limitations

The supplied capture exposed a timer value of 5 seconds and a CSS transition with an 800 ms fallback. The page uses a client-side `waitThenConnect`, then obtains credentials from the server. No conclusion about server timing enforcement can be made from one successful capture. This harness is foreground-only, and intentionally does not yet include auto-start, continuous monitoring, or a headless HTTP implementation. The portal itself uses plain HTTP, so the SSID/hostname checks reduce accidental mismatches but do not prove operator authenticity.

No Android SDK or phone was available in the creation environment. Build script syntax and manifest XML were validated, but the APK has not been built or run here. On-device compilation and live Wi-Fi testing are still required.
