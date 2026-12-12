package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.ExitLogEntity
import com.example.data.local.ExitPulseDatabase
import com.example.data.local.WidgetPreferencesStore
import com.example.data.model.AppThemeMode
import com.example.data.model.DeviceNetworkSnapshot
import com.example.data.model.IpLocationInfo
import com.example.data.model.WidgetPreferences
import com.example.data.model.WidgetThemeStyle
import com.example.data.network.DeviceNetworkInspector
import com.example.data.network.NetworkClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject

class ExitPulseRepository private constructor(private val appContext: Context) {

  private val database = ExitPulseDatabase.getInstance(appContext)
  private val exitLogDao = database.exitLogDao()
  val preferencesStore = WidgetPreferencesStore(appContext)

  val historyFlow: Flow<List<ExitLogEntity>> = exitLogDao.observeAllLogs()
  val preferencesFlow: Flow<WidgetPreferences> = preferencesStore.preferencesFlow
  val lastIpInfoFlow: Flow<IpLocationInfo?> = preferencesStore.lastIpInfoFlow

  fun inspectDeviceNetwork(): DeviceNetworkSnapshot = DeviceNetworkInspector.inspect(appContext)

  suspend fun fetchLiveExitPulse(recordInHistory: Boolean = true): Result<IpLocationInfo> =
    withContext(Dispatchers.IO) {
      val networkSnapshot = DeviceNetworkInspector.inspect(appContext)
      if (!networkSnapshot.isConnected) {
        return@withContext Result.failure(IllegalStateException("No active internet connection"))
      }

      val prefs = preferencesStore.getPreferencesSnapshot()
      val customUrl = prefs.customGeoIpUrl.trim()
      val result = if (customUrl.isNotBlank()) {
        queryCustomEndpoint(customUrl, networkSnapshot)
      } else {
        queryProviders(networkSnapshot)
      }

      result.onSuccess { info ->
        preferencesStore.saveLastIpInfo(info)
        if (recordInHistory) {
          val latest = exitLogDao.getLatestLog()
          val shouldInsert = latest == null ||
            latest.ip != info.ip ||
            latest.isVpnDetected != info.isVpnDetected ||
            (info.checkedAtMillis - latest.checkedAtMillis) > 120_000L
          if (shouldInsert) {
            exitLogDao.insertLog(ExitLogEntity.fromDomain(info))
          }
        }
      }
      result
    }

  private fun queryCustomEndpoint(url: String, snapshot: DeviceNetworkSnapshot): Result<IpLocationInfo> =
    runCatching {
      val start = System.currentTimeMillis()
      val raw = NetworkClientFactory.fetchRawJson(url)
      val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
      val json = JSONObject(raw)

      val ip = listOf("ip", "ipAddress", "query", "address")
        .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() } }
        ?: error("Custom endpoint JSON did not contain an IP field")

      val connObj = json.optJSONObject("connection")
      val tzObj = json.optJSONObject("timezone")

      val city = json.optString("city").ifBlank { json.optString("cityName") }
      val region = json.optString("region").ifBlank { json.optString("regionName") }
      val country = json.optString("country").ifBlank {
        json.optString("country_name").ifBlank { json.optString("countryName") }
      }
      val countryCode = json.optString("country_code").ifBlank { json.optString("countryCode") }
      val lat = json.optDouble("latitude", json.optDouble("lat", 0.0)).let { if (it.isNaN()) 0.0 else it }
      val lon = json.optDouble("longitude", json.optDouble("lon", 0.0)).let { if (it.isNaN()) 0.0 else it }

      val asnRaw = connObj?.opt("asn")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
        ?: json.optString("asn")
      val asn = if (asnRaw.isNotBlank() && !asnRaw.startsWith("AS", ignoreCase = true)) {
        "AS$asnRaw"
      } else {
        asnRaw
      }
      val org = connObj?.optString("org").orEmpty().ifBlank {
        json.optString("org").ifBlank { json.optString("organization") }
      }
      val isp = connObj?.optString("isp").orEmpty().ifBlank {
        json.optString("isp").ifBlank { org }
      }
      val timezone = tzObj?.optString("id").orEmpty().ifBlank {
        json.optString("timezone").ifBlank { json.optString("timeZone") }
      }
      val utc = tzObj?.optString("utc").orEmpty().ifBlank { json.optString("utc_offset") }
      val host = runCatching { Uri.parse(url).host }.getOrNull().orEmpty().ifBlank { "Custom" }

      IpLocationInfo(
        ip = ip,
        ipVersion = if (ip.contains(":")) "IPv6" else "IPv4",
        city = city,
        region = region,
        country = country,
        countryCode = countryCode,
        latitude = lat,
        longitude = lon,
        asn = asn,
        isp = isp,
        organization = org,
        timezone = timezone,
        utcOffset = utc,
        isVpnDetected = snapshot.hasVpnTransport || json.optBoolean("isProxy", false),
        transportType = snapshot.transportLabel,
        localInterfaceIp = snapshot.localIp,
        isMetered = snapshot.isMetered,
        latencyMs = elapsed,
        providerName = host,
        checkedAtMillis = System.currentTimeMillis(),
      )
    }

  private suspend fun queryProviders(snapshot: DeviceNetworkSnapshot): Result<IpLocationInfo> {
    // Provider 1: ipwho.is
    runCatching {
      val start = System.currentTimeMillis()
      val res = NetworkClientFactory.ipWhoIsApi.fetchIpInfo()
      val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
      val ip = res.ip?.takeIf { it.isNotBlank() }
      if (res.success != false && ip != null) {
        val asnText = res.connection?.asn?.let { "AS$it" } ?: ""
        return Result.success(
          IpLocationInfo(
            ip = ip,
            ipVersion = res.type ?: if (ip.contains(":")) "IPv6" else "IPv4",
            city = res.city.orEmpty(),
            region = res.region.orEmpty(),
            country = res.country.orEmpty(),
            countryCode = res.countryCode.orEmpty(),
            latitude = res.latitude ?: 0.0,
            longitude = res.longitude ?: 0.0,
            asn = asnText,
            isp = res.connection?.isp ?: res.connection?.org.orEmpty(),
            organization = res.connection?.org.orEmpty(),
            timezone = res.timezone?.id.orEmpty(),
            utcOffset = res.timezone?.utc.orEmpty(),
            isVpnDetected = snapshot.hasVpnTransport,
            transportType = snapshot.transportLabel,
            localInterfaceIp = snapshot.localIp,
            isMetered = snapshot.isMetered,
            latencyMs = elapsed,
            providerName = "ipwho.is",
            checkedAtMillis = System.currentTimeMillis(),
          )
        )
      }
    }

    // Provider 2: ipapi.co
    runCatching {
      val start = System.currentTimeMillis()
      val res = NetworkClientFactory.ipApiCoApi.fetchIpInfo()
      val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
      val ip = res.ip?.takeIf { it.isNotBlank() }
      if (ip != null) {
        return Result.success(
          IpLocationInfo(
            ip = ip,
            ipVersion = res.version ?: if (ip.contains(":")) "IPv6" else "IPv4",
            city = res.city.orEmpty(),
            region = res.region.orEmpty(),
            country = res.countryName.orEmpty(),
            countryCode = res.countryCode.orEmpty(),
            latitude = res.latitude ?: 0.0,
            longitude = res.longitude ?: 0.0,
            asn = res.asn.orEmpty(),
            isp = res.org.orEmpty(),
            organization = res.org.orEmpty(),
            timezone = res.timezone.orEmpty(),
            utcOffset = res.utcOffset.orEmpty(),
            isVpnDetected = snapshot.hasVpnTransport,
            transportType = snapshot.transportLabel,
            localInterfaceIp = snapshot.localIp,
            isMetered = snapshot.isMetered,
            latencyMs = elapsed,
            providerName = "ipapi.co",
            checkedAtMillis = System.currentTimeMillis(),
          )
        )
      }
    }

    // Provider 3: freeipapi.com
    val fallback = runCatching {
      val start = System.currentTimeMillis()
      val res = NetworkClientFactory.freeIpApi.fetchIpInfo()
      val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
      val ip = res.ipAddress?.takeIf { it.isNotBlank() }
        ?: error("No public IP returned by telemetry providers")
      IpLocationInfo(
        ip = ip,
        ipVersion = if (res.ipVersion == 6 || ip.contains(":")) "IPv6" else "IPv4",
        city = res.cityName.orEmpty(),
        region = res.regionName.orEmpty(),
        country = res.countryName.orEmpty(),
        countryCode = res.countryCode.orEmpty(),
        latitude = res.latitude ?: 0.0,
        longitude = res.longitude ?: 0.0,
        asn = "",
        isp = "",
        organization = "",
        timezone = res.timeZone.orEmpty(),
        utcOffset = "",
        isVpnDetected = snapshot.hasVpnTransport || (res.isProxy == true),
        transportType = snapshot.transportLabel,
        localInterfaceIp = snapshot.localIp,
        isMetered = snapshot.isMetered,
        latencyMs = elapsed,
        providerName = "freeipapi",
        checkedAtMillis = System.currentTimeMillis(),
      )
    }
    return fallback
  }

  suspend fun deleteLog(id: Long) = exitLogDao.deleteById(id)

  suspend fun deleteLogByTimestamp(checkedAtMillis: Long) =
    exitLogDao.deleteByTimestamp(checkedAtMillis)

  suspend fun clearHistory() = exitLogDao.clearAll()

  suspend fun updateWidgetTheme(style: WidgetThemeStyle) = preferencesStore.setThemeStyle(style)

  suspend fun setAppThemeMode(mode: AppThemeMode) = preferencesStore.setAppThemeMode(mode)

  suspend fun setMaskIpOnWidget(masked: Boolean) = preferencesStore.setMaskIpOnWidget(masked)

  suspend fun setMaskIpInApp(masked: Boolean) = preferencesStore.setMaskIpInApp(masked)

  suspend fun setShowIspAsn(show: Boolean) = preferencesStore.setShowIspAsn(show)

  suspend fun setShowCoordinates(show: Boolean) = preferencesStore.setShowCoordinates(show)

  suspend fun setAutoRefreshMinutes(minutes: Int) = preferencesStore.setAutoRefreshMinutes(minutes)

  suspend fun setLiveMonitorIntervalSeconds(seconds: Int) =
    preferencesStore.setLiveMonitorIntervalSeconds(seconds)

  suspend fun setCustomGeoIpUrl(url: String) = preferencesStore.setCustomGeoIpUrl(url)

  val historyDomainFlow: Flow<List<IpLocationInfo>> =
    historyFlow.map { list -> list.map { it.toDomain() } }

  companion object {
    @Volatile private var instance: ExitPulseRepository? = null

    fun getInstance(context: Context): ExitPulseRepository {
      return instance ?: synchronized(this) {
        instance ?: ExitPulseRepository(context.applicationContext).also { instance = it }
      }
    }
  }
}
