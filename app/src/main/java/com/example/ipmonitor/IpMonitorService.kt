package com.example.ipmonitor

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
    private var networkChangeJob: Job? = null
    private var defaultCallbackRegistered = false

    private val defaultCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = scheduleImmediateCheck()
        override fun onLost(network: Network) = scheduleImmediateCheck()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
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
            IpRefreshWorker.cancel(applicationContext)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification("Checking public IP...")
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess

        if (!started) {
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        IpRefreshWorker.cancel(applicationContext)
        _isRunning.value = true
        startPolling(forceRestart = intent?.action == ACTION_RESTART_POLLING)
        return START_STICKY
    }

    private fun startPolling(forceRestart: Boolean) {
        if (!forceRestart && pollingJob?.isActive == true) return
        pollingJob?.cancel()
        pollingJob = serviceScope.launch {
            while (isActive) {
                val intervalMs = MonitorPrefs.getIntervalMs(applicationContext)
                val result = IpInfoFetcher.fetchAndUpdateWidgets(applicationContext, leakAlert = false)
                val statusText = result.fold(
                    onSuccess = {
                        val loc = listOf(it.place, it.country).filter { s -> s.isNotBlank() }.distinct().joinToString(", ")
                        val locPart = if (loc.isNotBlank()) " ($loc)" else ""
                        val v6Part = if (it.ipv6 != null) " • IPv6: ${it.ipv6}" else ""
                        "${it.ip}$locPart$v6Part • ${it.updatedAt} • ${it.latencyMs}ms"
                    },
                    onFailure = { "Error: ${it.message ?: "Offline"}" }
                )
                _lastStatus.value = statusText
                updateNotification(statusText)
                delay(intervalMs)
            }
        }
    }

    private fun createNotificationChannel() {
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "ExitPulse Service", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Polls public IP at your chosen interval"
                setShowBadge(false)
            }
        )
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, IpMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ExitPulse")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_refresh)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun updateNotification(contentText: String) {
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    override fun onTimeout(startId: Int) {
        handleForegroundTimeout()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        handleForegroundTimeout()
    }

    private fun handleForegroundTimeout() {
        _isRunning.value = false
        _lastStatus.value = "Switched to 15m background checks (Android FGS limit)"
        pollingJob?.cancel()
        networkChangeJob?.cancel()
        IpRefreshWorker.schedulePeriodic(applicationContext)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        val cm = getSystemService(ConnectivityManager::class.java)
        if (defaultCallbackRegistered) runCatching { cm?.unregisterNetworkCallback(defaultCallback) }
        _isRunning.value = false
        networkChangeJob?.cancel()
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
            ContextCompat.startForegroundService(context.applicationContext, Intent(context.applicationContext, IpMonitorService::class.java))
        }.isSuccess

        fun restartIfRunning(context: Context) {
            if (_isRunning.value) {
                runCatching {
                    ContextCompat.startForegroundService(
                        context.applicationContext,
                        Intent(context.applicationContext, IpMonitorService::class.java).apply { action = ACTION_RESTART_POLLING }
                    )
                }
            }
        }

        fun stop(context: Context) {
            IpRefreshWorker.cancel(context.applicationContext)
            runCatching { context.applicationContext.stopService(Intent(context.applicationContext, IpMonitorService::class.java)) }
            _isRunning.value = false
        }

        fun updateManualStatus(text: String) { _lastStatus.value = text }
    }
}
