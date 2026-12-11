# ExitPulse Privacy Policy

ExitPulse does not collect, sell, or share personal data, and includes no analytics, crash-reporting SDKs, or ads.

## Network Requests
When you refresh manually, use the home-screen widget, or run scheduled background syncs, ExitPulse sends standard HTTPS `GET` requests to fetch your current public exit IP and GeoIP metadata:
- Primary endpoint: `https://ipwho.is/`
- Automatic fallbacks: `https://ipapi.co/json/` and `https://freeipapi.com/api/json`

## Local Storage
Widget preferences (theme style, IP masking, ISP/ASN visibility, coordinate visibility, auto-refresh interval), the latest cached IP snapshot, and your Exit Log history are stored strictly locally on your device using Jetpack DataStore (`exit_pulse_settings`) and Room (`exit_pulse_db`).
