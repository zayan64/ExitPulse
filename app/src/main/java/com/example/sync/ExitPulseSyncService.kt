package com.example.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.ExitPulseRepository
import com.example.widget.ExitPulseWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Live foreground monitor service supporting 10s–30m polling intervals and
 * automatic network-change refreshes. Handles Android 14/15 onTimeout callbacks
 * by stopping cleanly and delegating fallback syncs to WorkManager.
 */
class ExitPulseSyncService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var pollingJob: Job? = null
  private var networkChangeJob: Job? = null
  private var defaultCallbackRegistered = false

  private val defaultCallback = object : ConnectivityManager.NetworkCallback() {
    override fun onAvailable(network: Network) = scheduleImmediateCheck()
    override fun onLost(network: Network) = scheduleImmediateCheck()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    ensureNotificationChannel()
    registerNetworkWatcher()
  }

  private fun registerNetworkWatcher() {
    val cm = getSystemService(ConnectivityManager::class.java) ?: return
    runCatching {
      cm.registerDefaultNetworkCallback(defaultCallback)
      defaultCallbackRegistered = true
    }
  }

  private fun scheduleImmediateCheck() {
    if (!_isRunning.value) return
    networkChangeJob?.cancel()
    networkChangeJob = serviceScope.launch {
      delay(1_500L)
      startPolling(forceRestart = true)
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      _isRunning.value = false
      pollingJob?.cancel()
      networkChangeJob?.cancel()
      stopForegroundCompat()
      stopSelf()
      return START_NOT_STICKY
    }

    val notification = buildSyncNotification("Starting live exit monitor…")
    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
    } else {
      0
    }
    val started = runCatching {
      ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }.isSuccess

    if (!started) {
      _isRunning.value = false
      stopSelf()
      return START_NOT_STICKY
    }

    _isRunning.value = true
    startPolling(forceRestart = intent?.action == ACTION_RESTART_POLLING)
    return START_STICKY
  }

  private fun startPolling(forceRestart: Boolean) {
    if (!forceRestart && pollingJob?.isActive == true) return
    pollingJob?.cancel()
    pollingJob = serviceScope.launch {
      val repository = ExitPulseRepository.getInstance(applicationContext)
      while (isActive && _isRunning.value) {
        val intervalMs = repository.preferencesStore.getLiveMonitorIntervalMsSnapshot()
        val result = repository.fetchLiveExitPulse(recordInHistory = true)
        ExitPulseWidgetProvider.syncWidgetsFromApp(applicationContext)
        val statusText = result.fold(
          onSuccess = { info ->
            val loc = info.locationSummary.ifBlank { info.country }
            val locPart = if (loc.isNotBlank()) " ($loc)" else ""
            "${info.ip}$locPart • ${info.latencyMs}ms"
          },
          onFailure = { err -> err.message ?: "Offline" },
        )
        updateNotification(statusText)
        delay(intervalMs)
      }
    }
  }

  override fun onTimeout(startId: Int) {
    handleForegroundTimeout(startId)
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    handleForegroundTimeout(startId)
  }

  private fun handleForegroundTimeout(startId: Int) {
    _isRunning.value = false
    pollingJob?.cancel()
    networkChangeJob?.cancel()
    ExitPulseWorkScheduler.enqueueImmediateFallbackSync(applicationContext)
    stopForegroundCompat()
    stopSelf(startId)
  }

  private fun stopForegroundCompat() {
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
  }

  override fun onDestroy() {
    _isRunning.value = false
    if (defaultCallbackRegistered) {
      runCatching {
        getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(defaultCallback)
      }
      defaultCallbackRegistered = false
    }
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun ensureNotificationChannel() {
    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) == null) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        "ExitPulse Live Monitor",
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "Live exit-IP polling and widget updates"
        setShowBadge(false)
      }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildSyncNotification(contentText: String): Notification {
    val launchIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      this,
      200,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val stopIntent = Intent(this, ExitPulseSyncService::class.java).apply {
      action = ACTION_STOP
    }
    val stopPending = PendingIntent.getService(
      this,
      201,
      stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle("ExitPulse Live Monitor")
      .setContentText(contentText)
      .setSmallIcon(R.drawable.ic_widget_radar)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setContentIntent(pendingIntent)
      .addAction(0, "Stop", stopPending)
      .build()
  }

  private fun updateNotification(contentText: String) {
    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    manager.notify(NOTIFICATION_ID, buildSyncNotification(contentText))
  }

  companion object {
    private const val CHANNEL_ID = "exitpulse_data_sync"
    private const val NOTIFICATION_ID = 3501

    const val ACTION_START = "com.example.ipmonitor.ACTION_START_MONITOR"
    const val ACTION_STOP = "com.example.ipmonitor.ACTION_STOP_MONITOR"
    const val ACTION_RESTART_POLLING = "com.example.ipmonitor.ACTION_RESTART_MONITOR"

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start(context: Context): Boolean = runCatching {
      val intent = Intent(context.applicationContext, ExitPulseSyncService::class.java).apply {
        action = ACTION_START
      }
      ContextCompat.startForegroundService(context.applicationContext, intent)
    }.isSuccess

    fun stop(context: Context) {
      _isRunning.value = false
      val intent = Intent(context.applicationContext, ExitPulseSyncService::class.java).apply {
        action = ACTION_STOP
      }
      runCatching { context.applicationContext.startService(intent) }
    }

    fun restartIfRunning(context: Context) {
      if (!_isRunning.value) return
      val intent = Intent(context.applicationContext, ExitPulseSyncService::class.java).apply {
        action = ACTION_RESTART_POLLING
      }
      runCatching {
        ContextCompat.startForegroundService(context.applicationContext, intent)
      }
    }
  }
}
