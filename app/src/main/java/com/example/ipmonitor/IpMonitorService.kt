package com.example.ipmonitor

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
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class IpMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification("Checking public IP...")
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess

        if (!started) {
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        _isRunning.value = true
        val restart = intent?.action == ACTION_RESTART_POLLING
        startPolling(forceRestart = restart)
        return START_STICKY
    }

    private fun startPolling(forceRestart: Boolean) {
        if (!forceRestart && pollingJob?.isActive == true) return
        pollingJob?.cancel()
        pollingJob = serviceScope.launch {
            while (isActive) {
                val intervalMs = MonitorPrefs.getIntervalMs(applicationContext)
                val result = IpInfoFetcher.fetchAndUpdateWidgets(applicationContext)
                val statusText = result.fold(
                    onSuccess = { "${it.ip} (${it.city}, ${it.country}) • ${it.updatedAt}" },
                    onFailure = { "Error: ${it.message ?: "Offline"}" }
                )
                _lastStatus.value = statusText
                updateNotification(statusText)
                delay(intervalMs)
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "IP Monitor Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Polls public IP at your chosen interval to monitor VPN/Orbot status"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, IpMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Public IP Monitor")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_refresh)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun updateNotification(contentText: String) {
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID,
            buildNotification(contentText)
        )
    }

    override fun onDestroy() {
        _isRunning.value = false
        pollingJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "ip_monitor_channel"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.ipmonitor.ACTION_STOP"
        const val ACTION_RESTART_POLLING = "com.example.ipmonitor.ACTION_RESTART_POLLING"

        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()

        private val _lastStatus = MutableStateFlow("Tap Refresh Now or Start Monitor")
        val lastStatus = _lastStatus.asStateFlow()

        fun start(context: Context): Boolean = runCatching {
            val intent = Intent(context.applicationContext, IpMonitorService::class.java)
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }.isSuccess

        fun restartIfRunning(context: Context) {
            if (_isRunning.value) {
                runCatching {
                    val intent = Intent(context.applicationContext, IpMonitorService::class.java).apply {
                        action = ACTION_RESTART_POLLING
                    }
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, IpMonitorService::class.java)
                context.applicationContext.stopService(intent)
            }
            _isRunning.value = false
        }

        fun updateManualStatus(text: String) {
            _lastStatus.value = text
        }
    }
}
