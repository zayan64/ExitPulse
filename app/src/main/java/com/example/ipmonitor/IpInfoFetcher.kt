package com.example.ipmonitor

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.Dispatchers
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

object IpInfoFetcher {

    private val endpoints = listOf(
        "https://ipinfo.io/json",
        "https://get.geojs.io/v1/ip/geo.json",
        "https://ipwho.is/",
        "https://api.ipify.org?format=json"
    )

    suspend fun fetchAndUpdateWidgets(context: Context): Result<IpInfo> = withContext(Dispatchers.IO) {
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        var lastError: Throwable = IllegalStateException("All endpoints failed")

        for (endpoint in endpoints) {
            val attempt = runCatching {
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12_000
                    readTimeout = 12_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "curl/8.5.0")
                }

                try {
                    val code = connection.responseCode
                    if (code != HttpURLConnection.HTTP_OK) {
                        error("HTTP $code")
                    }

                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)

                    val ip = json.optString("ip", "").ifBlank { error("Missing IP") }
                    val city = json.optString("city", "").ifBlank { "Tor / Unknown" }
                    val country = json.optString("country_code", "")
                        .ifBlank { json.optString("country", "--") }

                    IpInfo(ip = ip, city = city, country = country, updatedAt = time)
                } finally {
                    connection.disconnect()
                }
            }

            if (attempt.isSuccess) {
                val info = attempt.getOrThrow()
                saveToWidgets(context, info.ip, "${info.city}, ${info.country}", info.updatedAt)
                return@withContext attempt
            } else {
                lastError = attempt.exceptionOrNull() ?: lastError
            }
        }

        saveToWidgets(context, "Offline / Error", lastError.localizedMessage ?: "Failed", time)
        Result.failure(lastError)
    }

    private suspend fun saveToWidgets(
        context: Context,
        ip: String,
        location: String,
        updatedAt: String
    ) {
        val manager = GlanceAppWidgetManager(context)
        val glanceIds = manager.getGlanceIds(IpWidget::class.java)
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
