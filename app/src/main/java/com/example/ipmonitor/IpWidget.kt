package com.example.ipmonitor

import android.content.Context
import androidx.compose.runtime.Composable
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

class IpWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(56.dp, 100.dp), DpSize(110.dp, 40.dp), DpSize(110.dp, 100.dp))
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
    val size = LocalSize.current
    val isNarrow = size.width < 105.dp
    val isTall = size.height >= 90.dp

    val locationLine = if (country.isBlank() || place.equals(country, ignoreCase = true)) {
        place
    } else {
        "$place, $country"
    }

    if (isNarrow) {
        Column(
            modifier = GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface)
                .cornerRadius(16.dp).clickable(actionStartActivity<MainActivity>()).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(ip, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(place, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp))
            if (country.isNotBlank() && !place.equals(country, ignoreCase = true)) {
                Text(country, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp))
            }
            Text(updatedAt, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp))
            Spacer(modifier = GlanceModifier.height(6.dp))
            RefreshButton(28)
        }
    } else if (isTall) {
        Column(
            modifier = GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface)
                .cornerRadius(16.dp).clickable(actionStartActivity<MainActivity>()).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ip, maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                RefreshButton(34)
            }
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(place, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
            if (country.isNotBlank() && !place.equals(country, ignoreCase = true)) {
                Text(country, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
            }
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text("Updated $updatedAt", maxLines = 1, style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 11.sp))
        }
    } else {
        Row(
            modifier = GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface)
                .cornerRadius(16.dp).clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                Text(ip, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(locationLine, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
                Text(updatedAt, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            RefreshButton(34)
        }
    }
}

@Composable
private fun RefreshButton(sizeDp: Int) {
    Box(
        modifier = GlanceModifier.size(sizeDp.dp).background(GlanceTheme.colors.primary)
            .cornerRadius((sizeDp / 2).dp).clickable(actionRunCallback<RefreshAction>()),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_refresh),
            contentDescription = "Refresh IP",
            modifier = GlanceModifier.size((sizeDp / 2 + 1).dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary)
        )
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        IpInfoFetcher.fetchAndUpdateWidgets(context)
    }
}

class IpWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = IpWidget()
}
