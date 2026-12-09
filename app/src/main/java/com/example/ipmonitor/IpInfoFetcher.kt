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

    suspend fun fetchAndUpdateWidgets(context: Context): Result<IpInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://ipinfo.io/json")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
            }

            try {
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    error("HTTP $code")
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)

                val ip = json.optString("ip", "Unknown")
                val city = json.optString("city", "").ifBlank { "Unknown" }
                val country = json.optString("country", "").ifBlank { "--" }
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

                IpInfo(ip = ip, city = city, country = country, updatedAt = time)
            } finally {
                connection.disconnect()
            }
        }.onSuccess { info ->
            saveToWidgets(context, info.ip, "${info.city}, ${info.country}", info.updatedAt)
        }.onFailure { err ->
            val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            saveToWidgets(context, "Offline / Error", err.localizedMessage ?: "Failed", time)
        }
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
