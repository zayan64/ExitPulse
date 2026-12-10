package com.example.ipmonitor

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

class IpWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(56.dp, 100.dp), DpSize(110.dp, 40.dp), DpSize(110.dp, 100.dp), DpSize(220.dp, 100.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { GlanceTheme { IpWidgetContent() } }
    }
}

@Composable
private fun IpWidgetContent() {
    val prefs = currentState<Preferences>()
    val ip = prefs[IpWidgetKeys.IP] ?: "Tap refresh"
    val place = prefs[IpWidgetKeys.LOCATION] ?: "Waiting..."
    val country = prefs[IpWidgetKeys.COUNTRY] ?: ""
    val updatedAt = prefs[IpWidgetKeys.UPDATED_AT] ?: "--:--:--"
    val latencyMs = prefs[IpWidgetKeys.LATENCY_MS] ?: 0L
    val ipv6 = prefs[IpWidgetKeys.IPV6] ?: ""
    val leakAlert = prefs[IpWidgetKeys.LEAK_ALERT] ?: false
    val isDark = prefs[IpWidgetKeys.DARK_METAL] ?: true

    val bg = ColorProvider(
        when {
            leakAlert && isDark -> Color(0xFF450A0A)
            leakAlert -> Color(0xFFFEE2E2)
            isDark -> Color(0xFF181D24)
            else -> Color(0xFFE5EAF0)
        }
    )
    val fg = ColorProvider(
        when {
            leakAlert && isDark -> Color(0xFFFECACA)
            leakAlert -> Color(0xFF7F1D1D)
            isDark -> Color(0xFFF1F5F9)
            else -> Color(0xFF0F172A)
        }
    )
    val sub = ColorProvider(
        when {
            leakAlert && isDark -> Color(0xFFFCA5A5)
            leakAlert -> Color(0xFF991B1B)
            isDark -> Color(0xFF94A3B8)
            else -> Color(0xFF475569)
        }
    )
    val accent = ColorProvider(
        when {
            leakAlert -> Color(0xFFEF4444)
            isDark -> Color(0xFF38BDF8)
            else -> Color(0xFF0284C7)
        }
    )
    val onAccent = ColorProvider(if (isDark && !leakAlert) Color(0xFF0B1117) else Color(0xFFFFFFFF))

    val size = LocalSize.current
    val isNarrow = size.width < 105.dp
    val isTall = size.height >= 90.dp
    val isWide = size.width >= 180.dp
    val msStr = if (latencyMs > 0L) " • ${latencyMs}ms" else ""
    val timeLabel = if (leakAlert) "DROP ALERT • $updatedAt" else "Updated $updatedAt$msStr"
    val locationLine = listOf(place, country).filter { it.isNotBlank() }.distinct().joinToString(", ")

    if (isNarrow) {
        Column(
            modifier = GlanceModifier.fillMaxSize().background(bg).cornerRadius(16.dp)
                .clickable(actionStartActivity<MainActivity>()).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(ip, maxLines = 1, style = TextStyle(color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            if (place.isNotBlank()) {
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(place, maxLines = 1, style = TextStyle(color = sub, fontSize = 10.sp))
            }
            if (country.isNotBlank() && !place.equals(country, true)) {
                Text(country, maxLines = 1, style = TextStyle(color = sub, fontSize = 10.sp))
            }
            Text(if (leakAlert) "ALERT" else "$updatedAt$msStr", maxLines = 1, style = TextStyle(color = accent, fontSize = 10.sp))
            Spacer(modifier = GlanceModifier.height(6.dp))
            RefreshButton(28, accent, onAccent)
        }
    } else if (isTall) {
        Column(
            modifier = GlanceModifier.fillMaxSize().background(bg).cornerRadius(16.dp)
                .clickable(actionStartActivity<MainActivity>()).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (leakAlert) "DROP ALERT" else "EXITPULSE",
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                RefreshButton(32, accent, onAccent)
            }
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(ip, maxLines = 1, style = TextStyle(color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            if (locationLine.isNotBlank()) {
                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(locationLine, maxLines = 1, style = TextStyle(color = sub, fontSize = 12.sp))
            }
            if (isWide && ipv6.isNotBlank()) {
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text("IPv6: $ipv6", maxLines = 1, style = TextStyle(color = sub, fontSize = 10.sp))
            }
            Spacer(modifier = GlanceModifier.height(5.dp))
            Text(timeLabel, maxLines = 1, style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Medium))
        }
    } else {
        Row(
            modifier = GlanceModifier.fillMaxSize().background(bg).cornerRadius(16.dp)
                .clickable(actionStartActivity<MainActivity>()).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                Text(ip, maxLines = 1, style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                if (locationLine.isNotBlank()) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(locationLine, maxLines = 1, style = TextStyle(color = sub, fontSize = 11.sp))
                }
                Text(if (leakAlert) "DROP ALERT • $updatedAt" else "$updatedAt$msStr", maxLines = 1, style = TextStyle(color = accent, fontSize = 11.sp))
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            RefreshButton(34, accent, onAccent)
        }
    }
}

@Composable
private fun RefreshButton(sizeDp: Int, bg: ColorProvider, tint: ColorProvider) {
    Box(
        modifier = GlanceModifier.size(sizeDp.dp).background(bg).cornerRadius((sizeDp / 2).dp)
            .clickable(actionRunCallback<RefreshAction>()),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_refresh),
            contentDescription = "Refresh IP",
            modifier = GlanceModifier.size((sizeDp / 2 + 1).dp),
            colorFilter = ColorFilter.tint(tint)
        )
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        IpInfoFetcher.fetchAndUpdateWidgets(context, leakAlert = false)
    }
}

class IpWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = IpWidget()

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
    }
}
