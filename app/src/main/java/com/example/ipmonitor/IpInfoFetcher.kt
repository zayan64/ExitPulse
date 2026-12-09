package com.example.ipmonitor

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class IpInfo(
    val ip: String,
    val place: String,
    val country: String,
    val ipv6: String?,
    val updatedAt: String
)

object IpWidgetKeys {
    val IP = stringPreferencesKey("ip")
    val LOCATION = stringPreferencesKey("location")
    val COUNTRY = stringPreferencesKey("country")
    val UPDATED_AT = stringPreferencesKey("updated_at")
    val LEAK_ALERT = booleanPreferencesKey("leak_alert")
}

object MonitorPrefs {
    private const val PREFS_NAME = "ip_monitor_prefs"
    private const val KEY_INTERVAL_MS = "poll_interval_ms"
    private const val KEY_LEAK_ALERTS = "leak_alerts_enabled"
    const val DEFAULT_INTERVAL_MS = 2 * 60 * 1000L

    val INTERVAL_OPTIONS = listOf(
        5_000L to "5 sec", 10_000L to "10 sec", 30_000L to "30 sec", 60_000L to "1 min",
        120_000L to "2 min", 300_000L to "5 min", 600_000L to "10 min", 1_200_000L to "20 min"
    )

    fun getIntervalMs(context: Context): Long =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_INTERVAL_MS, DEFAULT_INTERVAL_MS)

    fun setIntervalMs(context: Context, intervalMs: Long) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putLong(KEY_INTERVAL_MS, intervalMs).apply()
    }

    fun isLeakAlertEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LEAK_ALERTS, true)

    fun setLeakAlertEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LEAK_ALERTS, enabled).apply()
    }
}

object IpInfoFetcher {
    private val fetchMutex = Mutex()
    @Volatile private var skipIpInfo = false

    suspend fun fetchAndUpdateWidgets(context: Context, leakAlert: Boolean = false): Result<IpInfo> =
        fetchMutex.withLock {
            withContext(Dispatchers.IO) {
                val appContext = context.applicationContext
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

                val ipv6Job = coroutineScope {
                    val v6Deferred = async { fetchIpv6Only() }
                    val geoResult = fetchGeoBest(time)
                    val v6 = runCatching { v6Deferred.await() }.getOrNull()
                    geoResult.map { it.copy(ipv6 = v6) }
                }

                ipv6Job.onSuccess { info ->
                    saveToWidgets(appContext, info.ip, info.place, info.country, info.updatedAt, leakAlert)
                }.onFailure { err ->
                    val shortErr = (err.message ?: "Offline").take(28)
                    saveToWidgets(appContext, "Offline / Error", shortErr, "Disconnected", time, leakAlert)
                }
                ipv6Job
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

    private suspend fun fetchGeoBest(time: String): Result<IpInfo> {
        if (!skipIpInfo) {
            val primary = fetchFromEndpoint("https://ipinfo.io/json", time)
            if (primary.isSuccess) return primary
            skipIpInfo = true
        }

        val raced = raceEndpoints(listOf("https://ipwho.is/", "https://get.geojs.io/v1/ip/geo.json"), time)
        if (raced.isSuccess) return raced

        skipIpInfo = false
        val fallback = fetchFromEndpoint("https://ipinfo.io/json", time)
        if (fallback.isSuccess) return fallback

        return fetchFromEndpoint("https://api.ipify.org?format=json", time)
    }

    private suspend fun raceEndpoints(urls: List<String>, time: String): Result<IpInfo> = coroutineScope {
        val deferreds = urls.map { url -> async { fetchFromEndpoint(url, time) } }
        var lastErr: Throwable = IllegalStateException("All GeoIP endpoints failed")
        val remaining = deferreds.toMutableList()

        while (remaining.isNotEmpty()) {
            val winner = select {
                remaining.forEach { d -> d.onAwait { d to it } }
            }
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

    private fun fetchIpv6Only(): String? = runCatching {
        val conn = (URL("https://api6.ipify.org?format=json").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 3_000
            readTimeout = 3_000
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
            val ip = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optString("ip", "").trim()
            ip.takeIf { it.contains(":") }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun fetchFromEndpoint(endpoint: String, time: String): Result<IpInfo> = runCatching {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = 7_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "curl/8.5.0")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IllegalStateException("HTTP ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val ip = json.optString("ip", "").trim()
            if (ip.isBlank() || ip.length > 45) throw IllegalStateException("Invalid IP")

            val code = json.optString("country_code", "").trim()
                .ifBlank { json.optString("country", "").trim().takeIf { it.length == 2 } ?: "" }
            val fullCountry = when {
                code.length == 2 -> Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { code }
                json.optString("country", "").trim().length > 2 -> json.optString("country", "").trim()
                else -> "Unknown Country"
            }

            val city = json.optString("city", "").trim()
            val region = json.optString("region", "").trim()
            val org = json.optString("organization_name", "").trim().ifBlank { json.optString("org", "").trim() }
            val place = city.ifBlank { region }.ifBlank { org }.ifBlank { fullCountry }

            IpInfo(ip = ip, place = place, country = fullCountry, ipv6 = null, updatedAt = time)
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun saveToWidgets(
        context: Context, ip: String, location: String, country: String, updatedAt: String, leakAlert: Boolean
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
                    prefs[IpWidgetKeys.LEAK_ALERT] = leakAlert
                }
                IpWidget().update(context, id)
            }
        }
    }
}
