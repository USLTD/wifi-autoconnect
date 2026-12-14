# Adaptor API v1

Adaptors are statically bundled Java implementations. Registration is explicit in AdaptorRegistry. The monitor selects an adaptor using the SSID and security type; a new session validates the fresh redirect and classifies its protocol. Never select a protocol solely from a MAC prefix, location or subnet.

- PortalAdaptor: identity, display name, API version, network matching, portal-origin recognition and session creation.
- PortalSession: immutable per-attempt URL allowlist, request stage labels, DOM readiness, Continue action and status detection.
- LoginEngine: owns network binding, WebView lifecycle, independent HTTPS verification, timing and cancellation.
- MonitorService: owns foreground/background hosts, backoff and network selection. Recognized unsupported protocols stop automatic attempts until network/AP changes or user retries.

TbilisiLovesYouAdaptor supports Cambium cnPilot and the observed XV2-23T GET/POST variants through the original provider page. Cisco-style WebAuth is explicitly unsupported until a complete authorized login capture is available. Do not treat portal success alone as internet connectivity. Do not replay captured session tokens or bypass access requirements.

To add a provider: implement PortalAdaptor and PortalSession, register the adaptor, add sanitized fixtures and tests for both supported and rejected redirects. Keep controller authorization scoped to each session. Adaptor scripts must only interact with their validated provider page. The API is for trusted built-in code, not a sandbox for third-party code.

Run bash ci/test-adaptors.sh with JDK 21 (no Android SDK needed).
