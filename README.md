<div align="center">

# ExitPulse

**A lightweight Android exit-IP, GeoIP, and home-screen widget monitor.**

Built to verify VPN, Tor, or mobile-data exit nodes at a glance with low latency and minimal battery impact.

[Download Latest APK](../../releases/latest) · [Privacy Policy](PRIVACY.md) · [MIT License](LICENSE)

<br>

<img src="docs/app.png" width="270" alt="ExitPulse App">
&nbsp;&nbsp;
<img src="docs/widget.png" width="270" alt="ExitPulse Widget">

</div>

## Features
- **Fast Exit IP & GeoIP:** Concurrently races `api.ip.sb` and `get.geojs.io` with cancellation-aware sockets and HTTP keep-alive reuse, falling back to `ipwho.is`, `ipinfo.io`, and `api.ipify.org`, plus non-blocking IPv6 detection (`api6.ipify.org`).
- **Home-Screen Widgets:** Resizable Jetpack Glance widgets showing your current IP, city/country, IPv6 (on wide widgets), last check time, and response latency (`ms`) in your system's dynamic theme colors.
- **Custom Polling & Android 15+ Continuity:** Configure any interval from `1s` to `59m 59s`, with automatic 15-minute `WorkManager` background updates if Android's `dataSync` foreground limit is reached.
- **Brushed-Metal UI:** Dark Metal by default with a top-bar Sun/Moon toggle for Light Metal.
- **Custom Endpoint & Formatting:** Choose built-in GeoIP presets (`ip.sb`, `GeoJS`, `ipwho.is`, `ipinfo.io`, `ipapi.co`, `FreeGeoIP`) or your own JSON URL, plus `12h`/`24h` time, country, and place display modes.

## Download & Install
1. Download the latest `ExitPulse-v*.apk` from [Releases](../../releases).
2. Install on Android 8.0+ (allow *Install unknown apps* if prompted).
3. Grant **Notifications** permission when starting the live monitor.
4. Set **App Info → Battery → Unrestricted** so Android does not pause background polling.

## Permissions & Privacy
- `INTERNET` / `ACCESS_NETWORK_STATE` — Fetch exit IP and detect network switches.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` / `POST_NOTIFICATIONS` — Keep the live monitor running with a persistent status notification.

See [PRIVACY.md](PRIVACY.md) for the exact network endpoints used and local-only storage details.
