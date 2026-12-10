# ExitPulse

Lightweight Android exit-IP, GeoIP, and connection watchdog with home-screen widgets and a persistent foreground monitor.

## Features
- **Live Exit IP & GeoIP:** Races fast anycast GeoIP endpoints (`ip.sb`, `geojs.io`, `ipinfo.io`, `ipwho.is`) with HTTP keep-alive socket reuse and sub-second IPv6 handling.
- **Brushed-Metal UI:** Dark Metal by default with a top-bar Sun/Moon toggle for Light Metal.
- **Custom Polling Interval:** `1s` to `59m 59s` via precision sliders.
- **Widgets & Notification:** Home-screen widget + persistent status notification with latency (`ms`) readout.
- **Configurable Display:** Preset or custom GeoIP URL, 12h/24h time format, country and city/place display modes.

## Build & Signing (GitHub Actions)
Builds automatically via `.github/workflows/android.yml` (`gradle assembleRelease`).
To sign release APKs with a persistent key so updates install in-place, add these repository secrets under **Settings → Secrets and variables → Actions**:
- `KEYSTORE_B64` — base64-encoded PKCS12/JKS keystore
- `KEYSTORE_PASS` — keystore password
- `KEY_ALIAS` — key alias
- `KEY_PASS` — key password
