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
    val city: String,
    val country: String,
    val updatedAt: String
)

object IpWidgetKeys {
    val IP = stringPreferencesKey("ip")
    val LOCATION = stringPreferencesKey("location")
    val UPDATED_AT = stringPreferencesKey("updated_at")
}

object MonitorPrefs {
    private const val PREFS_NAME = "ip_monitor_prefs"
    private const val KEY_INTERVAL_MS = "poll_interval_ms"
    const val DEFAULT_INTERVAL_MS = 2 * 60 * 1000L

    val INTERVAL_OPTIONS = listOf(
        5_000L to "5 sec",
        10_000L to "10 sec",
        30_000L to "30 sec",
        60_000L to "1 min",
        120_000L to "2 min",
        300_000L to "5 min",
        600_000L to "10 min",
        1_200_000L to "20 min"
    )

    fun getIntervalMs(context: Context): Long =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_INTERVAL_MS, DEFAULT_INTERVAL_MS)

    fun setIntervalMs(context: Context, intervalMs: Long) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_INTERVAL_MS, intervalMs)
            .apply()
    }
}

object IpInfoFetcher {

    private val fetchMutex = Mutex()

    private val endpoints = listOf(
        "https://ipinfo.io/json",
        "https://get.geojs.io/v1/ip/geo.json",
        "https://ipwho.is/",
        "https://api.ipify.org?format=json"
    )

    suspend fun fetchAndUpdateWidgets(context: Context): Result<IpInfo> =
        fetchMutex.withLock {
            withContext(Dispatchers.IO) {
                val appContext = context.applicationContext
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                var lastError: Throwable = IllegalStateException("No connection")

                for (endpoint in endpoints) {
                    val attempt = fetchFromEndpoint(endpoint, time)
                    if (attempt.isSuccess) {
                        val info = attempt.getOrThrow()
                        saveToWidgets(
                            appContext,
                            info.ip,
                            "${info.city}, ${info.country}",
                            info.updatedAt
                        )
                        return@withContext attempt
                    } else {
                        lastError = attempt.exceptionOrNull() ?: lastError
                    }
                }

                val shortErr = (lastError.message ?: "Offline").take(28)
                saveToWidgets(appContext, "Offline / Error", shortErr, time)
                Result.failure(lastError)
            }
        }

    private fun fetchFromEndpoint(endpoint: String, time: String): Result<IpInfo> = runCatching {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "curl/8.5.0")
        }

        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("HTTP $code")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            val ip = json.optString("ip", "").trim()
            if (ip.isBlank() || ip.length > 45) {
                throw IllegalStateException("Invalid IP")
            }

            val city = json.optString("city", "").trim().ifBlank { "Tor / Unknown" }
            val country = json.optString("country_code", "").trim()
                .ifBlank { json.optString("country", "--").trim().ifBlank { "--" } }

            IpInfo(ip = ip, city = city, country = country, updatedAt = time)
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun saveToWidgets(
        context: Context,
        ip: String,
        location: String,
        updatedAt: String
    ) {
        runCatching {
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(IpWidget::class.java)
            if (glanceIds.isEmpty()) return

            glanceIds.forEach { glanceId ->
                updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[IpWidgetKeys.IP] = ip
                    prefs[IpWidgetKeys.LOCATION] = location
                    prefs[IpWidgetKeys.UPDATED_AT] = updatedAt
                }
                IpWidget().update(context, glanceId)
            }
        }
    }
}
