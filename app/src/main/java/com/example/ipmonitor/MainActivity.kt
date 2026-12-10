package com.example.ipmonitor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val MetalBg = Brush.verticalGradient(listOf(Color(0xFFF1F4F8), Color(0xFFE0E6EE), Color(0xFFD5DCE6)))
private val MetalCard = Brush.verticalGradient(listOf(Color(0xFFF6F8FB), Color(0xFFE3E8EF)))
private val MetalInset = Brush.verticalGradient(listOf(Color(0xFFCFD7E2), Color(0xFFE7ECF2)))
private val AquaBlue = Brush.verticalGradient(listOf(Color(0xFF42A8F6), Color(0xFF1373C7)))
private val KnobBrush = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFBFC8D3), Color(0xFFF4F7FA), Color(0xFF9AA6B5)))
private val InkDark = Color(0xFF1B2430)
private val InkMuted = Color(0xFF5A6778)
private val EdgeDark = Color(0xFFB4BFCC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF1373C7),
                    onPrimary = Color.White,
                    surface = Color(0xFFE8EDF3),
                    onSurface = InkDark,
                    onSurfaceVariant = InkMuted,
                    error = Color(0xFFC62828),
                    errorContainer = Color(0xFFFFE5E5),
                    onErrorContainer = Color(0xFF7F1D1D)
                )
            ) { MonitorControlScreen() }
        }
    }
}

@Composable
private fun MetalPanel(modifier: Modifier = Modifier, inset: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .then(if (inset) Modifier else Modifier.shadow(6.dp, shape))
            .clip(shape)
            .background(if (inset) MetalInset else MetalCard)
            .border(1.dp, if (inset) Color(0xFFAEB9C7) else EdgeDark, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun MetalChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .shadow(if (selected) 2.dp else 1.dp, shape)
            .clip(shape)
            .background(if (selected) AquaBlue else MetalCard)
            .border(1.dp, if (selected) Color(0xFF0E5CA3) else EdgeDark, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (selected) Color.White else InkDark)
    }
}

@Composable
private fun MetalButton(text: String, primary: Boolean = false, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .shadow(if (enabled) 4.dp else 0.dp, shape)
            .clip(shape)
            .background(if (!enabled) Brush.verticalGradient(listOf(Color(0xFFD5DCE4), Color(0xFFC8D0DA))) else if (primary) AquaBlue else MetalCard)
            .border(1.dp, if (primary && enabled) Color(0xFF0E5CA3) else EdgeDark, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (primary && enabled) Color.White else if (enabled) InkDark else InkMuted)
    }
}

@Composable
private fun MetalSlider(label: String, value: Int, maxVal: Int, onValueChange: (Int) -> Unit, onFinished: () -> Unit) {
    var widthPx by remember { mutableIntStateOf(1) }
    val density = LocalDensity.current
    val knobPx = with(density) { 24.dp.toPx() }
    val frac = (value.toFloat() / maxVal).coerceIn(0f, 1f)
    val usablePx = (widthPx - knobPx).coerceAtLeast(1f)
    val knobX = (frac * usablePx).roundToInt()

    fun updateFromX(x: Float) {
        val f = ((x - knobPx / 2f) / usablePx).coerceIn(0f, 1f)
        onValueChange((f * maxVal).roundToInt())
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = InkDark, modifier = Modifier.width(62.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                val badgeShape = RoundedCornerShape(6.dp)
                Box(
                    modifier = Modifier
                        .offset { IntOffset((knobX - with(density) { 4.dp.roundToPx() }).coerceIn(0, (widthPx - with(density) { 32.dp.roundToPx() }).coerceAtLeast(0)), 0) }
                        .shadow(2.dp, badgeShape).clip(badgeShape).background(Color(0xFFF9FBFD)).border(1.dp, EdgeDark, badgeShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) { Text(value.toString().padStart(2, '0'), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = InkDark) }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth().height(26.dp)
                    .onSizeChanged { widthPx = it.width }
                    .pointerInput(maxVal) { detectTapGestures { pos -> updateFromX(pos.x); onFinished() } }
                    .pointerInput(maxVal) { detectHorizontalDragGestures(onDragEnd = { onFinished() }, onDragCancel = { onFinished() }) { ch, _ -> ch.consume(); updateFromX(ch.position.x) } },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MetalInset).border(1.dp, Color(0xFFABB6C4), CircleShape))
                Box(modifier = Modifier.fillMaxWidth(frac).height(10.dp).clip(CircleShape).background(AquaBlue))
                Box(modifier = Modifier.offset { IntOffset(knobX, 0) }.size(24.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(KnobBrush).border(1.dp, Color(0xFF8C98A7), CircleShape))
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(6.dp).padding(horizontal = 11.dp)) {
                for (i in 0..20) {
                    val x = size.width * (i / 20f)
                    drawLine(Color(0xFF94A1B2), Offset(x, 0f), Offset(x, if (i % 5 == 0) 6.dp.toPx() else 3.dp.toPx()), strokeWidth = 1.dp.toPx())
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("0", "15", "30", "45", maxVal.toString()).forEach { Text(it, fontSize = 10.sp, color = InkMuted) }
            }
        }
    }
}

private fun formatInterval(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return buildList { if (m > 0) add("${m}m"); if (s > 0) add("${s}s") }.joinToString(" ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitorControlScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isRunning by IpMonitorService.isRunning.collectAsState()
    val lastStatus by IpMonitorService.lastStatus.collectAsState()

    val initSec = (MonitorPrefs.getIntervalMs(context) / 1000L).toInt().coerceIn(1, 3599)
    var mins by remember { mutableIntStateOf(initSec / 60) }
    var secs by remember { mutableIntStateOf(initSec % 60) }
    val pm = remember { context.getSystemService(PowerManager::class.java) }
    var batteryOk by remember { mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true) }
    DisposableEffect(context) {
        val lc = (context as? ComponentActivity)?.lifecycle
        val obs = LifecycleEventObserver { _, ev -> if (ev == Lifecycle.Event.ON_RESUME) batteryOk = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true }
        lc?.addObserver(obs)
        onDispose { lc?.removeObserver(obs) }
    }
    var showAdvanced by remember { mutableStateOf(false) }
    var customUrl by remember { mutableStateOf(MonitorPrefs.getCustomUrl(context)) }
    var timeFmt by remember { mutableStateOf(MonitorPrefs.getTimeFormat(context)) }
    var countryMode by remember { mutableStateOf(MonitorPrefs.getCountryMode(context)) }
    var placeMode by remember { mutableStateOf(MonitorPrefs.getPlaceMode(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun persistInterval() {
        if (mins == 0 && secs == 0) secs = 1
        MonitorPrefs.setIntervalMs(context, (mins * 60L + secs).coerceIn(1L, 3599L) * 1000L)
        IpMonitorService.restartIfRunning(context)
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { errorMsg = null; if (!IpMonitorService.start(context)) errorMsg = "Could not start background service." }
        else errorMsg = "Notification permission is required for background monitoring."
    }

    Box(modifier = Modifier.fillMaxSize().background(MetalBg).systemBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                Text("ExitPulse", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = InkDark)
                Text("Connection & exit IP watchdog", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
            MetalPanel(modifier = Modifier.fillMaxWidth()) {
                Text(if (isRunning) "MONITOR ACTIVE" else "MONITOR STOPPED", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (isRunning) Color(0xFF1373C7) else InkMuted)
                MetalPanel(modifier = Modifier.fillMaxWidth(), inset = true) {
                    Text(lastStatus, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = InkDark)
                }
                errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            if (!batteryOk) {
                MetalPanel(modifier = Modifier.fillMaxWidth()) {
                    Text("ALLOW UNRESTRICTED BATTERY", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                    Text("Set ExitPulse to Unrestricted in App Info > Battery for 24/7 updates.", style = MaterialTheme.typography.bodySmall, color = InkDark)
                    MetalButton("Open App Battery Settings", primary = true, modifier = Modifier.fillMaxWidth()) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
                    }
                }
            }
            MetalPanel(modifier = Modifier.fillMaxWidth()) {
                val totalSec = (mins * 60 + secs).coerceIn(1, 3599)
                Text("TIME SELECTOR", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = InkDark)
                HorizontalDivider(color = EdgeDark)
                MetalPanel(modifier = Modifier.fillMaxWidth(), inset = true) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Selected Interval", fontSize = 12.sp, color = InkMuted)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(mins.toString().padStart(2, '0'), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = InkDark)
                            Text("m : ", style = MaterialTheme.typography.titleSmall, color = InkMuted)
                            Text(secs.toString().padStart(2, '0'), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = InkDark)
                            Text("s", style = MaterialTheme.typography.titleSmall, color = InkMuted)
                        }
                        Text(if (totalSec == 1) "Checks every second" else "Checks every ${formatInterval(totalSec)}", fontSize = 11.sp, color = InkMuted)
                    }
                }
                MetalSlider("Minutes", mins, 59, { mins = it; if (mins == 0 && secs == 0) secs = 1 }, { persistInterval() })
                MetalSlider("Seconds", secs, 59, { secs = if (mins == 0 && it == 0) 1 else it }, { persistInterval() })
            }
            MetalButton(if (showAdvanced) "Hide Advanced Options" else "Advanced Options", modifier = Modifier.fillMaxWidth()) { showAdvanced = !showAdvanced }
            AnimatedVisibility(visible = showAdvanced) {
                MetalPanel(modifier = Modifier.fillMaxWidth()) {
                    Text("GeoIP Source", style = MaterialTheme.typography.labelLarge, color = InkDark)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonitorPrefs.GEOIP_PRESETS.forEach { (url, label) ->
                            MetalChip(label, customUrl.trim() == url) { customUrl = url; MonitorPrefs.setCustomUrl(context, url) }
                        }
                    }
                    val tUrl = customUrl.trim()
                    val urlErr = if (tUrl.isNotBlank() && !tUrl.startsWith("http://") && !tUrl.startsWith("https://")) "URL must start with http:// or https://" else null
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it; MonitorPrefs.setCustomUrl(context, it.trim()) },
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
                    Text("Time Format", style = MaterialTheme.typography.labelLarge, color = InkDark)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonitorPrefs.TIME_FORMATS.forEach { (fmt, label) -> MetalChip(label, timeFmt == fmt) { timeFmt = fmt; MonitorPrefs.setTimeFormat(context, fmt) } }
                    }
                    Text("Country Display", style = MaterialTheme.typography.labelLarge, color = InkDark)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonitorPrefs.COUNTRY_MODES.forEach { (m, label) -> MetalChip(label, countryMode == m) { countryMode = m; MonitorPrefs.setCountryMode(context, m) } }
                    }
                    Text("Place Display", style = MaterialTheme.typography.labelLarge, color = InkDark)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonitorPrefs.PLACE_MODES.forEach { (m, label) -> MetalChip(label, placeMode == m) { placeMode = m; MonitorPrefs.setPlaceMode(context, m) } }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetalButton(if (isRunning) "Stop Monitor" else "Start Monitor", primary = !isRunning, modifier = Modifier.weight(1f)) {
                    if (isRunning) IpMonitorService.stop(context)
                    else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else { errorMsg = null; if (!IpMonitorService.start(context)) errorMsg = "Could not start background service." }
                }
                MetalButton(if (isRefreshing) "Checking..." else "Refresh Now", enabled = !isRefreshing, modifier = Modifier.weight(1f)) {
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
            }
        }
    }
}
