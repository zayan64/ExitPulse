package com.example.ipmonitor

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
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
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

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
    private val fetchMutex = Mutex()
    private val raceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun fetchAndUpdateWidgets(context: Context, leakAlert: Boolean = false): Result<IpInfo> =
        fetchMutex.withLock {
            withContext(Dispatchers.IO) {
                val appContext = context.applicationContext
                val pattern = MonitorPrefs.getTimeFormat(appContext)
                val time = runCatching { SimpleDateFormat(pattern, Locale.getDefault()).format(Date()) }
                    .getOrElse { SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()) }

                val customUrl = MonitorPrefs.getCustomUrl(appContext).trim()
                val result = coroutineScope {
                    val v6Deferred = if (customUrl.isBlank()) async { fetchIpv6Only() } else null
                    val t0 = android.os.SystemClock.elapsedRealtime()
                    val geoResult = fetchGeoBest(appContext, time, customUrl)
                    val ms = (android.os.SystemClock.elapsedRealtime() - t0).coerceAtLeast(1L)
                    val v6 = runCatching { v6Deferred?.await() }.getOrNull()
                    geoResult.map { it.copy(ipv6 = v6?.takeIf { addr -> addr != it.ip }, latencyMs = ms) }
                }

                result.onSuccess { info ->
                    saveToWidgets(appContext, info.ip, info.place, info.country, info.updatedAt, info.latencyMs, leakAlert)
                }.onFailure { err ->
                    val shortErr = (err.message ?: "Offline").take(28)
                    saveToWidgets(appContext, "Offline / Error", shortErr, "", time, 0L, leakAlert)
                }
                result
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

    private suspend fun raceEndpoints(context: Context, urls: List<String>, time: String): Result<IpInfo> {
        val winner = CompletableDeferred<Result<IpInfo>>()
        val remaining = AtomicInteger(urls.size)
        val lastErr = AtomicReference<Throwable>(IllegalStateException("All GeoIP endpoints failed"))
        urls.forEach { url ->
            raceScope.launch {
                val res = fetchFromEndpoint(context, url, time)
                if (res.isSuccess) winner.complete(res)
                else {
                    res.exceptionOrNull()?.let { lastErr.set(it) }
                    if (remaining.decrementAndGet() == 0) winner.complete(Result.failure(lastErr.get()))
                }
            }
        }
        return winner.await()
    }

    private fun fetchIpv6Only(): String? = runCatching {
        val conn = (URL("https://api6.ipify.org?format=json").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 3_000; readTimeout = 3_000
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
            val ip = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optString("ip", "").trim()
            ip.takeIf { it.contains(":") }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun fetchFromEndpoint(context: Context, endpoint: String, time: String): Result<IpInfo> = runCatching {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 7_000; readTimeout = 7_000; instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json"); setRequestProperty("User-Agent", "curl/8.5.0")
        }
        try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            val json = if (body.startsWith("{")) JSONObject(body) else null
            val ip = if (json != null) {
                json.optString("ip", "").ifBlank { json.optString("query", "") }.trim()
            } else {
                body.lineSequence().firstOrNull()?.trim().orEmpty()
            }
            if (ip.isBlank() || ip.length > 45 || !ip.matches(Regex("[0-9a-fA-F:.]+")) || (!ip.contains('.') && !ip.contains(':'))) {
                throw IllegalStateException("Invalid IP")
            }

            val rawCountry = json?.optString("country", "")?.trim().orEmpty()
            val code = json?.optString("country_code", "")?.trim().orEmpty()
                .ifBlank { json?.optString("countryCode", "")?.trim().orEmpty() }
                .ifBlank { rawCountry.takeIf { it.length == 2 }.orEmpty() }
            val fullCountry = when {
                code.length == 2 -> Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { code }
                rawCountry.length > 2 -> rawCountry
                else -> ""
            }

            val countryDisplay = when (MonitorPrefs.getCountryMode(context)) {
                "code" -> code.ifBlank { fullCountry }
                "hide" -> ""
                else -> fullCountry
            }

            val city = json?.optString("city", "")?.trim().orEmpty()
            val region = json?.optString("region", "")?.ifBlank { json?.optString("regionName", "") }?.ifBlank { json?.optString("region_name", "") }?.trim().orEmpty()
            val org = json?.optString("organization_name", "")?.ifBlank { json?.optString("organization", "") }?.ifBlank { json?.optString("org", "") }?.trim().orEmpty()
            val placeDisplay = when (MonitorPrefs.getPlaceMode(context)) {
                "city" -> city
                "hide" -> ""
                else -> city.ifBlank { region }.ifBlank { org }.ifBlank { fullCountry }
            }

            IpInfo(ip = ip, place = placeDisplay, country = countryDisplay, ipv6 = null, updatedAt = time)
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun saveToWidgets(
        context: Context, ip: String, location: String, country: String, updatedAt: String, latencyMs: Long, leakAlert: Boolean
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
                    prefs[IpWidgetKeys.LEAK_ALERT] = leakAlert
                }
                IpWidget().update(context, id)
            }
        }
    }
}
