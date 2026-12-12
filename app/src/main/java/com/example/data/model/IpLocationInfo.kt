package com.example.data.model

import java.util.Locale

data class IpLocationInfo(
  val ip: String,
  val ipVersion: String,
  val city: String,
  val region: String,
  val country: String,
  val countryCode: String,
  val latitude: Double,
  val longitude: Double,
  val asn: String,
  val isp: String,
  val organization: String,
  val timezone: String,
  val utcOffset: String,
  val isVpnDetected: Boolean,
  val transportType: String,
  val localInterfaceIp: String,
  val isMetered: Boolean,
  val latencyMs: Long,
  val providerName: String,
  val checkedAtMillis: Long,
) {
  val locationSummary: String
    get() = listOf(city, region, countryCode).filter { it.isNotBlank() }.joinToString(", ")

  val formattedCoordinates: String
    get() = String.format(Locale.US, "%.4f°, %.4f°", latitude, longitude)

  fun maskedIp(): String {
    if (ip.contains(":")) {
      val parts = ip.split(":")
      return if (parts.size >= 2) "${parts.first()}:••••:••••:${parts.last()}" else "••••:••••"
    }
    val octets = ip.split(".")
    return if (octets.size == 4) "${octets[0]}.•••.•••.${octets[3]}" else "•••.•••.•••"
  }
}

data class DeviceNetworkSnapshot(
  val isConnected: Boolean,
  val hasVpnTransport: Boolean,
  val transportLabel: String,
  val localIp: String,
  val isMetered: Boolean,
  val dnsCount: Int,
)

enum class AppThemeMode {
  SYSTEM,
  DARK,
  LIGHT,
}

enum class WidgetThemeStyle(val displayName: String, val subtitle: String) {
  OBSIDIAN_PULSE("Obsidian Pulse", "Deep slate card with cyan radar glow"),
  EMERALD_SHIELD("Emerald Shield", "High-contrast encrypted node palette"),
  FROST_LIGHT("Porcelain Frost", "Crisp daylight card for bright wallpapers"),
  COMPACT_MONO("Terminal Mono", "Minimalist dark telemetry readout"),
}

data class WidgetPreferences(
  val themeStyle: WidgetThemeStyle = WidgetThemeStyle.OBSIDIAN_PULSE,
  val appThemeMode: AppThemeMode = AppThemeMode.DARK,
  val maskIpOnWidget: Boolean = false,
  val maskIpInApp: Boolean = false,
  val showIspAsn: Boolean = true,
  val showCoordinates: Boolean = true,
  val autoRefreshMinutes: Int = 30,
  val liveMonitorIntervalSeconds: Int = 60,
  val customGeoIpUrl: String = "",
)
