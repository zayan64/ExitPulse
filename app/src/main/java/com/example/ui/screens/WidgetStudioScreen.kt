package com.example.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.IpLocationInfo
import com.example.data.model.WidgetPreferences
import com.example.data.model.WidgetThemeStyle
import com.example.ui.ExitPulseUiState
import com.example.ui.components.IntervalDial
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.widget.ExitPulseWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GeoIpPresets = listOf(
  "" to "Auto",
  "https://ipwho.is/" to "ipwho.is",
  "https://ipapi.co/json/" to "ipapi.co",
  "https://freeipapi.com/api/json" to "freeipapi",
)

private fun isValidHttpUrl(url: String): Boolean {
  if (url.isBlank()) return true
  if (!url.startsWith("http://") && !url.startsWith("https://")) return false
  return runCatching { Uri.parse(url).host?.isNotBlank() == true }.getOrDefault(false)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetStudioScreen(
  state: ExitPulseUiState,
  onSelectTheme: (WidgetThemeStyle) -> Unit,
  onToggleMaskWidget: (Boolean) -> Unit,
  onToggleShowIspAsn: (Boolean) -> Unit,
  onToggleShowCoordinates: (Boolean) -> Unit,
  onSelectRefreshInterval: (Int) -> Unit,
  onCommitLiveIntervalSeconds: (Int) -> Unit,
  onStartLiveMonitor: () -> Boolean,
  onStopLiveMonitor: () -> Unit,
  onSaveCustomGeoIpUrl: (String) -> Unit,
  onSyncWidgets: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val prefs = state.preferences

  var urlDraft by remember(prefs.customGeoIpUrl) { mutableStateOf(prefs.customGeoIpUrl) }
  var urlError by remember { mutableStateOf<String?>(null) }

  val notificationLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      if (onStartLiveMonitor()) {
        onShowMessage("Live foreground monitor started")
      } else {
        onShowMessage("Could not start live monitor service")
      }
    } else {
      onShowMessage("Notification permission is required for Live Monitor")
    }
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Header + Live Widget Showcase
      item {
        Card(
          shape = RoundedCornerShape(24.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
        ) {
          Box(modifier = Modifier.fillMaxWidth()) {
            Image(
              painter = painterResource(id = R.drawable.img_widget_showcase),
              contentDescription = "Widget studio telemetry waveform header",
              contentScale = ContentScale.Crop,
              alpha = 0.35f,
              modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(24.dp)),
            )
            Box(
              modifier = Modifier
                .matchParentSize()
                .background(
                  Brush.verticalGradient(
                    listOf(
                      MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                      MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    )
                  )
                )
            )
            Column(modifier = Modifier.padding(18.dp)) {
              Text(
                text = stringResource(R.string.widget_studio_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.widget_studio_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(16.dp))
              LiveWidgetPreviewCard(info = state.currentIp, prefs = prefs)
            }
          }
        }
      }

      // Theme Selector
      item {
        Text(
          text = stringResource(R.string.widget_theme_label),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          WidgetThemeStyle.entries.forEach { style ->
            val selected = prefs.themeStyle == style
            Card(
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(
                containerColor = if (selected) {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                } else {
                  MaterialTheme.colorScheme.surface
                }
              ),
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(
                  width = if (selected) 1.5.dp else 1.dp,
                  color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                  shape = RoundedCornerShape(16.dp),
                )
                .clickable { onSelectTheme(style) }
                .testTag("widget_theme_${style.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                ThemeSwatchBadge(style = style)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = style.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = style.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (selected) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected theme",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }
      }

      // Widget Visibility Toggles
      item {
        Text(
          text = stringResource(R.string.widget_options_label),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            WidgetSwitchRow(
              title = "Mask IP on Home Widget",
              subtitle = "Hide middle octets on lock/home screen until tapped",
              checked = prefs.maskIpOnWidget,
              onCheckedChange = onToggleMaskWidget,
              testTag = "switch_mask_widget",
            )
            WidgetSwitchRow(
              title = "Display ISP & ASN",
              subtitle = "Show autonomous system number and carrier name",
              checked = prefs.showIspAsn,
              onCheckedChange = onToggleShowIspAsn,
              testTag = "switch_show_isp",
            )
            WidgetSwitchRow(
              title = "Display Geo Coordinates",
              subtitle = "Append latitude & longitude beside city and country",
              checked = prefs.showCoordinates,
              onCheckedChange = onToggleShowCoordinates,
              testTag = "switch_show_coords",
            )
          }
        }
      }

      // Live Monitor (10s–30m Dial) + Background Refresh
      item {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            WidgetSwitchRow(
              title = "Live Foreground Monitor",
              subtitle = if (state.isMonitorRunning) {
                "Active — polling at custom dial interval"
              } else {
                "Run continuous checks every 10s–30m with persistent status"
              },
              checked = state.isMonitorRunning,
              onCheckedChange = { enable ->
                if (!enable) {
                  onStopLiveMonitor()
                  onShowMessage("Live foreground monitor stopped")
                } else if (
                  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                  ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                  notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  if (onStartLiveMonitor()) {
                    onShowMessage("Live foreground monitor started")
                  } else {
                    onShowMessage("Could not start live monitor service")
                  }
                }
              },
              testTag = "switch_live_monitor",
            )

            Spacer(modifier = Modifier.height(8.dp))

            IntervalDial(
              totalSeconds = prefs.liveMonitorIntervalSeconds,
              onIntervalCommitted = { seconds ->
                onCommitLiveIntervalSeconds(seconds)
              },
            )

            HorizontalDivider(
              modifier = Modifier.padding(vertical = 14.dp),
              color = MaterialTheme.colorScheme.outlineVariant,
            )

            Text(
              text = "Background Widget Refresh (Battery Saver)",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              listOf(15 to "15m", 30 to "30m", 60 to "1h", 0 to "Manual").forEach { (mins, label) ->
                FilterChip(
                  selected = prefs.autoRefreshMinutes == mins,
                  onClick = { onSelectRefreshInterval(mins) },
                  label = { Text(label) },
                  modifier = Modifier.testTag("interval_chip_$mins"),
                )
              }
            }
          }
        }
      }

      // Custom GeoIP Endpoint
      item {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "GeoIP Endpoint",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              GeoIpPresets.forEach { (url, label) ->
                FilterChip(
                  selected = prefs.customGeoIpUrl == url,
                  onClick = {
                    urlDraft = url
                    urlError = null
                    onSaveCustomGeoIpUrl(url)
                  },
                  label = { Text(label) },
                )
              }
            }
            OutlinedTextField(
              value = urlDraft,
              onValueChange = { next ->
                urlDraft = next
                val trimmed = next.trim()
                if (isValidHttpUrl(trimmed)) {
                  urlError = null
                  onSaveCustomGeoIpUrl(trimmed)
                } else {
                  urlError = "Enter a valid http:// or https:// JSON URL"
                }
              },
              label = { Text("Custom GeoIP URL (optional)") },
              placeholder = { Text("https://api.ip.sb/geoip") },
              singleLine = true,
              isError = urlError != null,
              supportingText = urlError?.let { err -> { Text(err) } },
              trailingIcon = if (urlDraft.isNotEmpty()) {
                {
                  IconButton(onClick = {
                    urlDraft = ""
                    urlError = null
                    onSaveCustomGeoIpUrl("")
                  }) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Clear URL")
                  }
                }
              } else {
                null
              },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      // Pin & Sync CTAs
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = AppWidgetManager.getInstance(context)
                val provider = ComponentName(context, ExitPulseWidgetProvider::class.java)
                if (manager.isRequestPinAppWidgetSupported) {
                  val requested = manager.requestPinAppWidget(provider, null, null)
                  if (!requested) {
                    onShowMessage("Long-press your home screen and choose Widgets → ExitPulse")
                  }
                } else {
                  onShowMessage("Long-press your home screen and choose Widgets → ExitPulse")
                }
              } else {
                onShowMessage("Long-press your home screen and choose Widgets → ExitPulse")
              }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("pin_widget_cta"),
          ) {
            Icon(imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.widget_pin_cta), style = MaterialTheme.typography.labelLarge)
          }

          OutlinedButton(
            onClick = {
              onSyncWidgets()
              onShowMessage("Synced live telemetry to home screen widgets")
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("sync_widget_cta"),
          ) {
            Icon(imageVector = Icons.Default.Sync, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.widget_sync_cta), style = MaterialTheme.typography.labelLarge)
          }
        }
      }

      item { Spacer(modifier = Modifier.height(8.dp)) }
    }
  }
}

@Composable
private fun LiveWidgetPreviewCard(
  info: IpLocationInfo?,
  prefs: WidgetPreferences,
) {
  // Colors intentionally mirror the exact RemoteViews widget theme palettes
  val (bgBrush, borderColor, primaryTxt, secondaryTxt, mutedTxt) = when (prefs.themeStyle) {
    WidgetThemeStyle.OBSIDIAN_PULSE -> WidgetPreviewColors(
      brush = Brush.linearGradient(listOf(Color(0xFF0B101B), Color(0xFF131E33))),
      border = Color(0xFF2E3D59),
      primary = Color(0xFFF8FAFC),
      secondary = Color(0xFFCBD5E1),
      muted = Color(0xFF94A3B8),
    )
    WidgetThemeStyle.EMERALD_SHIELD -> WidgetPreviewColors(
      brush = Brush.linearGradient(listOf(Color(0xFF07171B), Color(0xFF0E2E2B))),
      border = Color(0xFF19665E),
      primary = Color(0xFFECFDF5),
      secondary = Color(0xFFA7F3D0),
      muted = Color(0xFF6EE7B7),
    )
    WidgetThemeStyle.FROST_LIGHT -> WidgetPreviewColors(
      brush = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEEF4FA))),
      border = Color(0xFFCFDCEB),
      primary = Color(0xFF0F172A),
      secondary = Color(0xFF334155),
      muted = Color(0xFF64748B),
    )
    WidgetThemeStyle.COMPACT_MONO -> WidgetPreviewColors(
      brush = Brush.linearGradient(listOf(Color(0xFF080B12), Color(0xFF080B12))),
      border = Color(0xFF222C3C),
      primary = Color(0xFF00E5C3),
      secondary = Color(0xFFE2E8F0),
      muted = Color(0xFF64748B),
    )
  }

  val isVpn = info?.isVpnDetected == true
  val pillColor = if (isVpn) Color(0xFF00E5C3) else Color(0xFFF59E0B)

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .background(bgBrush)
      .border(1.dp, borderColor, RoundedCornerShape(22.dp))
      .padding(16.dp),
  ) {
    Column {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Default.Radar,
          contentDescription = null,
          tint = Color(0xFF00E5C3),
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "EXITPULSE",
          fontSize = 11.sp,
          letterSpacing = 1.sp,
          fontWeight = FontWeight.SemiBold,
          color = mutedTxt,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          color = pillColor.copy(alpha = 0.16f),
          shape = RoundedCornerShape(100.dp),
          modifier = Modifier.border(1.dp, pillColor.copy(alpha = 0.45f), RoundedCornerShape(100.dp)),
        ) {
          Text(
            text = if (isVpn) "VPN TUNNEL" else "DIRECT EXIT",
            color = pillColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          )
        }
        Spacer(modifier = Modifier.weight(1f))
        Surface(color = mutedTxt.copy(alpha = 0.18f), shape = CircleShape, modifier = Modifier.size(30.dp)) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.Visibility,
              contentDescription = null,
              tint = secondaryTxt,
              modifier = Modifier.size(15.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Surface(color = mutedTxt.copy(alpha = 0.18f), shape = CircleShape, modifier = Modifier.size(30.dp)) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = null,
              tint = secondaryTxt,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      val ipText = when {
        info == null -> "203.0.113.42"
        prefs.maskIpOnWidget -> info.maskedIp()
        else -> info.ip
      }
      Text(
        text = ipText,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        color = primaryTxt,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(2.dp))

      val locText = if (info != null) {
        val base = info.locationSummary.ifBlank { info.country.ifBlank { "Exit Resolved" } }
        if (prefs.showCoordinates) "$base • ${info.formattedCoordinates}" else base
      } else {
        if (prefs.showCoordinates) "San Francisco, US • 37.7749°, -122.4194°" else "San Francisco, US"
      }
      Text(
        text = locText,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = secondaryTxt,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val footerLeft = if (prefs.showIspAsn) {
          info?.let { listOf(it.asn, it.isp).filter { s -> s.isNotBlank() }.joinToString(" • ") }
            ?.ifBlank { info.transportType }
            ?: "AS13335 • Cloudflare Warp"
        } else {
          info?.let { "${it.transportType} • ${it.latencyMs}ms" } ?: "Wi-Fi • 24ms"
        }
        Text(
          text = footerLeft,
          fontSize = 11.sp,
          color = mutedTxt,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        val timeText = info?.let {
          val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.checkedAtMillis))
          "$hhmm • ${it.latencyMs}ms"
        } ?: "Live • 24ms"
        Text(
          text = timeText,
          fontFamily = JetBrainsMonoFamily,
          fontSize = 10.sp,
          color = mutedTxt,
        )
      }
    }
  }
}

private data class WidgetPreviewColors(
  val brush: Brush,
  val border: Color,
  val primary: Color,
  val secondary: Color,
  val muted: Color,
)

@Composable
private fun ThemeSwatchBadge(style: WidgetThemeStyle) {
  val (bg, dot) = when (style) {
    WidgetThemeStyle.OBSIDIAN_PULSE -> Color(0xFF131E33) to Color(0xFF00E5C3)
    WidgetThemeStyle.EMERALD_SHIELD -> Color(0xFF0E2E2B) to Color(0xFF34D399)
    WidgetThemeStyle.FROST_LIGHT -> Color(0xFFFFFFFF) to Color(0xFF1D4ED8)
    WidgetThemeStyle.COMPACT_MONO -> Color(0xFF080B12) to Color(0xFF00E5C3)
  }
  Box(
    modifier = Modifier
      .size(38.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(bg)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(14.dp)
        .clip(CircleShape)
        .background(dot)
    )
  }
}

@Composable
private fun WidgetSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
