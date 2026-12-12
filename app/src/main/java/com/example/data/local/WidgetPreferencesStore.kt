package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeMode
import com.example.data.model.IpLocationInfo
import com.example.data.model.WidgetPreferences
import com.example.data.model.WidgetThemeStyle
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.exitPulseDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "exit_pulse_settings"
)

class WidgetPreferencesStore(private val context: Context) {

  private object Keys {
    val THEME_STYLE = stringPreferencesKey("widget_theme_style")
    val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
    val MASK_IP_WIDGET = booleanPreferencesKey("mask_ip_widget")
    val MASK_IP_APP = booleanPreferencesKey("mask_ip_app")
    val SHOW_ISP_ASN = booleanPreferencesKey("show_isp_asn")
    val SHOW_COORDINATES = booleanPreferencesKey("show_coordinates")
    val AUTO_REFRESH_MINUTES = intPreferencesKey("auto_refresh_minutes")
    val LIVE_MONITOR_SECONDS = intPreferencesKey("live_monitor_seconds")
    val CUSTOM_GEOIP_URL = stringPreferencesKey("custom_geoip_url")

    val LAST_IP = stringPreferencesKey("last_ip")
    val LAST_IP_VERSION = stringPreferencesKey("last_ip_version")
    val LAST_CITY = stringPreferencesKey("last_city")
    val LAST_REGION = stringPreferencesKey("last_region")
    val LAST_COUNTRY = stringPreferencesKey("last_country")
    val LAST_COUNTRY_CODE = stringPreferencesKey("last_country_code")
    val LAST_LAT = doublePreferencesKey("last_lat")
    val LAST_LON = doublePreferencesKey("last_lon")
    val LAST_ASN = stringPreferencesKey("last_asn")
    val LAST_ISP = stringPreferencesKey("last_isp")
    val LAST_ORG = stringPreferencesKey("last_org")
    val LAST_TIMEZONE = stringPreferencesKey("last_timezone")
    val LAST_UTC = stringPreferencesKey("last_utc")
    val LAST_VPN = booleanPreferencesKey("last_vpn")
    val LAST_TRANSPORT = stringPreferencesKey("last_transport")
    val LAST_LOCAL_IP = stringPreferencesKey("last_local_ip")
    val LAST_METERED = booleanPreferencesKey("last_metered")
    val LAST_LATENCY = longPreferencesKey("last_latency")
    val LAST_PROVIDER = stringPreferencesKey("last_provider")
    val LAST_CHECKED_AT = longPreferencesKey("last_checked_at")
  }

  private val safeData: Flow<Preferences> =
    context.exitPulseDataStore.data.catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }

  val preferencesFlow: Flow<WidgetPreferences> = safeData.map { prefs ->
    val styleName = prefs[Keys.THEME_STYLE]
    val style = WidgetThemeStyle.entries.firstOrNull { it.name == styleName }
      ?: WidgetThemeStyle.OBSIDIAN_PULSE
    val appThemeName = prefs[Keys.APP_THEME_MODE]
    val appTheme = AppThemeMode.entries.firstOrNull { it.name == appThemeName }
      ?: AppThemeMode.DARK
    val liveSec = (prefs[Keys.LIVE_MONITOR_SECONDS] ?: 60).coerceIn(10, 1800)
    WidgetPreferences(
      themeStyle = style,
      appThemeMode = appTheme,
      maskIpOnWidget = prefs[Keys.MASK_IP_WIDGET] ?: false,
      maskIpInApp = prefs[Keys.MASK_IP_APP] ?: false,
      showIspAsn = prefs[Keys.SHOW_ISP_ASN] ?: true,
      showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
      autoRefreshMinutes = prefs[Keys.AUTO_REFRESH_MINUTES] ?: 30,
      liveMonitorIntervalSeconds = liveSec,
      customGeoIpUrl = prefs[Keys.CUSTOM_GEOIP_URL] ?: "",
    )
  }

  val lastIpInfoFlow: Flow<IpLocationInfo?> = safeData.map { prefs ->
    val ip = prefs[Keys.LAST_IP] ?: return@map null
    IpLocationInfo(
      ip = ip,
      ipVersion = prefs[Keys.LAST_IP_VERSION] ?: "IPv4",
      city = prefs[Keys.LAST_CITY] ?: "",
      region = prefs[Keys.LAST_REGION] ?: "",
      country = prefs[Keys.LAST_COUNTRY] ?: "",
      countryCode = prefs[Keys.LAST_COUNTRY_CODE] ?: "",
      latitude = prefs[Keys.LAST_LAT] ?: 0.0,
      longitude = prefs[Keys.LAST_LON] ?: 0.0,
      asn = prefs[Keys.LAST_ASN] ?: "",
      isp = prefs[Keys.LAST_ISP] ?: "",
      organization = prefs[Keys.LAST_ORG] ?: "",
      timezone = prefs[Keys.LAST_TIMEZONE] ?: "",
      utcOffset = prefs[Keys.LAST_UTC] ?: "",
      isVpnDetected = prefs[Keys.LAST_VPN] ?: false,
      transportType = prefs[Keys.LAST_TRANSPORT] ?: "Network",
      localInterfaceIp = prefs[Keys.LAST_LOCAL_IP] ?: "—",
      isMetered = prefs[Keys.LAST_METERED] ?: false,
      latencyMs = prefs[Keys.LAST_LATENCY] ?: 0L,
      providerName = prefs[Keys.LAST_PROVIDER] ?: "",
      checkedAtMillis = prefs[Keys.LAST_CHECKED_AT] ?: 0L,
    )
  }

  suspend fun getPreferencesSnapshot(): WidgetPreferences = preferencesFlow.first()

  suspend fun getLastIpInfoSnapshot(): IpLocationInfo? = lastIpInfoFlow.first()

  suspend fun getLiveMonitorIntervalMsSnapshot(): Long =
    getPreferencesSnapshot().liveMonitorIntervalSeconds.coerceIn(10, 1800) * 1000L

  suspend fun setThemeStyle(style: WidgetThemeStyle) {
    context.exitPulseDataStore.edit { it[Keys.THEME_STYLE] = style.name }
  }

  suspend fun setAppThemeMode(mode: AppThemeMode) {
    context.exitPulseDataStore.edit { it[Keys.APP_THEME_MODE] = mode.name }
  }

  suspend fun setMaskIpOnWidget(masked: Boolean) {
    context.exitPulseDataStore.edit { it[Keys.MASK_IP_WIDGET] = masked }
  }

  suspend fun toggleMaskIpOnWidget(): Boolean {
    var updated = false
    context.exitPulseDataStore.edit { prefs ->
      updated = !(prefs[Keys.MASK_IP_WIDGET] ?: false)
      prefs[Keys.MASK_IP_WIDGET] = updated
    }
    return updated
  }

  suspend fun setMaskIpInApp(masked: Boolean) {
    context.exitPulseDataStore.edit { it[Keys.MASK_IP_APP] = masked }
  }

  suspend fun setShowIspAsn(show: Boolean) {
    context.exitPulseDataStore.edit { it[Keys.SHOW_ISP_ASN] = show }
  }

  suspend fun setShowCoordinates(show: Boolean) {
    context.exitPulseDataStore.edit { it[Keys.SHOW_COORDINATES] = show }
  }

  suspend fun setAutoRefreshMinutes(minutes: Int) {
    context.exitPulseDataStore.edit { it[Keys.AUTO_REFRESH_MINUTES] = minutes }
  }

  suspend fun setLiveMonitorIntervalSeconds(seconds: Int) {
    context.exitPulseDataStore.edit {
      it[Keys.LIVE_MONITOR_SECONDS] = seconds.coerceIn(10, 1800)
    }
  }

  suspend fun setCustomGeoIpUrl(url: String) {
    context.exitPulseDataStore.edit { it[Keys.CUSTOM_GEOIP_URL] = url.trim() }
  }

  suspend fun saveLastIpInfo(info: IpLocationInfo) {
    context.exitPulseDataStore.edit { prefs ->
      prefs[Keys.LAST_IP] = info.ip
      prefs[Keys.LAST_IP_VERSION] = info.ipVersion
      prefs[Keys.LAST_CITY] = info.city
      prefs[Keys.LAST_REGION] = info.region
      prefs[Keys.LAST_COUNTRY] = info.country
      prefs[Keys.LAST_COUNTRY_CODE] = info.countryCode
      prefs[Keys.LAST_LAT] = info.latitude
      prefs[Keys.LAST_LON] = info.longitude
      prefs[Keys.LAST_ASN] = info.asn
      prefs[Keys.LAST_ISP] = info.isp
      prefs[Keys.LAST_ORG] = info.organization
      prefs[Keys.LAST_TIMEZONE] = info.timezone
      prefs[Keys.LAST_UTC] = info.utcOffset
      prefs[Keys.LAST_VPN] = info.isVpnDetected
      prefs[Keys.LAST_TRANSPORT] = info.transportType
      prefs[Keys.LAST_LOCAL_IP] = info.localInterfaceIp
      prefs[Keys.LAST_METERED] = info.isMetered
      prefs[Keys.LAST_LATENCY] = info.latencyMs
      prefs[Keys.LAST_PROVIDER] = info.providerName
      prefs[Keys.LAST_CHECKED_AT] = info.checkedAtMillis
    }
  }
}
