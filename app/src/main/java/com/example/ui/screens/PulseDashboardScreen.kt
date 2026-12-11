package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.ExitPulseUiState
import com.example.ui.components.CoordinateRadarCanvas
import com.example.ui.theme.LocalExitPulseStatusColors
import com.example.ui.theme.MonoDataStyle
import com.example.ui.theme.MonoIpHeroStyle
import com.example.widget.ExitPulseWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PulseDashboardScreen(
  state: ExitPulseUiState,
  onRefresh: () -> Unit,
  onToggleMask: () -> Unit,
  onNavigateToWidgetStudio: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val statusColors = LocalExitPulseStatusColors.current
  val ipInfo = state.currentIp

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Hero IP & Location Radar Card
      item {
        Card(
          shape = RoundedCornerShape(24.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(
              width = 1.dp,
              color = MaterialTheme.colorScheme.outlineVariant,
              shape = RoundedCornerShape(24.dp),
            ),
        ) {
          Box(modifier = Modifier.fillMaxWidth()) {
            Image(
              painter = painterResource(id = R.drawable.img_hero_radar),
              contentDescription = "ExitPulse global network radar backdrop",
              contentScale = ContentScale.Crop,
              alpha = 0.34f,
              modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(24.dp)),
            )
            Box(
              modifier = Modifier
                .matchParentSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(
                      MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                      MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    )
                  )
                )
            )

            Column(modifier = Modifier.padding(20.dp)) {
              // Status Pill + Latency Chip
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val isVpn = ipInfo?.isVpnDetected ?: state.networkSnapshot.hasVpnTransport
                val pillColor = if (isVpn) statusColors.vpnSecure else statusColors.directWarning
                val pillBg = if (isVpn) statusColors.vpnSecureBg else statusColors.directWarningBg

                Surface(
                  color = pillBg,
                  shape = RoundedCornerShape(100.dp),
                  modifier = Modifier.border(1.dp, pillColor.copy(alpha = 0.5f), RoundedCornerShape(100.dp)),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(pillColor)
                    )
                    Text(
                      text = when {
                        state.isRefreshing -> stringResource(R.string.status_scanning)
                        !state.networkSnapshot.isConnected -> stringResource(R.string.status_offline)
                        isVpn -> stringResource(R.string.status_vpn_active)
                        else -> stringResource(R.string.status_direct_exit)
                      },
                      style = MaterialTheme.typography.labelMedium,
                      color = pillColor,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }

                if (ipInfo != null) {
                  Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(100.dp),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                      )
                      Text(
                        text = "${ipInfo.latencyMs} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                    }
                  }
                }
              }

              Spacer(modifier = Modifier.height(18.dp))

              Text(
                text = "PUBLIC EXIT ADDRESS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              Spacer(modifier = Modifier.height(4.dp))

              val displayedIp = when {
                ipInfo == null && state.isRefreshing -> "Scanning…"
                ipInfo == null -> "Unavailable"
                state.preferences.maskIpInApp -> ipInfo.maskedIp()
                else -> ipInfo.ip
              }

              Text(
                text = displayedIp,
                style = MonoIpHeroStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("hero_ip_text"),
              )

              Spacer(modifier = Modifier.height(6.dp))

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Public,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = ipInfo?.let {
                    listOf(it.city, it.region, it.country)
                      .filter { part -> part.isNotBlank() }
                      .joinToString(", ")
                      .ifBlank { "Location resolved" }
                  } ?: "Tap refresh to resolve exit node",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              if (ipInfo != null) {
                Spacer(modifier = Modifier.height(4.dp))
                val checkedFormatted = SimpleDateFormat("MMM d • HH:mm:ss", Locale.getDefault())
                  .format(Date(ipInfo.checkedAtMillis))
                Text(
                  text = "${ipInfo.ipVersion} • ${ipInfo.transportType} • Updated $checkedFormatted",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              AnimatedVisibility(
                visible = state.errorMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
              ) {
                Text(
                  text = state.errorMessage.orEmpty(),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.padding(top = 8.dp),
                )
              }

              Spacer(modifier = Modifier.height(18.dp))

              // Primary & Secondary Quick Actions
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Button(
                  onClick = onRefresh,
                  enabled = !state.isRefreshing,
                  shape = RoundedCornerShape(14.dp),
                  contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("refresh_pulse_button"),
                ) {
                  if (state.isRefreshing) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(18.dp),
                      strokeWidth = 2.dp,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                  } else {
                    Icon(
                      imageVector = Icons.Default.Refresh,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = if (state.isRefreshing) "Probing…" else stringResource(R.string.action_refresh),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }

                FilledTonalIconButton(
                  onClick = {
                    val ip = ipInfo?.ip
                    if (ip != null) {
                      clipboardManager.setText(AnnotatedString(ip))
                      onShowMessage("Copied $ip to clipboard")
                    } else {
                      onShowMessage("No IP address to copy yet")
                    }
                  },
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("copy_ip_button"),
                ) {
                  Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = stringResource(R.string.action_copy_ip),
                  )
                }

                FilledTonalIconButton(
                  onClick = onToggleMask,
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("mask_ip_button"),
                ) {
                  Icon(
                    imageVector = if (state.preferences.maskIpInApp) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = if (state.preferences.maskIpInApp) {
                      stringResource(R.string.action_unmask_ip)
                    } else {
                      stringResource(R.string.action_mask_ip)
                    },
                  )
                }
              }
            }
          }
        }
      }

      // Interactive Coordinate Radar Card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.section_coordinates),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = ipInfo?.formattedCoordinates ?: "0.0000°, 0.0000°",
                style = MonoDataStyle,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Spacer(modifier = Modifier.height(12.dp))
            CoordinateRadarCanvas(
              latitude = ipInfo?.latitude ?: 0.0,
              longitude = ipInfo?.longitude ?: 0.0,
              isVpnActive = ipInfo?.isVpnDetected ?: state.networkSnapshot.hasVpnTransport,
              isScanning = state.isRefreshing,
            )
            if (ipInfo != null && ipInfo.timezone.isNotBlank()) {
              Spacer(modifier = Modifier.height(10.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Schedule,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "Timezone: ${ipInfo.timezone} ${if (ipInfo.utcOffset.isNotBlank()) "(UTC${ipInfo.utcOffset})" else ""}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Network Telemetry Grid
      item {
        Text(
          text = stringResource(R.string.section_telemetry),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          TelemetryMiniCard(
            icon = Icons.Default.Hub,
            label = "ASN / Route",
            value = ipInfo?.asn?.ifBlank { "—" } ?: "—",
            modifier = Modifier.weight(1f),
          )
          TelemetryMiniCard(
            icon = Icons.Default.Language,
            label = "ISP / Carrier",
            value = ipInfo?.isp?.ifBlank { ipInfo.organization.ifBlank { "—" } } ?: "—",
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          TelemetryMiniCard(
            icon = Icons.Default.Router,
            label = "Transport",
            value = state.networkSnapshot.transportLabel,
            modifier = Modifier.weight(1f),
          )
          TelemetryMiniCard(
            icon = Icons.Default.Dns,
            label = "Local Interface",
            value = state.networkSnapshot.localIp,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // Widget Quick Promo / Pin Card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.size(48.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.Widgets,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Home Screen Radar Widget",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Pin the ExitPulse 4×2 live IP card or customize its theme in Widget Studio.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedButton(
              onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                  val manager = AppWidgetManager.getInstance(context)
                  val provider = ComponentName(context, ExitPulseWidgetProvider::class.java)
                  if (manager.isRequestPinAppWidgetSupported) {
                    manager.requestPinAppWidget(provider, null, null)
                  } else {
                    onNavigateToWidgetStudio()
                  }
                } else {
                  onNavigateToWidgetStudio()
                }
              },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.outlinedButtonColors(),
              modifier = Modifier
                .height(48.dp)
                .testTag("quick_pin_widget_button"),
            ) {
              Text(stringResource(R.string.action_pin_widget))
            }
          }
        }
      }

      // Provider & Diagnostics Footer Card
      item {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = if (state.networkSnapshot.hasVpnTransport) Icons.Default.Lock else Icons.Outlined.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.section_diagnostics),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              val meteredText = if (state.networkSnapshot.isMetered) "Metered" else "Unmetered"
              val providerText = ipInfo?.providerName?.ifBlank { "Auto" } ?: "Auto"
              Text(
                text = "$meteredText • ${state.networkSnapshot.dnsCount} DNS servers • Provider: $providerText",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(8.dp)) }
    }
  }
}

@Composable
private fun TelemetryMiniCard(
  icon: ImageVector,
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = modifier.border(
      width = 1.dp,
      color = MaterialTheme.colorScheme.outlineVariant,
      shape = RoundedCornerShape(18.dp),
    ),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
