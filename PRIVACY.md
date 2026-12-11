# ExitPulse Privacy Policy

ExitPulse does not collect, sell, or share personal data, and includes no analytics, crash-reporting SDKs, or ads.

## Network Requests
When you refresh manually, use the home-screen widget, or run the monitor, ExitPulse sends standard HTTPS `GET` requests to fetch your current exit IP and GeoIP metadata:
- Built-in endpoints: `ipinfo.io`, `ipwho.is`, `get.geojs.io`, `api.ipify.org`, and `api6.ipify.org` (for IPv6 detection when on IPv4)
- Or a custom GeoIP JSON URL if you configure one in **Advanced Options**

## Local Storage
Preferences (refresh interval, custom endpoint URL, display formatting, and theme choice) and the latest widget state are stored locally on your device using Android `SharedPreferences` and Jetpack DataStore.
