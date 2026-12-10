package com.example.ipmonitor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            val ctx = LocalContext.current
            val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            } else {
                if (dark) darkColorScheme() else lightColorScheme()
            }
            MaterialTheme(colorScheme = scheme) { MonitorControlScreen() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitorControlScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isRunning by IpMonitorService.isRunning.collectAsState()
    val lastStatus by IpMonitorService.lastStatus.collectAsState()

    var selectedMs by remember { mutableLongStateOf(MonitorPrefs.getIntervalMs(context)) }
    var leakAlerts by remember { mutableStateOf(MonitorPrefs.isLeakAlertEnabled(context)) }
    var showAdvanced by remember { mutableStateOf(false) }
    var customUrl by remember { mutableStateOf(MonitorPrefs.getCustomUrl(context)) }
    var timeFmt by remember { mutableStateOf(MonitorPrefs.getTimeFormat(context)) }
    var countryMode by remember { mutableStateOf(MonitorPrefs.getCountryMode(context)) }
    var placeMode by remember { mutableStateOf(MonitorPrefs.getPlaceMode(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            errorMsg = null
            if (!IpMonitorService.start(context)) errorMsg = "Could not start background service."
        } else {
            errorMsg = "Notification permission is required for background monitoring."
        }
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text("ExitPulse", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Connection & exit IP watchdog", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (isRunning) "Monitor Active" else "Monitor Stopped",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(lastStatus, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Drop Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Warn & turn widget red on connection drop", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = leakAlerts,
                    onCheckedChange = {
                        leakAlerts = it
                        MonitorPrefs.setLeakAlertEnabled(context, it)
                        if (!it) scope.launch { IpInfoFetcher.markWidgetLeakAlert(context, false) }
                    }
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Refresh Interval", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonitorPrefs.INTERVAL_OPTIONS.forEach { (ms, label) ->
                        FilterChip(
                            selected = selectedMs == ms,
                            onClick = {
                                selectedMs = ms
                                MonitorPrefs.setIntervalMs(context, ms)
                                IpMonitorService.restartIfRunning(context)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showAdvanced = !showAdvanced }
            ) { Text(if (showAdvanced) "Hide Advanced Options" else "Advanced Options") }

            AnimatedVisibility(visible = showAdvanced) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("GeoIP Source", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MonitorPrefs.GEOIP_PRESETS.forEach { (url, label) ->
                                FilterChip(
                                    selected = customUrl.trim() == url,
                                    onClick = { customUrl = url; MonitorPrefs.setCustomUrl(context, url) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        val tUrl = customUrl.trim()
                        val urlErr = if (tUrl.isNotBlank() && !tUrl.startsWith("http://") && !tUrl.startsWith("https://")) {
                            "URL must start with http:// or https://"
                        } else null
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = {
                                customUrl = it
                                MonitorPrefs.setCustomUrl(context, it.trim())
                            },
                            label = { Text("Custom GeoIP URL (blank = auto)") },
                            placeholder = { Text("https://ipinfo.io/json") },
                            isError = urlErr != null,
                            supportingText = urlErr?.let { msg -> { Text(msg) } },
                            trailingIcon = if (customUrl.isNotEmpty()) {
                                { IconButton(onClick = { customUrl = ""; MonitorPrefs.setCustomUrl(context, "") }) { Text("✕") } }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Time Format", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MonitorPrefs.TIME_FORMATS.forEach { (fmt, label) ->
                                FilterChip(
                                    selected = timeFmt == fmt,
                                    onClick = { timeFmt = fmt; MonitorPrefs.setTimeFormat(context, fmt) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text("Country Display", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MonitorPrefs.COUNTRY_MODES.forEach { (m, label) ->
                                FilterChip(
                                    selected = countryMode == m,
                                    onClick = { countryMode = m; MonitorPrefs.setCountryMode(context, m) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text("Place Display", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MonitorPrefs.PLACE_MODES.forEach { (m, label) ->
                                FilterChip(
                                    selected = placeMode == m,
                                    onClick = { placeMode = m; MonitorPrefs.setPlaceMode(context, m) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }) { Text("Battery settings (set Unrestricted for 24/7 polling)") }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (isRunning) {
                            IpMonitorService.stop(context)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            errorMsg = null
                            if (!IpMonitorService.start(context)) errorMsg = "Could not start background service."
                        }
                    }
                ) { Text(if (isRunning) "Stop Monitor" else "Start Monitor") }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = !isRefreshing,
                    onClick = {
                        scope.launch {
                            isRefreshing = true
                            val res = IpInfoFetcher.fetchAndUpdateWidgets(context, leakAlert = false)
                            IpMonitorService.updateManualStatus(res.fold(
                                onSuccess = {
                                    val loc = listOf(it.place, it.country).filter { s -> s.isNotBlank() }.distinct().joinToString(", ")
                                    val locPart = if (loc.isNotBlank()) " ($loc)" else ""
                                    val v6 = if (it.ipv6 != null) " • IPv6: ${it.ipv6}" else ""
                                    "${it.ip}$locPart$v6 • ${it.updatedAt} • ${it.latencyMs}ms"
                                },
                                onFailure = { "Error: ${it.message ?: "Offline"}" }
                            ))
                            isRefreshing = false
                        }
                    }
                ) { Text(if (isRefreshing) "Checking..." else "Refresh Now") }
            }
        }
    }
}
