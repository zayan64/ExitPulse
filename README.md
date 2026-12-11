<div align="center">

# ExitPulse

**A lightweight Android exit-IP, GeoIP, and connection watchdog with resizable home-screen widgets and a persistent foreground monitor.**

Built for verifying VPN, Tor, or mobile-data exit nodes at a glance with minimal battery and low latency.

[Download Latest APK](../../releases/latest) · [Privacy Policy](PRIVACY.md) · [MIT License](LICENSE)

<br>

<img src="docs/app.png" width="270" alt="ExitPulse App">
&nbsp;&nbsp;
<img src="docs/widget.png" width="270" alt="ExitPulse Home-Screen Widget">

</div>

## Features
- **Fast Exit IP & GeoIP Racing:** Concurrently races fast anycast GeoIP endpoints (`ipinfo.io`, `ipwho.is`, `get.geojs.io`, `api.ipify.org`) with cancellation-aware sockets and HTTP keep-alive reuse.
- **Zero-Wait IPv6 Detection:** Attaches IPv6 (`api6.ipify.org`) whenever available without delaying the primary GeoIP result.
- **Home-Screen Widgets:** Resizable Jetpack Glance widgets showing your current IP, city/country, IPv6, last check time, and response latency (`ms`) in your system's dynamic theme colors.
- **Custom Polling & Android 15+ Continuity:** Configure any interval from `1s` to `59m 59s`, with automatic `WorkManager` 15-minute background fallback if Android's `dataSync` foreground limit is reached.
- **Brushed-Metal UI:** Dark Metal by default with a top-bar Sun/Moon toggle for Light Metal.
- **Custom Endpoint & Formatting:** Choose built-in GeoIP providers or your own JSON endpoint, plus `12h`/`24h` time, country, and place display modes.

## Download & Install
1. Download the latest `ExitPulse-v*.apk` from [Releases](../../releases).
2. Install the APK on Android 8.0+ (allow *Install unknown apps* if prompted).
3. Grant **Notifications** permission when starting the live monitor.
4. Set **App Info → Battery → Unrestricted** so Android does not pause background polling.

## Permissions & Privacy
- `INTERNET` / `ACCESS_NETWORK_STATE` — Fetch exit IP and detect network or VPN switches.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` / `POST_NOTIFICATIONS` — Keep the live monitor running with a persistent status notification.

See [PRIVACY.md](PRIVACY.md) for the exact endpoints contacted and local-only storage details.
