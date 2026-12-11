package com.example.ipmonitor

import android.content.Context
import kotlin.coroutines.resume
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.CancellationException
import android.os.Build
import android.net.InetAddresses
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class IpInfo(
    val ip: String,
    val place: String,
    val country: String,
    val ipv6: String?,
    val updatedAt: String,
    val latencyMs: Long = 0L
)

object IpWidgetKeys {
    val IP = stringPreferencesKey("ip")
    val LOCATION = stringPreferencesKey("location")
    val COUNTRY = stringPreferencesKey("country")
    val UPDATED_AT = stringPreferencesKey("updated_at")
    val LATENCY_MS = longPreferencesKey("latency_ms")
    val IPV6 = stringPreferencesKey("ipv6")
    val DARK_METAL = booleanPreferencesKey("dark_metal")
    val LEAK_ALERT = booleanPreferencesKey("leak_alert")
}

object MonitorPrefs {
    private const val PREFS_NAME = "ip_monitor_prefs"
    private const val KEY_INTERVAL_MS = "poll_interval_ms"
    private const val KEY_LEAK_ALERTS = "leak_alerts_enabled"
    private const val KEY_CUSTOM_URL = "custom_geoip_url"
    private const val KEY_TIME_FORMAT = "time_format"
    private const val KEY_COUNTRY_MODE = "country_mode"
    private const val KEY_PLACE_MODE = "place_mode"

    const val DEFAULT_INTERVAL_MS = 2 * 60 * 1000L

    val INTERVAL_OPTIONS = listOf(
        5_000L to "5 sec", 10_000L to "10 sec", 30_000L to "30 sec", 60_000L to "1 min",
        120_000L to "2 min", 300_000L to "5 min", 600_000L to "10 min", 1_200_000L to "20 min"
    )
    val TIME_FORMATS = listOf(
        "HH:mm:ss" to "24h + sec",
        "HH:mm" to "24h",
        "hh:mm:ss a" to "12h + sec",
        "hh:mm a" to "12h"
    )
    val COUNTRY_MODES = listOf("full" to "Full Name", "code" to "ISO Code", "hide" to "Hide")
    val PLACE_MODES = listOf("auto" to "Auto", "city" to "City Only", "hide" to "Hide")
    val GEOIP_PRESETS = listOf(
        "" to "Auto (Fastest)",
        "https://api.ip.sb/geoip" to "ip.sb",
        "https://get.geojs.io/v1/ip/geo.json" to "GeoJS",
        "https://ipwho.is/" to "ipwho.is",
        "https://ipinfo.io/json" to "ipinfo.io",
        "https://ipapi.co/json/" to "ipapi.co",
        "https://reallyfreegeoip.org/json/" to "FreeGeoIP"
    )

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getIntervalMs(c: Context): Long = prefs(c).getLong(KEY_INTERVAL_MS, DEFAULT_INTERVAL_MS)
    fun setIntervalMs(c: Context, v: Long) = prefs(c).edit().putLong(KEY_INTERVAL_MS, v).apply()

    fun isLeakAlertEnabled(c: Context): Boolean = prefs(c).getBoolean(KEY_LEAK_ALERTS, true)
    fun setLeakAlertEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_LEAK_ALERTS, v).apply()

    fun getCustomUrl(c: Context): String = prefs(c).getString(KEY_CUSTOM_URL, "") ?: ""
    fun setCustomUrl(c: Context, v: String) = prefs(c).edit().putString(KEY_CUSTOM_URL, v.trim()).apply()

    fun getTimeFormat(c: Context): String = prefs(c).getString(KEY_TIME_FORMAT, "HH:mm:ss") ?: "HH:mm:ss"
    fun setTimeFormat(c: Context, v: String) = prefs(c).edit().putString(KEY_TIME_FORMAT, v).apply()

    fun getCountryMode(c: Context): String = prefs(c).getString(KEY_COUNTRY_MODE, "full") ?: "full"
    fun setCountryMode(c: Context, v: String) = prefs(c).edit().putString(KEY_COUNTRY_MODE, v).apply()

    fun getPlaceMode(c: Context): String = prefs(c).getString(KEY_PLACE_MODE, "auto") ?: "auto"
    fun setPlaceMode(c: Context, v: String) = prefs(c).edit().putString(KEY_PLACE_MODE, v).apply()
}

object IpInfoFetcher {
    private val ipv4Regex = Regex("""^((25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(25[0-5]|2[0-4]\d|[01]?\d\d?)$""")

    private fun isValidIp(ip: String): Boolean {
        if (ip.isBlank() || ip.length > 45) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return InetAddresses.isNumericAddress(ip)
        }
        if (ipv4Regex.matches(ip)) return true
        return ip.contains(':') && ip.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }
    }
    private val fetchMutex = Mutex()

    suspend fun fetchAndUpdateWidgets(context: Context, leakAlert: Boolean = false): Result<IpInfo> =
        fetchMutex.withLock {
            withContext(Dispatchers.IO) {
                val appContext = context.applicationContext
                val pattern = MonitorPrefs.getTimeFormat(appContext)
                val time = runCatching { SimpleDateFormat(pattern, Locale.getDefault()).format(Date()) }
                    .getOrElse { SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()) }

                val customUrl = MonitorPrefs.getCustomUrl(appContext).trim()
                val v6Deferred = CoroutineScope(Dispatchers.IO).async { fetchIpv6Only() }
                val geoResult = fetchGeoBest(appContext, time, customUrl)
                val mainIp = geoResult.getOrNull()?.ip.orEmpty()
                val v6 = when {
                    geoResult.isFailure || mainIp.contains(":") -> {
                        v6Deferred.cancel()
                        null
                    }
                    v6Deferred.isCompleted -> withTimeoutOrNull(1L) { v6Deferred.await() }
                    else -> null
                }
                val result = geoResult.map { it.copy(ipv6 = v6) }

                result.onSuccess { info ->
                    saveToWidgets(appContext, info.ip, info.place, info.country, info.updatedAt, info.latencyMs, leakAlert, info.ipv6.orEmpty())
                    if (v6 == null && !mainIp.contains(":")) {
                        CoroutineScope(Dispatchers.IO).launch {
                            val lateV6 = withTimeoutOrNull(1_200L) { v6Deferred.await() }
                            v6Deferred.cancel()
                            if (!lateV6.isNullOrBlank()) updateWidgetIpv6(appContext, lateV6)
                        }
                    }
                }.onFailure { err ->
                    val shortErr = (err.message ?: "Offline").take(28)
                    saveToWidgets(appContext, "Offline / Error", shortErr, "", time, 0L, leakAlert)
                }
                result
            }
        }

    suspend fun syncWidgetTheme(context: Context, isDark: Boolean) {
        runCatching {
            val appCtx = context.applicationContext
            val manager = GlanceAppWidgetManager(appCtx)
            manager.getGlanceIds(IpWidget::class.java).forEach { id ->
                updateAppWidgetState(appCtx, id) { prefs ->
                    prefs[IpWidgetKeys.DARK_METAL] = isDark
                }
                IpWidget().update(appCtx, id)
            }
        }
    }

    suspend fun markWidgetLeakAlert(context: Context, isAlert: Boolean) {
        runCatching {
            val manager = GlanceAppWidgetManager(context.applicationContext)
            manager.getGlanceIds(IpWidget::class.java).forEach { id ->
                updateAppWidgetState(context.applicationContext, id) { prefs ->
                    prefs[IpWidgetKeys.LEAK_ALERT] = isAlert
                }
                IpWidget().update(context.applicationContext, id)
            }
        }
    }

    private suspend fun fetchGeoBest(context: Context, time: String, customUrl: String): Result<IpInfo> {
        if (customUrl.isNotBlank()) {
            val uri = runCatching { URI(customUrl) }.getOrNull()
            val scheme = uri?.scheme?.lowercase(Locale.US)
            if ((scheme != "http" && scheme != "https") || uri.host.isNullOrBlank()) {
                return Result.failure(IllegalArgumentException("Invalid custom URL"))
            }
            return fetchFromEndpoint(context, customUrl, time)
        }

        val raced = raceEndpoints(context, listOf("https://api.ip.sb/geoip", "https://get.geojs.io/v1/ip/geo.json"), time)
        if (raced.isSuccess) return raced

        val secondary = fetchFromEndpoint(context, "https://ipwho.is/", time)
        if (secondary.isSuccess) return secondary
        val fallback = fetchFromEndpoint(context, "https://ipinfo.io/json", time)
        if (fallback.isSuccess) return fallback

        return fetchFromEndpoint(context, "https://api.ipify.org?format=json", time)
    }

    private suspend fun raceEndpoints(context: Context, urls: List<String>, time: String): Result<IpInfo> = coroutineScope {
        val deferreds = urls.map { url -> async { fetchFromEndpoint(context, url, time) } }
        var lastErr: Throwable = IllegalStateException("All GeoIP endpoints failed")
        val remaining = deferreds.toMutableList()
        while (remaining.isNotEmpty()) {
            val winner = select { remaining.forEach { d -> d.onAwait { d to it } } }
            remaining.remove(winner.first)
            if (winner.second.isSuccess) {
                remaining.forEach { it.cancel() }
                return@coroutineScope winner.second
            } else {
                lastErr = winner.second.exceptionOrNull() ?: lastErr
            }
        }
        Result.failure(lastErr)
    }

    private suspend fun updateWidgetIpv6(context: Context, ipv6: String) {
        runCatching {
            val manager = GlanceAppWidgetManager(context)
            manager.getGlanceIds(IpWidget::class.java).forEach { id ->
                updateAppWidgetState(context, id) { prefs ->
                    prefs[IpWidgetKeys.IPV6] = ipv6
                }
                IpWidget().update(context, id)
            }
        }
    }

    private suspend fun fetchIpv6Only(): String? = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            var conn: HttpURLConnection? = null
            cont.invokeOnCancellation { runCatching { conn?.disconnect() } }
            val res = runCatching {
                val c = (URL("https://api6.ipify.org?format=json").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 1_500
                    readTimeout = 1_500
                }
                conn = c
                if (cont.isCancelled) throw CancellationException()
                if (c.responseCode != HttpURLConnection.HTTP_OK) {
                    runCatching { c.disconnect() }
                    return@runCatching null
                }
                val ip = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optString("ip", "").trim()
                ip.takeIf { isValidIp(it) && it.contains(":") }
            }.getOrNull()
            if (cont.isActive) cont.resume(res)
        }
    }

    private suspend fun fetchFromEndpoint(context: Context, endpoint: String, time: String): Result<IpInfo> =
        withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { cont ->
                var conn: HttpURLConnection? = null
                cont.invokeOnCancellation { runCatching { conn?.disconnect() } }
                val res = runCatching {
                    val startNs = System.nanoTime()
                    val c = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7_000
                        readTimeout = 7_000
                        instanceFollowRedirects = true
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("User-Agent", "curl/8.5.0")
                    }
                    conn = c
                    if (cont.isCancelled) throw CancellationException()
                    if (c.responseCode != HttpURLConnection.HTTP_OK) {
                        runCatching { c.disconnect() }
                        throw IllegalStateException("HTTP ${c.responseCode}")
                    }
                    val body = c.inputStream.bufferedReader().use { it.readText() }
                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    val json = JSONObject(body)
                    val ip = json.optString("ip", "").ifBlank { json.optString("query", "") }.trim()
                    if (!isValidIp(ip)) throw IllegalStateException("Invalid IP")

                    val rawCountry = json.optString("country", "").trim()
                    val code = json.optString("country_code", "").trim()
                        .ifBlank { json.optString("countryCode", "").trim() }
                        .ifBlank { rawCountry.takeIf { it.length == 2 } ?: "" }
                    val fullCountry = when {
                        code.length == 2 -> Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { code }
                        rawCountry.length > 2 -> rawCountry
                        else -> "Unknown"
                    }

                    val countryDisplay = when (MonitorPrefs.getCountryMode(context)) {
                        "code" -> code.ifBlank { fullCountry }
                        "hide" -> ""
                        else -> fullCountry
                    }

                    val city = json.optString("city", "").trim()
                    val region = json.optString("region", "").ifBlank { json.optString("regionName", "") }.trim()
                    val org = json.optString("organization_name", "").ifBlank { json.optString("org", "") }.trim()
                    val placeDisplay = when (MonitorPrefs.getPlaceMode(context)) {
                        "city" -> city.ifBlank { "Unknown" }
                        "hide" -> ""
                        else -> city.ifBlank { region }.ifBlank { org }.ifBlank { fullCountry }
                    }

                    IpInfo(ip = ip, place = placeDisplay, country = countryDisplay, ipv6 = null, updatedAt = time, latencyMs = latencyMs)
                }
                if (cont.isActive) cont.resume(res)
            }
        }

    private suspend fun saveToWidgets(
        context: Context, ip: String, location: String, country: String, updatedAt: String, latencyMs: Long, leakAlert: Boolean, ipv6: String = ""
    ) {
        runCatching {
            val manager = GlanceAppWidgetManager(context)
            val ids = manager.getGlanceIds(IpWidget::class.java)
            if (ids.isEmpty()) return
            ids.forEach { id ->
                updateAppWidgetState(context, id) { prefs ->
                    prefs[IpWidgetKeys.IP] = ip
                    prefs[IpWidgetKeys.LOCATION] = location
                    prefs[IpWidgetKeys.COUNTRY] = country
                    prefs[IpWidgetKeys.UPDATED_AT] = updatedAt
                    prefs[IpWidgetKeys.LATENCY_MS] = latencyMs
                    prefs[IpWidgetKeys.IPV6] = ipv6
                    prefs[IpWidgetKeys.LEAK_ALERT] = leakAlert
                }
                IpWidget().update(context, id)
            }
        }
    }
}
