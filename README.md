# ExitPulse

A lightweight Android **exit-IP, GeoIP, and home-screen widget monitor** built with Jetpack Compose, Room, DataStore, and WorkManager. Built to verify VPN, Tor, Wi-Fi, or mobile-data exit nodes at a glance.

## Download & Install
1. Download the latest `ExitPulse-v*.apk` from [Releases](../../releases).
2. Install the APK on Android 8.0+ (allow *Install unknown apps* if prompted).
3. Updating from `v3.1`–`v3.4` installs cleanly in-place with the same `com.example.ipmonitor` package ID and `ExitPulse` signing key.

## Features (v3.5.0)
- **Live Exit IP & GeoIP Telemetry:** Queries `ipwho.is` with automatic fallback to `ipapi.co` and `freeipapi.com`, showing public IP, city/region/country, coordinates, ASN, ISP, timezone, and response latency (`ms`).
- **Cyber-Cartography UI & Radar Canvas:** Material 3 dark & light themes with an animated `CoordinateRadarCanvas`, Space Grotesk + Plus Jakarta Sans + JetBrains Mono typography, and in-app IP masking.
- **Widget Studio (4 Themes):** Customize your 4×2 home-screen widget (**Obsidian Pulse**, **Emerald Shield**, **Porcelain Frost**, **Terminal Mono**), toggle IP masking, ISP/ASN, coordinates, background refresh interval (`15m`, `30m`, `1h`, or `Manual`), and pin directly to the home screen.
- **Device Network Inspector:** Displays active transport (`VPN • Wi-Fi`, `Cellular`, `Ethernet`), local interface IP, metered status, and DNS server count via `ConnectivityManager`—with no intrusive VPN drop alerts.
- **Exit Log (Room):** Automatically records exit IP changes and lets you filter by **All Exits**, **Encrypted Tunnel**, or **Direct ISP**.

## Permissions
- `INTERNET` / `ACCESS_NETWORK_STATE` — Query public exit IP telemetry and inspect active network transports.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` / `POST_NOTIFICATIONS` — Support short-lived background telemetry syncs cleanly on Android 14+.

## License
MIT

## Privacy
See [PRIVACY.md](PRIVACY.md) for the exact network endpoints used and local-only storage details.
