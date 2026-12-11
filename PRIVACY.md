# ExitPulse Privacy Policy

ExitPulse does not collect, sell, or share personal data, and includes no analytics, crash-reporting SDKs, or ads.

## Network Requests
When you refresh manually, use the home-screen widget, or run the monitor, ExitPulse sends standard HTTPS `GET` requests to fetch your current exit IP and GeoIP metadata:
- Default Auto mode: races `api.ip.sb` and `get.geojs.io`, with fallback to `ipwho.is`, `ipinfo.io`, and `api.ipify.org`, plus `api6.ipify.org` for IPv6 detection when on IPv4
- Optional preset or custom GeoIP JSON URL if you select one in **Advanced Options** (`ipapi.co`, `reallyfreegeoip.org`, or your own URL)

## Local Storage
Preferences (refresh interval, custom endpoint URL, display formatting, and theme choice) and the latest widget state are stored locally on your device using Android `SharedPreferences` and Jetpack DataStore.
