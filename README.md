# IP Monitor

A lightweight, ad-free Android home screen widget built with **Jetpack Glance** and **Material You** for monitoring your active VPN or Tor (Orbot) connection.

## Features
- **Responsive Widget (`1x2`, `2x1`, `2x2`):** Displays your public exit IP, city/region (or ISP fallback), full country name, and last updated timestamp (`HH:mm:ss`).
- **Instant Drop Detection:** Uses Android's `ConnectivityManager` network callback to refresh immediately whenever a VPN or Tor tunnel connects or disconnects.
- **Configurable Polling Intervals:** Choose from `5 sec`, `10 sec`, `30 sec`, `1 min`, `2 min`, `5 min`, `10 min`, or `20 min` inside the app.
- **Tor-Friendly Fallbacks & Caching:** Automatically remembers the last working GeoIP endpoint to avoid repeated `403` delays on Tor exit nodes, with a `city → region → org → country` fallback chain so it never shows `Unknown`.
- **Manual Refresh & Notification:** Refresh directly from the widget, or track your live exit IP in the persistent foreground notification.

## Privacy
- **No analytics, no tracking, and no GPS / Android location permissions.**
- Location is estimated solely from your current exit IP by querying public GeoIP APIs in order:
  1. `https://ipinfo.io/json`
  2. `https://ipwho.is/`
  3. `https://get.geojs.io/v1/ip/geo.json`
  4. `https://api.ipify.org?format=json`

## Building
Open the project in Android Studio and build, or grab the latest APK from the **Actions** tab (`Build Android APK` → **Artifacts** → `ip-monitor-debug-apk`).
