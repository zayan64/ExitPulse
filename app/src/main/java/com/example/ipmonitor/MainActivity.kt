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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
            modifier = Modifier.fillMaxSize().padding(pad).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column {
                Text("IP Monitor", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("VPN & Orbot connection watchdog", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }) { Text("Battery settings (set Unrestricted for 24/7 polling)") }
            Spacer(modifier = Modifier.weight(1f))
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
                            val res = IpInfoFetcher.fetchAndUpdateWidgets(context)
                            IpMonitorService.updateManualStatus(res.fold(
                                onSuccess = { "${it.ip} (${it.place}, ${it.country}) • ${it.updatedAt}" },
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
