package com.example.ipmonitor

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.Dispatchers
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
    val updatedAt: String
)

object IpWidgetKeys {
    val IP = stringPreferencesKey("ip")
    val LOCATION = stringPreferencesKey("location")
    val COUNTRY = stringPreferencesKey("country")
    val UPDATED_AT = stringPreferencesKey("updated_at")
}

object MonitorPrefs {
    private const val PREFS_NAME = "ip_monitor_prefs"
    private const val KEY_INTERVAL_MS = "poll_interval_ms"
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
}

object IpInfoFetcher {
    private val fetchMutex = Mutex()
    @Volatile private var preferredIndex = 0

    private val endpoints = listOf(
        "https://ipinfo.io/json",
        "https://ipwho.is/",
        "https://get.geojs.io/v1/ip/geo.json",
        "https://api.ipify.org?format=json"
    )

    suspend fun fetchAndUpdateWidgets(context: Context): Result<IpInfo> = fetchMutex.withLock {
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            var lastError: Throwable = IllegalStateException("No connection")

            val order = endpoints.indices.sortedBy { if (it == preferredIndex) -1 else it }
            for (idx in order) {
                val attempt = fetchFromEndpoint(endpoints[idx], time)
                if (attempt.isSuccess) {
                    preferredIndex = idx
                    val info = attempt.getOrThrow()
                    saveToWidgets(appContext, info.ip, info.place, info.country, info.updatedAt)
                    return@withContext attempt
                } else {
                    lastError = attempt.exceptionOrNull() ?: lastError
                }
            }
            preferredIndex = 0
            val shortErr = (lastError.message ?: "Offline").take(28)
            saveToWidgets(appContext, "Offline / Error", shortErr, "Disconnected", time)
            Result.failure(lastError)
        }
    }

    private fun fetchFromEndpoint(endpoint: String, time: String): Result<IpInfo> = runCatching {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "curl/8.5.0")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("HTTP ${conn.responseCode}")
            }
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
            val org = json.optString("organization_name", "").trim()
                .ifBlank { json.optString("org", "").trim() }
            val place = city.ifBlank { region }.ifBlank { org }.ifBlank { fullCountry }

            IpInfo(ip = ip, place = place, country = fullCountry, updatedAt = time)
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun saveToWidgets(
        context: Context, ip: String, location: String, country: String, updatedAt: String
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
                }
                IpWidget().update(context, id)
            }
        }
    }
}
