# IP Monitor

A lightweight Android home screen widget built with Jetpack Glance for monitoring your active VPN or Tor (Orbot) connection.

## Features
- **2x1 Home Screen Widget:** Displays your current public IP address, city, country, and last updated time (`HH:mm:ss`).
- **Manual & Background Refresh:** Tap the widget's refresh button anytime, or run the foreground service with configurable intervals (`5s`, `10s`, `30s`, `1m`, `2m`, `5m`, `10m`, `20m`).
- **Tor-Friendly Fallbacks:** Automatically falls back across GeoIP providers if an endpoint blocks Tor exit nodes.

## Privacy
- Uses **no analytics**, **no tracking**, and **no GPS / Android location permissions**.
- Location is determined solely by querying public GeoIP APIs from your current exit IP in the following order:
  1. `https://ipinfo.io/json`
  2. `https://get.geojs.io/v1/ip/geo.json`
  3. `https://ipwho.is/`
  4. `https://api.ipify.org?format=json`
