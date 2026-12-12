package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.model.IpLocationInfo
import com.example.data.model.WidgetPreferences
import com.example.data.model.WidgetThemeStyle
import com.example.data.repository.ExitPulseRepository
import com.example.sync.ExitPulseWorkScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ExitPulseWidgetProvider : AppWidgetProvider() {

  override fun onEnabled(context: Context) {
    super.onEnabled(context)
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      runCatching {
        val prefs = ExitPulseRepository.getInstance(context).preferencesStore.getPreferencesSnapshot()
        ExitPulseWorkScheduler.schedulePeriodicSync(context, prefs.autoRefreshMinutes)
      }
    }
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        val repo = ExitPulseRepository.getInstance(context)
        val prefs = repo.preferencesStore.getPreferencesSnapshot()
        val cached = repo.preferencesStore.getLastIpInfoSnapshot()
        renderAll(
          context = context,
          appWidgetManager = appWidgetManager,
          appWidgetIds = intArrayOf(appWidgetId),
          info = cached,
          prefs = prefs,
          isRefreshing = false,
        )
      } finally {
        pendingResult.finish()
      }
    }
  }

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        val repo = ExitPulseRepository.getInstance(context)
        val prefs = repo.preferencesStore.getPreferencesSnapshot()
        ExitPulseWorkScheduler.schedulePeriodicSync(context, prefs.autoRefreshMinutes)
        val cached = repo.preferencesStore.getLastIpInfoSnapshot()
        renderAll(context, appWidgetManager, appWidgetIds, cached, prefs, isRefreshing = cached == null)

        val liveResult = repo.fetchLiveExitPulse(recordInHistory = true)
        val live = liveResult.getOrNull()
        if (liveResult.isFailure) {
          ExitPulseWorkScheduler.enqueueImmediateFallbackSync(context)
        }
        val updatedPrefs = repo.preferencesStore.getPreferencesSnapshot()
        renderAll(
          context = context,
          appWidgetManager = appWidgetManager,
          appWidgetIds = appWidgetIds,
          info = live ?: cached,
          prefs = updatedPrefs,
          isRefreshing = false,
          errorMessage = if (live == null && cached == null) "Offline" else null,
        )
      } finally {
        pendingResult.finish()
      }
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    val action = intent.action ?: return
    if (action != ACTION_REFRESH_WIDGET && action != ACTION_TOGGLE_MASK) return

    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        val repo = ExitPulseRepository.getInstance(context)
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ExitPulseWidgetProvider::class.java))
        if (ids.isEmpty()) return@launch

        if (action == ACTION_TOGGLE_MASK) {
          repo.preferencesStore.toggleMaskIpOnWidget()
          val prefs = repo.preferencesStore.getPreferencesSnapshot()
          val cached = repo.preferencesStore.getLastIpInfoSnapshot()
          renderAll(context, manager, ids, cached, prefs, isRefreshing = false)
        } else if (action == ACTION_REFRESH_WIDGET) {
          val prefs = repo.preferencesStore.getPreferencesSnapshot()
          val cached = repo.preferencesStore.getLastIpInfoSnapshot()
          renderAll(context, manager, ids, cached, prefs, isRefreshing = true)

          val live = repo.fetchLiveExitPulse(recordInHistory = true)
          if (live.isFailure) {
            ExitPulseWorkScheduler.enqueueImmediateFallbackSync(context)
          }
          val freshPrefs = repo.preferencesStore.getPreferencesSnapshot()
          renderAll(
            context = context,
            appWidgetManager = manager,
            appWidgetIds = ids,
            info = live.getOrNull() ?: cached,
            prefs = freshPrefs,
            isRefreshing = false,
            errorMessage = if (live.isFailure && cached == null) "No network" else null,
          )
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    const val ACTION_REFRESH_WIDGET = "com.example.ipmonitor.ACTION_REFRESH_WIDGET"
    const val ACTION_TOGGLE_MASK = "com.example.ipmonitor.ACTION_TOGGLE_MASK"

    fun syncWidgetsFromApp(context: Context) {
      CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        runCatching {
          val repo = ExitPulseRepository.getInstance(context)
          val manager = AppWidgetManager.getInstance(context)
          val ids = manager.getAppWidgetIds(ComponentName(context, ExitPulseWidgetProvider::class.java))
          if (ids.isEmpty()) return@runCatching
          val prefs = repo.preferencesStore.getPreferencesSnapshot()
          val cached = repo.preferencesStore.getLastIpInfoSnapshot()
          renderAll(context, manager, ids, cached, prefs, isRefreshing = false)
        }
      }
    }

    private fun renderAll(
      context: Context,
      appWidgetManager: AppWidgetManager,
      appWidgetIds: IntArray,
      info: IpLocationInfo?,
      prefs: WidgetPreferences,
      isRefreshing: Boolean,
      errorMessage: String? = null,
    ) {
      val palette = resolveWidgetPalette(prefs.themeStyle)
      val timeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())

      appWidgetIds.forEach { widgetId ->
        val widgetView = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val compactViews = buildSingleLayout(
            context = context,
            layoutRes = R.layout.widget_exit_pulse_compact,
            isCompact = true,
            isExpanded = false,
            info = info,
            prefs = prefs,
            palette = palette,
            timeFormatter = timeFormatter,
            isRefreshing = isRefreshing,
            errorMessage = errorMessage,
          )
          val standardViews = buildSingleLayout(
            context = context,
            layoutRes = R.layout.widget_exit_pulse,
            isCompact = false,
            isExpanded = false,
            info = info,
            prefs = prefs,
            palette = palette,
            timeFormatter = timeFormatter,
            isRefreshing = isRefreshing,
            errorMessage = errorMessage,
          )
          val expandedViews = buildSingleLayout(
            context = context,
            layoutRes = R.layout.widget_exit_pulse_expanded,
            isCompact = false,
            isExpanded = true,
            info = info,
            prefs = prefs,
            palette = palette,
            timeFormatter = timeFormatter,
            isRefreshing = isRefreshing,
            errorMessage = errorMessage,
          )
          RemoteViews(
            mapOf(
              SizeF(110f, 72f) to compactViews,
              SizeF(220f, 96f) to standardViews,
              SizeF(220f, 160f) to expandedViews,
            )
          )
        } else {
          val options = appWidgetManager.getAppWidgetOptions(widgetId)
          val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
          val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
          val isCompact = minWidth < 210
          val isExpanded = !isCompact && minHeight >= 160
          val layoutRes = when {
            isCompact -> R.layout.widget_exit_pulse_compact
            isExpanded -> R.layout.widget_exit_pulse_expanded
            else -> R.layout.widget_exit_pulse
          }
          buildSingleLayout(
            context = context,
            layoutRes = layoutRes,
            isCompact = isCompact,
            isExpanded = isExpanded,
            info = info,
            prefs = prefs,
            palette = palette,
            timeFormatter = timeFormatter,
            isRefreshing = isRefreshing,
            errorMessage = errorMessage,
          )
        }

        appWidgetManager.updateAppWidget(widgetId, widgetView)
      }
    }

    private fun buildSingleLayout(
      context: Context,
      layoutRes: Int,
      isCompact: Boolean,
      isExpanded: Boolean,
      info: IpLocationInfo?,
      prefs: WidgetPreferences,
      palette: WidgetPalette,
      timeFormatter: SimpleDateFormat,
      isRefreshing: Boolean,
      errorMessage: String?,
    ): RemoteViews {
      val views = RemoteViews(context.packageName, layoutRes)
      views.setInt(R.id.widget_root, "setBackgroundResource", palette.backgroundRes)
      if (!isCompact) {
        views.setTextColor(R.id.widget_brand_text, palette.mutedText)
      }
      views.setTextColor(R.id.widget_ip_text, palette.primaryText)
      views.setTextColor(R.id.widget_location_text, palette.secondaryText)
      views.setTextColor(R.id.widget_isp_text, palette.mutedText)
      views.setTextColor(R.id.widget_time_text, palette.mutedText)
      views.setInt(R.id.widget_btn_refresh, "setColorFilter", palette.iconTint)
      views.setInt(R.id.widget_btn_mask, "setColorFilter", palette.iconTint)

      if (isRefreshing) {
        views.setTextViewText(
          R.id.widget_ip_text,
          info?.let { if (prefs.maskIpOnWidget) it.maskedIp() else it.ip } ?: "Probing…",
        )
        views.setTextViewText(R.id.widget_location_text, "Scanning exit node…")
      } else if (info != null) {
        val displayedIp = if (prefs.maskIpOnWidget) info.maskedIp() else info.ip
        views.setTextViewText(R.id.widget_ip_text, displayedIp)

        val loc = info.locationSummary.ifBlank { info.country.ifBlank { "Unknown Location" } }
        val locText = if (!isExpanded && prefs.showCoordinates && (info.latitude != 0.0 || info.longitude != 0.0)) {
          if (isCompact) "$loc\n${info.formattedCoordinates}" else "$loc  •  ${info.formattedCoordinates}"
        } else {
          loc
        }
        views.setTextViewText(R.id.widget_location_text, locText)

        val isVpn = info.isVpnDetected
        views.setInt(
          R.id.widget_status_pill,
          "setBackgroundResource",
          if (isVpn) R.drawable.widget_pill_vpn else R.drawable.widget_pill_direct,
        )
        val pillLabel = when {
          isCompact && isVpn -> "VPN"
          isCompact -> "DIRECT"
          isVpn -> "VPN TUNNEL"
          else -> "DIRECT EXIT"
        }
        views.setTextViewText(R.id.widget_status_pill, pillLabel)
        views.setTextColor(
          R.id.widget_status_pill,
          if (isVpn) Color.parseColor("#00E5C3") else Color.parseColor("#F59E0B"),
        )

        if (prefs.showIspAsn) {
          val ispDisplay = listOf(info.asn, info.isp).filter { it.isNotBlank() }.joinToString(" • ")
          views.setViewVisibility(R.id.widget_isp_text, View.VISIBLE)
          views.setTextViewText(R.id.widget_isp_text, ispDisplay.ifBlank { info.transportType })
        } else {
          views.setViewVisibility(R.id.widget_isp_text, View.VISIBLE)
          views.setTextViewText(R.id.widget_isp_text, "${info.transportType} • ${info.latencyMs}ms")
        }

        val checkedLabel = if (info.checkedAtMillis > 0L) timeFormatter.format(Date(info.checkedAtMillis)) else "—"
        views.setTextViewText(R.id.widget_time_text, "$checkedLabel • ${info.latencyMs}ms")

        if (isExpanded) {
          views.setTextColor(R.id.widget_detail_label_1, palette.mutedText)
          views.setTextColor(R.id.widget_detail_label_2, palette.mutedText)
          views.setTextColor(R.id.widget_detail_label_3, palette.mutedText)
          views.setTextColor(R.id.widget_detail_label_4, palette.mutedText)
          views.setTextColor(R.id.widget_detail_transport, palette.secondaryText)
          views.setTextColor(R.id.widget_detail_coords, palette.secondaryText)
          views.setTextColor(R.id.widget_detail_local_ip, palette.secondaryText)
          views.setTextColor(R.id.widget_detail_provider, palette.secondaryText)

          views.setTextViewText(R.id.widget_detail_transport, info.transportType.ifBlank { "Network" })
          views.setTextViewText(
            R.id.widget_detail_coords,
            if (prefs.showCoordinates && (info.latitude != 0.0 || info.longitude != 0.0)) {
              info.formattedCoordinates
            } else {
              "Hidden"
            },
          )
          views.setTextViewText(R.id.widget_detail_local_ip, info.localInterfaceIp.ifBlank { "—" })
          views.setTextViewText(R.id.widget_detail_provider, info.providerName.ifBlank { "Auto" })
        }
      } else {
        views.setTextViewText(R.id.widget_ip_text, errorMessage ?: context.getString(R.string.widget_initial_ip))
        views.setTextViewText(R.id.widget_location_text, context.getString(R.string.widget_initial_location))
        views.setTextViewText(R.id.widget_isp_text, "ExitPulse v3.5.1")
        views.setTextViewText(R.id.widget_time_text, "—")
      }

      // Launch main app when tapping the widget body
      val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val launchPending = PendingIntent.getActivity(
        context,
        100,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      views.setOnClickPendingIntent(R.id.widget_root, launchPending)

      // Refresh widget action
      val refreshIntent = Intent(context, ExitPulseWidgetProvider::class.java).apply {
        action = ACTION_REFRESH_WIDGET
      }
      val refreshPending = PendingIntent.getBroadcast(
        context,
        101,
        refreshIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPending)

      // Mask toggle action
      val maskIntent = Intent(context, ExitPulseWidgetProvider::class.java).apply {
        action = ACTION_TOGGLE_MASK
      }
      val maskPending = PendingIntent.getBroadcast(
        context,
        102,
        maskIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      views.setOnClickPendingIntent(R.id.widget_btn_mask, maskPending)

      return views
    }

    private data class WidgetPalette(
      val backgroundRes: Int,
      val primaryText: Int,
      val secondaryText: Int,
      val mutedText: Int,
      val iconTint: Int,
    )

    private fun resolveWidgetPalette(style: WidgetThemeStyle): WidgetPalette =
      when (style) {
        WidgetThemeStyle.OBSIDIAN_PULSE -> WidgetPalette(
          backgroundRes = R.drawable.widget_bg_obsidian,
          primaryText = Color.parseColor("#F8FAFC"),
          secondaryText = Color.parseColor("#CBD5E1"),
          mutedText = Color.parseColor("#94A3B8"),
          iconTint = Color.parseColor("#E2E8F0"),
        )
        WidgetThemeStyle.EMERALD_SHIELD -> WidgetPalette(
          backgroundRes = R.drawable.widget_bg_emerald,
          primaryText = Color.parseColor("#ECFDF5"),
          secondaryText = Color.parseColor("#A7F3D0"),
          mutedText = Color.parseColor("#6EE7B7"),
          iconTint = Color.parseColor("#A7F3D0"),
        )
        WidgetThemeStyle.FROST_LIGHT -> WidgetPalette(
          backgroundRes = R.drawable.widget_bg_frost,
          primaryText = Color.parseColor("#0F172A"),
          secondaryText = Color.parseColor("#334155"),
          mutedText = Color.parseColor("#64748B"),
          iconTint = Color.parseColor("#1E293B"),
        )
        WidgetThemeStyle.COMPACT_MONO -> WidgetPalette(
          backgroundRes = R.drawable.widget_bg_mono,
          primaryText = Color.parseColor("#00E5C3"),
          secondaryText = Color.parseColor("#E2E8F0"),
          mutedText = Color.parseColor("#64748B"),
          iconTint = Color.parseColor("#CBD5E1"),
        )
      }
  }
}
