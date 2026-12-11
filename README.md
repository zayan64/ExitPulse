# ExitPulse

A lightweight Android **exit-IP, GeoIP, and connection watchdog** with home-screen widgets and a persistent foreground monitor. Built to verify VPN, Tor, or mobile-data exit nodes at a glance with minimal battery and low latency.

![ExitPulse App](docs/app.png)
![ExitPulse Widget](docs/widget.png)

## Download & Install
1. Download the latest `ExitPulse-v*.apk` from [Releases](../../releases).
2. Install the APK on Android 8.0+ (allow *Install unknown apps* if prompted).
3. Grant **Notifications** permission when starting the monitor.
4. Set **App Info → Battery → Unrestricted** so Android does not pause background polling.

## Features
- **Live Exit IP & GeoIP:** Races fast anycast GeoIP endpoints (`ip.sb`, `geojs.io`, `ipinfo.io`, `ipwho.is`) with HTTP keep-alive socket reuse and fast IPv6 detection.
- **Home-Screen Widgets:** Resizable Jetpack Glance widgets showing current IP, city/country, last check time, and response latency (`ms`).
- **Custom Polling Interval:** Configure any interval from `1s` to `59m 59s`.
- **Brushed-Metal UI:** Dark Metal by default with a top-bar Sun/Moon toggle for Light Metal.
- **Custom Endpoint & Formatting:** Choose a built-in GeoIP provider or supply your own JSON endpoint, plus `12h`/`24h` time, country, and place display modes.

## Permissions
- `INTERNET` / `ACCESS_NETWORK_STATE` — Fetch exit IP and detect network switches.
- `FOREGROUND_SERVICE` / `POST_NOTIFICATIONS` — Keep the live monitor running reliably with a persistent status notification.

## Privacy
ExitPulse has **no analytics, ads, or telemetry**. Requests go only to the GeoIP endpoint you select (plus `api6.ipify.org` for IPv6 detection when the primary endpoint returns IPv4).

## License
MIT

## Privacy
See [PRIVACY.md](PRIVACY.md) for the exact network endpoints used and local-only storage details.
