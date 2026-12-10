package com.example.ipmonitor

import android.Manifest
import android.content.Context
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
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private object UiThemePrefs {
    private const val PREFS = "ip_monitor_prefs"
    private const val KEY_METAL = "ui_metal_theme"
    private const val KEY_DARK = "ui_dark_mode_override"
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun isMetal(c: Context): Boolean = sp(c).getBoolean(KEY_METAL, false)
    fun setMetal(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_METAL, v).apply()
    fun getDarkOverride(c: Context): Boolean? = if (sp(c).contains(KEY_DARK)) sp(c).getBoolean(KEY_DARK, false) else null
    fun setDarkOverride(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_DARK, v).apply()
}

private data class MetalPalette(
    val bgTop: Color, val bgBottom: Color,
    val cardTop: Color, val cardBottom: Color,
    val cardBorderTop: Color, val cardBorderBottom: Color,
    val insetBg: Color, val insetTopShadow: Color, val insetBottomHi: Color,
    val textPrimary: Color, val textSecondary: Color, val divider: Color,
    val aquaTop: Color, val aquaBottom: Color,
    val thumbTop: Color, val thumbMid: Color, val thumbBottom: Color,
    val badgeBg: Color, val badgeBorder: Color, val tickColor: Color,
    val errorBg: Color, val errorBorder: Color, val errorText: Color
)

private fun metalPalette(dark: Boolean): MetalPalette = if (dark) {
    MetalPalette(
        Color(0xFF1D222A), Color(0xFF12151B), Color(0xFF2B323D), Color(0xFF20252E),
        Color(0xFF424C5C), Color(0xFF0D1015), Color(0xFF151920), Color(0xFF090B0F), Color(0xFF343C4A),
        Color(0xFFEDF2F7), Color(0xFF9AA7B6), Color(0xFF353D4B), Color(0xFF53B8FA), Color(0xFF1569BD),
        Color(0xFFE3E9F0), Color(0xFFAEB8C4), Color(0xFF6B7582), Color(0xFF2E3643), Color(0xFF4A5566),
        Color(0xFF667385), Color(0xFF3A1F23), Color(0xFF7D3A42), Color(0xFFFFB4AB)
    )
} else {
    MetalPalette(
        Color(0xFFE5EAF0), Color(0xFFD3DBE4), Color(0xFFF6F8FA), Color(0xFFE4E9EF),
        Color(0xFFFFFFFF), Color(0xFFB8C2CE), Color(0xFFDCE2EA), Color(0xFFAEB9C7), Color(0xFFFFFFFF),
        Color(0xFF1A232E), Color(0xFF5B6878), Color(0xFFC8D1DC), Color(0xFF5CC1FF), Color(0xFF1776CC),
        Color(0xFFFFFFFF), Color(0xFFD4DCE4), Color(0xFF9CA7B4), Color(0xFFF8FAFC), Color(0xFFBFC9D4),
        Color(0xFF8B98A8), Color(0xFFFDECEC), Color(0xFFE5A5A5), Color(0xFF8C1D18)
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ctx = LocalContext.current
            val sysDark = isSystemInDarkTheme()
            var isMetal by remember { mutableStateOf(UiThemePrefs.isMetal(ctx)) }
            var isDark by remember { mutableStateOf(UiThemePrefs.getDarkOverride(ctx) ?: sysDark) }
            val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            } else {
                if (isDark) darkColorScheme() else lightColorScheme()
            }
            MaterialTheme(colorScheme = scheme) {
                MonitorControlScreen(
                    isMetal = isMetal,
                    isDark = isDark,
                    onToggleMetal = { isMetal = !isMetal; UiThemePrefs.setMetal(ctx, isMetal) },
                    onToggleDark = { isDark = !isDark; UiThemePrefs.setDarkOverride(ctx, isDark) }
                )
            }
        }
    }
}

@Composable
private fun SunMoonButton(isDark: Boolean, isMetal: Boolean, metal: MetalPalette, onClick: () -> Unit) {
    val bgMod = if (isMetal) {
        Modifier.size(40.dp).shadow(4.dp, CircleShape).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(metal.cardTop, metal.cardBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(metal.cardBorderTop, metal.cardBorderBottom)), CircleShape)
    } else {
        Modifier.size(40.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
    }
    val iconColor = if (isDark) Color(0xFFFFD56B) else if (isMetal) Color(0xFF334155) else MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier = bgMod.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val cx = size.width / 2f; val cy = size.height / 2f
            if (isDark) {
                drawCircle(color = iconColor, radius = size.minDimension * 0.23f, center = Offset(cx, cy))
                val inner = size.minDimension * 0.34f; val outer = size.minDimension * 0.46f
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0)
                    drawLine(
                        color = iconColor,
                        start = Offset(cx + (inner * cos(a)).toFloat(), cy + (inner * sin(a)).toFloat()),
                        end = Offset(cx + (outer * cos(a)).toFloat(), cy + (outer * sin(a)).toFloat()),
                        strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round
                    )
                }
            } else {
                val r = size.minDimension * 0.38f
                val outerPath = Path().apply { addOval(Rect(cx - r, cy - r, cx + r, cy + r)) }
                val cutPath = Path().apply {
                    val ox = cx + r * 0.42f; val oy = cy - r * 0.32f; val cr = r * 0.82f
                    addOval(Rect(ox - cr, oy - cr, ox + cr, oy + cr))
                }
                drawPath(Path().apply { op(outerPath, cutPath, PathOperation.Difference) }, color = iconColor)
            }
        }
    }
}

@Composable
private fun MetalPanel(metal: MetalPalette, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier.shadow(6.dp, shape).clip(shape)
            .background(Brush.verticalGradient(listOf(metal.cardTop, metal.cardBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(metal.cardBorderTop, metal.cardBorderBottom)), shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun MetalInset(metal: MetalPalette, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier.clip(shape).background(metal.insetBg)
            .border(1.dp, Brush.verticalGradient(listOf(metal.insetTopShadow, metal.insetBottomHi)), shape),
        content = content
    )
}

@Composable
private fun MetalButton(
    text: String, metal: MetalPalette, primary: Boolean, enabled: Boolean = true,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    val bg = if (primary) Brush.verticalGradient(listOf(metal.aquaTop, metal.aquaBottom))
    else Brush.verticalGradient(listOf(metal.cardTop, metal.cardBottom))
    val border = if (primary) Brush.verticalGradient(listOf(Color(0xFF9CD8FF), Color(0xFF0E4D8A)))
    else Brush.verticalGradient(listOf(metal.cardBorderTop, metal.cardBorderBottom))
    val txtColor = if (primary) Color.White else metal.textPrimary
    Box(
        modifier = modifier.height(44.dp).shadow(if (enabled) 4.dp else 0.dp, shape).clip(shape)
            .background(bg).border(1.dp, border, shape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (enabled) txtColor else txtColor.copy(alpha = 0.45f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun MetalChip(label: String, selected: Boolean, metal: MetalPalette, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val bg = if (selected) Brush.verticalGradient(listOf(metal.aquaTop, metal.aquaBottom))
    else Brush.verticalGradient(listOf(metal.cardTop, metal.cardBottom))
    val border = if (selected) Brush.verticalGradient(listOf(Color(0xFF9CD8FF), Color(0xFF0E4D8A)))
    else Brush.verticalGradient(listOf(metal.cardBorderTop, metal.cardBorderBottom))
    Box(
        modifier = Modifier.clip(shape).background(bg).border(1.dp, border, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) Color.White else metal.textPrimary)
    }
}

@Composable
private fun MetalSlider(
    label: String, value: Int, minVal: Int, maxVal: Int, scaleLabels: List<Int>,
    metal: MetalPalette, enabled: Boolean = true,
    onValueChange: (Int) -> Unit, onValueChangeFinished: () -> Unit
) {
    val curOnChange by rememberUpdatedState(onValueChange)
    val curOnFinished by rememberUpdatedState(onValueChangeFinished)
    var trackWidthPx by remember { mutableIntStateOf(1) }
    val density = LocalDensity.current
    val thumbRadiusPx = with(density) { 12.dp.toPx() }
    val frac = ((value - minVal).toFloat() / (maxVal - minVal).coerceAtLeast(1)).coerceIn(0f, 1f)

    fun updateFromX(x: Float) {
        if (!enabled) return
        val usable = (trackWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
        val f = ((x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
        val next = (minVal + (f * (maxVal - minVal)).roundToInt()).coerceIn(minVal, maxVal)
        if (next != value) curOnChange(next)
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = metal.textPrimary)
            val usablePx = (trackWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
            val thumbCenterX = thumbRadiusPx + frac * usablePx
            val badgeWidthPx = with(density) { 40.dp.toPx() }
            val badgeOffsetX = (thumbCenterX - badgeWidthPx / 2f).coerceIn(0f, (trackWidthPx - badgeWidthPx).coerceAtLeast(0f))
            Box(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Box(
                    modifier = Modifier.offset { IntOffset(badgeOffsetX.roundToInt(), 0) }.width(40.dp)
                        .shadow(2.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp))
                        .background(metal.badgeBg).border(1.dp, metal.badgeBorder, RoundedCornerShape(6.dp)).padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) { Text(value.toString().padStart(2, '0'), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = metal.textPrimary) }
            }
        }
        Canvas(
            modifier = Modifier.fillMaxWidth().height(34.dp).onSizeChanged { trackWidthPx = it.width }
                .pointerInput(enabled, minVal, maxVal) { detectTapGestures { updateFromX(it.x); curOnFinished() } }
                .pointerInput(enabled, minVal, maxVal) {
                    detectHorizontalDragGestures(
                        onDragEnd = { if (enabled) curOnFinished() },
                        onDragCancel = { if (enabled) curOnFinished() }
                    ) { change, _ -> change.consume(); updateFromX(change.position.x) }
                }
        ) {
            val r = thumbRadiusPx; val usable = (size.width - r * 2f).coerceAtLeast(1f)
            val centerY = size.height * 0.44f; val trackH = 10.dp.toPx(); val trackTop = centerY - trackH / 2f
            val cx = r + frac * usable
            drawRoundRect(metal.insetBg, Offset(r / 2f, trackTop), Size(size.width - r, trackH), CornerRadius(trackH / 2f, trackH / 2f))
            drawRoundRect(metal.insetTopShadow, Offset(r / 2f, trackTop), Size(size.width - r, trackH), CornerRadius(trackH / 2f, trackH / 2f), style = Stroke(1.dp.toPx()))
            val fillW = (cx - r / 2f).coerceAtLeast(0f)
            if (fillW > 2f) {
                drawRoundRect(
                    Brush.verticalGradient(listOf(metal.aquaTop, metal.aquaBottom), startY = trackTop, endY = trackTop + trackH),
                    Offset(r / 2f, trackTop + 1.dp.toPx()), Size(fillW, (trackH - 2.dp.toPx()).coerceAtLeast(1f)), CornerRadius(trackH / 2f, trackH / 2f)
                )
            }
            val tickTop = centerY + trackH / 2f + 4.dp.toPx()
            for (i in 0..24) {
                val tx = r + (i / 24f) * usable; val major = i % 6 == 0
                drawLine(metal.tickColor, Offset(tx, tickTop), Offset(tx, tickTop + if (major) 6.dp.toPx() else 3.dp.toPx()), if (major) 1.3.dp.toPx() else 1.dp.toPx())
            }
            drawCircle(Color.Black.copy(alpha = 0.28f), r, Offset(cx, centerY + 1.5.dp.toPx()))
            drawCircle(Brush.linearGradient(listOf(metal.thumbTop, metal.thumbMid, metal.thumbBottom), Offset(cx - r, centerY - r), Offset(cx + r, centerY + r)), r, Offset(cx, centerY))
            drawCircle(metal.cardBorderTop.copy(alpha = 0.8f), r, Offset(cx, centerY), style = Stroke(1.dp.toPx()))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            scaleLabels.forEach { Text(it.toString(), fontSize = 11.sp, color = metal.textSecondary) }
        }
    }
}

@Composable
private fun IntervalPartSlider(
    label: String, value: Int, valueRange: ClosedFloatingPointRange<Float>, steps: Int,
    enabled: Boolean = true, onValueChange: (Int) -> Unit, onValueChangeFinished: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(value.toString().padStart(2, '0'), style = MaterialTheme.typography.titleMedium, color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value.toFloat(), onValueChange = { onValueChange(it.toInt()) }, onValueChangeFinished = onValueChangeFinished, valueRange = valueRange, steps = steps, enabled = enabled)
    }
}

private fun formatInterval(totalSeconds: Int): String {
    val h = totalSeconds / 3600; val m = (totalSeconds % 3600) / 60; val s = totalSeconds % 60
    return buildList { if (h > 0) add("${h}h"); if (m > 0) add("${m}m"); if (s > 0) add("${s}s") }.joinToString(" ")
}

private fun isValidHttpUrl(url: String): Boolean {
    if (url.isBlank()) return true
    if (!url.startsWith("http://") && !url.startsWith("https://")) return false
    return runCatching { Uri.parse(url).host?.isNotBlank() == true }.getOrDefault(false)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitorControlScreen(isMetal: Boolean, isDark: Boolean, onToggleMetal: () -> Unit, onToggleDark: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val metal = remember(isDark) { metalPalette(isDark) }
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
        lc?.addObserver(obs); onDispose { lc?.removeObserver(obs) }
    }
    var showAdvanced by remember { mutableStateOf(false) }
    var customUrl by remember { mutableStateOf(MonitorPrefs.getCustomUrl(context)) }
    var urlError by remember { mutableStateOf<String?>(null) }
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

    fun onToggleMonitor() {
        if (isRunning) IpMonitorService.stop(context)
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else { errorMsg = null; if (!IpMonitorService.start(context)) errorMsg = "Could not start background service." }
    }

    fun onRefreshNow() {
        scope.launch {
            isRefreshing = true
            val res = IpInfoFetcher.fetchAndUpdateWidgets(context, leakAlert = false)
            IpMonitorService.updateManualStatus(res.fold(
                onSuccess = {
                    val loc = listOf(it.place, it.country).filter { s -> s.isNotBlank() }.distinct().joinToString(", ")
                    val locPart = if (loc.isNotBlank()) " ($loc)" else ""
                    val v6 = it.ipv6?.takeIf { addr -> addr != it.ip }?.let { addr -> " • IPv6: $addr" } ?: ""
                    "${it.ip}$locPart$v6 • ${it.updatedAt} • ${it.latencyMs}ms"
                },
                onFailure = { "Error: ${it.message ?: "Offline"}" }
            ))
            isRefreshing = false
        }
    }

    val rootBgMod = if (isMetal) Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(metal.bgTop, metal.bgBottom))) else Modifier.fillMaxSize()
    Scaffold(modifier = rootBgMod, containerColor = if (isMetal) Color.Transparent else MaterialTheme.colorScheme.background) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ExitPulse", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = if (isMetal) metal.textPrimary else MaterialTheme.colorScheme.onBackground)
                    Text("Connection & exit IP watchdog", style = MaterialTheme.typography.bodyMedium, color = if (isMetal) metal.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SunMoonButton(isDark = isDark, isMetal = isMetal, metal = metal, onClick = onToggleDark)
            }

            if (isMetal) {
                MetalPanel(metal = metal, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isRunning) "Monitor Active" else "Monitor Stopped", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (isRunning) metal.aquaTop else metal.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text(lastStatus, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = metal.textPrimary)
                    errorMsg?.let { Spacer(Modifier.height(4.dp)); Text(it, fontSize = 12.sp, color = metal.errorText) }
                }
            } else {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (isRunning) "Monitor Active" else "Monitor Stopped", style = MaterialTheme.typography.labelLarge, color = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(lastStatus, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }

            if (!batteryOk) {
                val openBattery = { runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) } }
                if (isMetal) {
                    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(metal.errorBg).border(1.dp, metal.errorBorder, RoundedCornerShape(12.dp)).padding(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Allow Unrestricted Battery", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = metal.errorText)
                            Text("Set ExitPulse to Unrestricted in App Info > Battery.", fontSize = 12.sp, color = metal.errorText)
                            MetalButton("Open App Battery Settings", metal, primary = true) { openBattery() }
                        }
                    }
                } else {
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Allow Unrestricted Battery", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                            Text("Set ExitPulse to Unrestricted in App Info > Battery.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            Button(onClick = { openBattery() }) { Text("Open App Battery Settings") }
                        }
                    }
                }
            }

            val totalSec = (mins * 60 + secs).coerceIn(1, 3599)
            if (isMetal) {
                MetalPanel(metal = metal, modifier = Modifier.fillMaxWidth()) {
                    Text("REFRESH INTERVAL", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = metal.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    MetalInset(metal = metal, modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Selected Interval", fontSize = 12.sp, color = metal.textSecondary)
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(mins.toString().padStart(2, '0'), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = metal.textPrimary)
                                Text("m", fontSize = 14.sp, color = metal.textSecondary, modifier = Modifier.padding(bottom = 4.dp))
                                Text(":", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = metal.textSecondary)
                                Text(secs.toString().padStart(2, '0'), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = metal.textPrimary)
                                Text("s", fontSize = 14.sp, color = metal.textSecondary, modifier = Modifier.padding(bottom = 4.dp))
                            }
                            Spacer(Modifier.height(2.dp))
                            Text("Checks every ${formatInterval(totalSec)}", fontSize = 12.sp, color = metal.textSecondary)
                        }
                    }
                    MetalSlider("Minutes", mins, 0, 59, listOf(0, 15, 30, 45, 59), metal, onValueChange = { mins = it; if (mins == 0 && secs == 0) secs = 1 }, onValueChangeFinished = { persistInterval() })
                    Spacer(Modifier.height(10.dp))
                    MetalSlider("Seconds", secs, if (mins == 0) 1 else 0, 59, listOf(if (mins == 0) 1 else 0, 15, 30, 45, 59), metal, onValueChange = { secs = if (mins == 0 && it == 0) 1 else it }, onValueChangeFinished = { persistInterval() })
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Refresh Interval", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Selected Interval", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${mins.toString().padStart(2, '0')}m : ${secs.toString().padStart(2, '0')}s", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text("Checks every ${formatInterval(totalSec)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IntervalPartSlider("Minutes", mins, 0f..59f, 58, onValueChange = { mins = it; if (mins == 0 && secs == 0) secs = 1 }, onValueChangeFinished = { persistInterval() })
                    IntervalPartSlider("Seconds", secs, (if (mins == 0) 1f else 0f)..59f, if (mins == 0) 57 else 58, onValueChange = { secs = if (mins == 0 && it == 0) 1 else it }, onValueChangeFinished = { persistInterval() })
                }
            }

            if (isMetal) MetalButton(if (showAdvanced) "Hide Advanced Options" else "Advanced Options", metal, primary = false, modifier = Modifier.fillMaxWidth()) { showAdvanced = !showAdvanced }
            else OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { showAdvanced = !showAdvanced }) { Text(if (showAdvanced) "Hide Advanced Options" else "Advanced Options") }

            AnimatedVisibility(visible = showAdvanced) {
                val advContent: @Composable ColumnScope.() -> Unit = {
                    val labelColor = if (isMetal) metal.textSecondary else MaterialTheme.colorScheme.onSurface
                    Text("Interface Style", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = labelColor)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isMetal) {
                            MetalChip("Basic UI", false, metal, onToggleMetal)
                            MetalChip("Brushed Metal", true, metal) {}
                        } else {
                            FilterChip(selected = true, onClick = {}, label = { Text("Basic UI") })
                            FilterChip(selected = false, onClick = onToggleMetal, label = { Text("Brushed Metal") })
                        }
                    }
                    Text("GeoIP Source", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = labelColor)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MonitorPrefs.GEOIP_PRESETS.forEach { (url, label) ->
                            val sel = customUrl == url
                            val onPick = { customUrl = url; urlError = null; MonitorPrefs.setCustomUrl(context, url) }
                            if (isMetal) MetalChip(label, sel, metal, onPick) else FilterChip(selected = sel, onClick = onPick, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { next ->
                            customUrl = next; val t = next.trim()
                            if (isValidHttpUrl(t)) { urlError = null; MonitorPrefs.setCustomUrl(context, t) } else urlError = "Enter a valid http:// or https:// URL"
                        },
                        label = { Text("Custom GeoIP URL (optional)") }, placeholder = { Text("https://api.ip.sb/geoip") },
                        singleLine = true, isError = urlError != null, supportingText = urlError?.let { err -> { Text(err) } },
                        trailingIcon = if (customUrl.isNotEmpty()) { { TextButton(onClick = { customUrl = ""; urlError = null; MonitorPrefs.setCustomUrl(context, "") }) { Text("✕") } } } else null,
                        colors = if (isMetal) OutlinedTextFieldDefaults.colors(focusedTextColor = metal.textPrimary, unfocusedTextColor = metal.textPrimary, focusedBorderColor = metal.aquaTop, unfocusedBorderColor = metal.divider, focusedLabelColor = metal.aquaTop, unfocusedLabelColor = metal.textSecondary) else OutlinedTextFieldDefaults.colors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Time Format", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = labelColor)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MonitorPrefs.TIME_FORMATS.forEach { (fmt, label) ->
                            val sel = timeFmt == fmt; val onPick = { timeFmt = fmt; MonitorPrefs.setTimeFormat(context, fmt) }
                            if (isMetal) MetalChip(label, sel, metal, onPick) else FilterChip(selected = sel, onClick = onPick, label = { Text(label) })
                        }
                    }
                    Text("Country Display", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = labelColor)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MonitorPrefs.COUNTRY_MODES.forEach { (m, label) ->
                            val sel = countryMode == m; val onPick = { countryMode = m; MonitorPrefs.setCountryMode(context, m) }
                            if (isMetal) MetalChip(label, sel, metal, onPick) else FilterChip(selected = sel, onClick = onPick, label = { Text(label) })
                        }
                    }
                    Text("Place Display", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = labelColor)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MonitorPrefs.PLACE_MODES.forEach { (m, label) ->
                            val sel = placeMode == m; val onPick = { placeMode = m; MonitorPrefs.setPlaceMode(context, m) }
                            if (isMetal) MetalChip(label, sel, metal, onPick) else FilterChip(selected = sel, onClick = onPick, label = { Text(label) })
                        }
                    }
                }
                if (isMetal) MetalPanel(metal = metal, modifier = Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = advContent) }
                else Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = advContent) }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isMetal) {
                    MetalButton(if (isRunning) "Stop Monitor" else "Start Monitor", metal, primary = true, modifier = Modifier.weight(1f)) { onToggleMonitor() }
                    MetalButton(if (isRefreshing) "Checking..." else "Refresh Now", metal, primary = false, enabled = !isRefreshing, modifier = Modifier.weight(1f)) { onRefreshNow() }
                } else {
                    Button(modifier = Modifier.weight(1f), onClick = { onToggleMonitor() }) { Text(if (isRunning) "Stop Monitor" else "Start Monitor") }
                    OutlinedButton(modifier = Modifier.weight(1f), enabled = !isRefreshing, onClick = { onRefreshNow() }) { Text(if (isRefreshing) "Checking..." else "Refresh Now") }
                }
            }
        }
    }
}
