package com.example.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.ExitPulseRepository
import com.example.widget.ExitPulseWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Short-lived dataSync foreground service for manual or deferred telemetry syncs.
 * Handles Android 14/15 onTimeout callbacks cleanly by stopping immediately and
 * delegating any unfinished sync to WorkManager.
 */
class ExitPulseSyncService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeSyncJob: Job? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    ensureNotificationChannel()
    val notification = buildSyncNotification()
    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
    } else {
      0
    }
    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)

    activeSyncJob?.cancel()
    activeSyncJob = serviceScope.launch {
      try {
        val repository = ExitPulseRepository.getInstance(applicationContext)
        val result = repository.fetchLiveExitPulse(recordInHistory = true)
        ExitPulseWidgetProvider.syncWidgetsFromApp(applicationContext)
        if (result.isFailure) {
          ExitPulseWorkScheduler.enqueueImmediateFallbackSync(applicationContext)
        }
      } finally {
        stopForegroundCompat()
        stopSelf(startId)
      }
    }
    return START_NOT_STICKY
  }

  override fun onTimeout(startId: Int) {
    handleForegroundTimeout(startId)
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    handleForegroundTimeout(startId)
  }

  private fun handleForegroundTimeout(startId: Int) {
    activeSyncJob?.cancel()
    ExitPulseWorkScheduler.enqueueImmediateFallbackSync(applicationContext)
    stopForegroundCompat()
    stopSelf(startId)
  }

  private fun stopForegroundCompat() {
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
  }

  override fun onDestroy() {
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun ensureNotificationChannel() {
    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) == null) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        "ExitPulse Telemetry Sync",
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "Background IP and widget telemetry refresh status"
        setShowBadge(false)
      }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildSyncNotification(): Notification {
    val launchIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      this,
      200,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle("ExitPulse")
      .setContentText("Refreshing IP telemetry…")
      .setSmallIcon(R.drawable.ic_widget_radar)
      .setOngoing(true)
      .setSilent(true)
      .setContentIntent(pendingIntent)
      .build()
  }

  companion object {
    private const val CHANNEL_ID = "exitpulse_data_sync"
    private const val NOTIFICATION_ID = 3501
  }
}
